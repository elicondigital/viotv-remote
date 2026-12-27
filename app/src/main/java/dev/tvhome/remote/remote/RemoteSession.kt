package dev.tvhome.remote.remote

import dev.tvhome.remote.data.ConnectionEvent
import dev.tvhome.remote.data.ConnectionStateMachine
import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.data.DeviceStore
import dev.tvhome.remote.data.RemoteUiSnapshot
import dev.tvhome.remote.data.SavedDevice
import dev.tvhome.remote.ime.ImeSession
import dev.tvhome.remote.pairing.ClientCertificateStore
import dev.tvhome.remote.protocol.DeviceIdentity
import dev.tvhome.remote.protocol.FrameDeframer
import dev.tvhome.remote.protocol.ParsedRemoteMessage
import dev.tvhome.remote.protocol.RemoteDirection
import dev.tvhome.remote.protocol.RemoteFeature
import dev.tvhome.remote.protocol.RemoteKeyCode
import dev.tvhome.remote.protocol.RemoteMessages
import dev.tvhome.remote.protocol.VarintFraming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocket
import kotlin.math.min

class RemoteSession(
    private val certificates: ClientCertificateStore,
    private val store: DeviceStore,
    private val identity: DeviceIdentity,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sendMutex = Mutex()
    private val machine = ConnectionStateMachine()
    private val ime = ImeSession()
    private val running = AtomicBoolean(false)

    private var socket: SSLSocket? = null
    private var readerJob: Job? = null
    private var reconnectJob: Job? = null
    private var target: SavedDevice? = null
    private var features: Int = RemoteFeature.REQUESTED
    private var backoffMs = 1_000L
    private var voiceWaiter: ((ParsedRemoteMessage.VoiceBegin) -> Unit)? = null

    private val _snapshot = MutableStateFlow(RemoteUiSnapshot())
    val snapshot: StateFlow<RemoteUiSnapshot> = _snapshot

    fun connect(device: SavedDevice, reconnecting: Boolean = false) {
        target = device
        running.set(true)
        reconnectJob?.cancel()
        readerJob?.cancel()
        scope.launch {
            machine.on(if (reconnecting) ConnectionEvent.RETRY else ConnectionEvent.START_CONNECT)
            publish(if (reconnecting) "Reconnecting to ${device.name}" else "Connecting to ${device.name}")
            openSocket(device)
        }
    }

    fun disconnect(userInitiated: Boolean = true) {
        running.set(!userInitiated && target != null)
        reconnectJob?.cancel()
        readerJob?.cancel()
        closeSocket()
        if (userInitiated) {
            machine.on(ConnectionEvent.DISCONNECT)
            publish("Disconnected")
        }
    }

    fun onAppResumed() {
        val device = target ?: return
        if (machine.status != ConnectionStatus.CONNECTED && device.paired) {
            connect(device, reconnecting = machine.status == ConnectionStatus.RECONNECTING)
        }
    }

    fun sendKey(keyCode: Int, direction: Int = RemoteDirection.SHORT) {
        send(RemoteMessages.keyInject(keyCode, direction))
    }

    fun sendShortKey(keyCode: Int) = sendKey(keyCode, RemoteDirection.SHORT)

    fun launchApp(link: String) {
        send(RemoteMessages.appLinkLaunch(link))
    }

    fun sendImeText(text: String, replaceAll: Boolean = false) {
        val edit = if (replaceAll) ime.replaceAll(text) else ime.insert(text)
        send(
            RemoteMessages.imeBatchEdit(
                imeCounter = ime.state.imeCounter,
                fieldCounter = ime.state.fieldCounter,
                start = edit.start,
                end = edit.end,
                text = edit.text,
            ),
        )
        publishIme()
    }

    fun imeBackspace() {
        val edit = ime.backspace()
        if (edit != null) {
            send(
                RemoteMessages.imeBatchEdit(
                    ime.state.imeCounter,
                    ime.state.fieldCounter,
                    edit.start,
                    edit.end,
                    edit.text,
                ),
            )
        }
        sendShortKey(RemoteKeyCode.DEL)
        publishIme()
    }

    fun imeClear() {
        val edit = ime.clear()
        if (edit != null) {
            send(
                RemoteMessages.imeBatchEdit(
                    ime.state.imeCounter,
                    ime.state.fieldCounter,
                    edit.start,
                    edit.end,
                    " ",
                ),
            )
            sendShortKey(RemoteKeyCode.DEL)
        } else {
            repeat(8) { sendShortKey(RemoteKeyCode.DEL) }
        }
        publishIme()
    }

    fun imeEnter() {
        sendShortKey(RemoteKeyCode.ENTER)
        sendShortKey(RemoteKeyCode.SEARCH)
    }

    suspend fun beginVoice(): Int = withContext(Dispatchers.IO) {
        val deferred = kotlinx.coroutines.CompletableDeferred<Int>()
        voiceWaiter = { begin -> deferred.complete(begin.sessionId) }
        sendShortKey(RemoteKeyCode.SEARCH)
        val sessionId = try {
            kotlinx.coroutines.withTimeout(2_500) { deferred.await() }
        } catch (_: Exception) {
            sendShortKey(RemoteKeyCode.VOICE_ASSIST)
            kotlinx.coroutines.withTimeout(2_500) { deferred.await() }
        } finally {
            voiceWaiter = null
        }
        send(RemoteMessages.voiceBegin(sessionId))
        sessionId
    }

    fun sendVoiceChunk(sessionId: Int, pcm: ByteArray) {
        RemoteMessages.splitVoiceChunks(pcm).forEach { chunk ->
            send(RemoteMessages.voicePayload(sessionId, chunk))
        }
    }

    fun endVoice(sessionId: Int) {
        send(RemoteMessages.voiceEnd(sessionId))
    }

    private suspend fun openSocket(device: SavedDevice) {
        try {
            closeSocket()
            val ssl = certificates.sslContext(device.serverCertSha256)
            val next = ssl.socketFactory.createSocket() as SSLSocket
            next.soTimeout = 20_000
            next.tcpNoDelay = true
            next.connect(InetSocketAddress(device.host, device.remotePort), 8_000)
            next.enabledProtocols = next.enabledProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
            next.startHandshake()
            socket = next
            ime.reset()
            startReader(next, device)
        } catch (error: Exception) {
            handleDrop(error)
        }
    }

    private fun startReader(active: SSLSocket, device: SavedDevice) {
        readerJob = scope.launch {
            val deframer = FrameDeframer()
            val input = active.inputStream
            val buf = ByteArray(8192)
            var heard = false
            try {
                while (isActive && running.get()) {
                    val n = input.read(buf)
                    if (n < 0) throw IOException("TV closed the connection")
                    heard = true
                    val frames = deframer.feed(buf.copyOf(n))
                    frames.forEach { handleFrame(it, device) }
                }
            } catch (error: Exception) {
                if (!heard) {
                    handleDrop(IOException("TV refused the remote certificate. Pair again if needed.", error))
                } else {
                    handleDrop(error)
                }
            }
        }
    }

    private fun handleFrame(raw: ByteArray, device: SavedDevice) {
        when (val message = RemoteMessages.parse(raw)) {
            is ParsedRemoteMessage.Configure -> {
                features = RemoteFeature.REQUESTED and message.features
                if (features and RemoteFeature.KEY == 0) {
                    features = features or RemoteFeature.KEY
                }
                send(RemoteMessages.configure(features, identity))
                val updated = device.copy(
                    manufacturer = message.vendor.ifBlank { device.manufacturer },
                    model = message.model.ifBlank { device.model },
                    name = device.name.ifBlank { listOf(message.vendor, message.model).filter { it.isNotBlank() }.joinToString(" ") },
                )
                store.upsert(updated)
                target = updated
            }
            is ParsedRemoteMessage.SetActive -> {
                send(RemoteMessages.setActive(features))
                markConnected(device)
            }
            is ParsedRemoteMessage.PingRequest -> {
                send(RemoteMessages.pingResponse(message.value))
                if (machine.status != ConnectionStatus.CONNECTED) markConnected(device)
            }
            is ParsedRemoteMessage.ImeKeyInject -> {
                ime.onImeKeyInject(
                    imeCounter = message.imeCounter,
                    fieldCounter = message.fieldCounter,
                    value = message.fieldValue,
                    selectionStart = message.selectionStart,
                    selectionEnd = message.selectionEnd,
                    label = message.fieldLabel,
                    appPackage = message.appPackage,
                    hasTextField = message.hasTextField,
                )
                _snapshot.update {
                    it.copy(
                        currentApp = message.appPackage.ifBlank { it.currentApp },
                        imeFieldLabel = ime.state.label,
                        imeFieldValue = ime.state.value,
                        customKeyboardLikely = ime.customKeyboardLikely(),
                    )
                }
            }
            is ParsedRemoteMessage.ImeShowRequest -> {
                ime.onShowRequest(message.fieldCounter, message.fieldValue, message.fieldLabel)
                publishIme()
            }
            is ParsedRemoteMessage.ImeBatchEdit -> {
                ime.onBatchEdit(message.imeCounter, message.fieldCounter)
            }
            is ParsedRemoteMessage.VoiceBegin -> voiceWaiter?.invoke(message)
            is ParsedRemoteMessage.Power -> _snapshot.update { it.copy(poweredOn = message.on) }
            is ParsedRemoteMessage.Volume -> _snapshot.update {
                it.copy(volumeLevel = message.level, volumeMax = message.max, volumeMuted = message.muted)
            }
            is ParsedRemoteMessage.Error -> publish("TV error ${message.code}")
            ParsedRemoteMessage.Unknown -> Unit
        }
    }

    private fun markConnected(device: SavedDevice) {
        backoffMs = 1_000L
        machine.on(ConnectionEvent.CONNECTED)
        val updated = device.copy(lastConnectedAt = System.currentTimeMillis(), paired = true)
        store.upsert(updated)
        target = updated
        _snapshot.update {
            it.copy(
                status = ConnectionStatus.CONNECTED,
                statusDetail = "Connected",
                activeDevice = updated,
                errorMessage = null,
            )
        }
    }

    private fun handleDrop(error: Exception) {
        closeSocket()
        if (!running.get()) {
            machine.on(ConnectionEvent.DISCONNECT)
            publish("Disconnected")
            return
        }
        machine.on(ConnectionEvent.CONNECTION_LOST)
        _snapshot.update {
            it.copy(
                status = ConnectionStatus.RECONNECTING,
                statusDetail = "Reconnecting",
                errorMessage = error.message,
            )
        }
        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        val device = target ?: return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(backoffMs)
            backoffMs = min(backoffMs * 2, 15_000L)
            if (running.get()) {
                machine.on(ConnectionEvent.RETRY)
                publish("Reconnecting to ${device.name}")
                openSocket(device)
            }
        }
    }

    private fun send(payload: ByteArray) {
        scope.launch {
            sendMutex.withLock {
                val active = socket ?: return@withLock
                try {
                    VarintFraming.writeFrame(active.outputStream, payload)
                } catch (error: Exception) {
                    handleDrop(error)
                }
            }
        }
    }

    private fun closeSocket() {
        runCatching { socket?.close() }
        socket = null
    }

    private fun publish(detail: String) {
        _snapshot.update {
            it.copy(
                status = machine.status,
                statusDetail = detail.ifBlank { ConnectionStateMachine.label(machine.status) },
                activeDevice = target,
            )
        }
    }

    private fun publishIme() {
        _snapshot.update {
            it.copy(
                imeFieldLabel = ime.state.label,
                imeFieldValue = ime.state.value,
                customKeyboardLikely = ime.customKeyboardLikely(),
            )
        }
    }
}
