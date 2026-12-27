package dev.tvhome.remote.voice

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import dev.tvhome.remote.protocol.RemoteMessages
import dev.tvhome.remote.remote.RemoteSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class TvVoiceStreamer(
    private val session: RemoteSession,
) {
    private val recording = AtomicBoolean(false)
    private var job: Job? = null
    private var sessionId: Int? = null

    val isActive: Boolean get() = recording.get()

    fun start(scope: CoroutineScope, onError: (String) -> Unit) {
        if (!recording.compareAndSet(false, true)) return
        job = scope.launch(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            try {
                val id = session.beginVoice()
                sessionId = id
                val minBuf = AudioRecord.getMinBufferSize(
                    RemoteMessages.VOICE_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(RemoteMessages.VOICE_CHUNK_MIN)
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    RemoteMessages.VOICE_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    throw IllegalStateException("Microphone is unavailable")
                }
                recorder.startRecording()
                val buffer = ByteArray(RemoteMessages.VOICE_CHUNK_MIN)
                val pending = ArrayList<Byte>(RemoteMessages.VOICE_CHUNK_MIN * 2)
                while (isActive && recording.get()) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        for (i in 0 until read) pending.add(buffer[i])
                        while (pending.size >= RemoteMessages.VOICE_CHUNK_MIN) {
                            val chunk = ByteArray(RemoteMessages.VOICE_CHUNK_MIN) { pending[it] }
                            repeat(RemoteMessages.VOICE_CHUNK_MIN) { pending.removeAt(0) }
                            session.sendVoiceChunk(id, chunk)
                        }
                    }
                }
                if (pending.isNotEmpty()) {
                    session.sendVoiceChunk(id, ByteArray(pending.size) { pending[it] })
                }
            } catch (error: Exception) {
                onError(error.message ?: "Voice search failed")
            } finally {
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                sessionId?.let { session.endVoice(it) }
                sessionId = null
                recording.set(false)
            }
        }
    }

    fun stop() {
        recording.set(false)
        job?.cancel()
    }
}
