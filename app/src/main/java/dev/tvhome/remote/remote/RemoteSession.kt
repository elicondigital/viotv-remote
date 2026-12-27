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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min

class RemoteSession internal constructor(
    certificates: ClientCertificateStore,
    private val store: DeviceStore,
    private val identity: DeviceIdentity,
    private val transportFactory: RemoteTransportFactory,
    private val reconnectBaseDelayMs: Long,
) {
    constructor(
        certificates: ClientCertificateStore,
        store: DeviceStore,
        identity: DeviceIdentity,
    ) : this(
        certificates = certificates,
        store = store,
        identity = identity,
        transportFactory = SslRemoteTransportFactory(certificates),
        reconnectBaseDelayMs = 1_000L,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sendMutex = Mutex()
    private val connectMutex = Mutex()
    private val machine = ConnectionStateMachine()
    private val ime = ImeSession()
    private val running = AtomicBoolean(false)
    private val gate = ConnectionGate()

    private var socket: RemoteTransport? = null
    private var socketGeneration: Long = 0L
    private var readerJob: Job? = null
    private var reconnectJob: Job? = null
    private var target: SavedDevice? = null
    private var liveDevice: SavedDevice? = null
    private var features: Int = RemoteFeature.REQUESTED
    private var backoffMs = reconnectBaseDelayMs
    private var voiceWaiter: ((ParsedRemoteMessage.VoiceBegin) -> Unit)? = null

    internal val connectOpenCount = AtomicInteger(0)

    private val _snapshot = MutableStateFlow(RemoteUiSnapshot())
    val snapshot: StateFlow<RemoteUiSnapshot> = _snapshot

    fun connect(device: SavedDevice, reconnecting: Boolean = false) {
        target = device
        running.set(true)
        scope.launch {
            connectMutex.withLock {
                val current = liveDevice
                val sameTarget = current != null &&
                    current.host == device.host &&
                    current.remotePort == device.remotePort
                val generation = gate.beginConnect(sameLiveTarget = sameTarget, force = !sameTarget)
                    ?: return@withLock
                liveDevice = device
                reconnectJob?.cancel()
                machine.on(if (reconnecting) ConnectionEvent.RETRY else ConnectionEvent.START_CONNECT)
                publish(if (reconnecting) "Reconnecting to ${device.name}" else "Connecting to ${device.name}")
                openSocket(device, generation)
            }
        }
    }

    fun disconnect(userInitiated: Boolean = true) {
        running.set(!userInitiated && target != null)
        reconnectJob?.cancel()
        readerJob?.cancel()
        gate.invalidate()
        liveDevice = if (userInitiated) null else liveDevice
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

    internal fun currentGeneration(): Long = gate.activeGeneration

    internal fun currentSocketClosed(): Boolean = socket?.isClosed ?: true

    internal fun handleDropForTest(generation: Long, error: Exception) {
        handleDrop(generation, error)
    }

    private suspend fun openSocket(device: SavedDevice, generation: Long) {
        try {
            if (!gate.isCurrent(generation)) return
            closeSocket()
            readerJob?.cancel()
            val next = transportFactory.open(device)
            connectOpenCount.incrementAndGet()
            if (!gate.isCurrent(generation)) {
                runCatching { next.close() }
                return
            }
            socket = next
            socketGeneration = generation
            ime.reset()
            startReader(next, device, generation)
        } catch (error: Exception) {
            handleDrop(generation, error)
        }
    }

    private fun startReader(active: RemoteTransport, device: SavedDevice, generation: Long) {
        readerJob = scope.launch {
            val deframer = FrameDeframer()
            val input = active.inputStream
            val buf = ByteArray(8192)
            var heard = false
            try {
                while (isActive && running.get() && gate.isCurrent(generation)) {
                    val n = input.read(buf)
                    if (n < 0) throw IOException("TV closed the connection")
                    heard = true
                    val frames = deframer.feed(buf.copyOf(n))
                    frames.forEach { handleFrame(it, device, generation) }
                }
            } catch (error: Exception) {
                if (!gate.isCurrent(generation)) return@launch
                if (!heard) {
                    handleDrop(generation, IOException("TV refused the remote certificate. Pair again if needed.", error))
                } else {
                    handleDrop(generation, error)
                }
            }
        }
    }

    private fun handleFrame(raw: ByteArray, device: SavedDevice, generation: Long) {
        if (!gate.isCurrent(generation)) return
        when (val message = RemoteMessages.parse(raw)) {
            is ParsedRemoteMessage.Configure -> {
                features = RemoteFeature.REQUESTED and message.features
                if (features and RemoteFeature.KEY == 0) {
                    features = features or RemoteFeature.KEY
                }
                send(RemoteMessages.configure(features, identity), generation)
                val updated = device.copy(
                    manufacturer = message.vendor.ifBlank { device.manufacturer },
                    model = message.model.ifBlank { device.model },
                    name = device.name.ifBlank { listOf(message.vendor, message.model).filter { it.isNotBlank() }.joinToString(" ") },
                )
                store.upsert(updated)
                target = updated
            }
            is ParsedRemoteMessage.SetActive -> {
                send(RemoteMessages.setActive(features), generation)
                markConnected(device, generation)
            }
            is ParsedRemoteMessage.PingRequest -> {
                send(RemoteMessages.pingResponse(message.value), generation)
                if (machine.status != ConnectionStatus.CONNECTED) markConnected(device, generation)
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

    private fun markConnected(device: SavedDevice, generation: Long) {
        if (!gate.markConnected(generation)) return
        backoffMs = reconnectBaseDelayMs
        machine.on(ConnectionEvent.CONNECTED)
        val updated = device.copy(lastConnectedAt = System.currentTimeMillis(), paired = true)
        store.upsert(updated)
        target = updated
        liveDevice = updated
        _snapshot.update {
            it.copy(
                status = ConnectionStatus.CONNECTED,
                statusDetail = "Connected",
                activeDevice = updated,
                errorMessage = null,
            )
        }
    }

    private fun handleDrop(generation: Long, error: Exception) {
        if (!gate.shouldHandleDrop(generation)) return
        closeSocket(generation)
        if (!running.get()) {
            liveDevice = null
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
            if (!running.get()) return@launch
            connectMutex.withLock {
                val generation = gate.beginConnect(sameLiveTarget = true, force = false) ?: return@withLock
                machine.on(ConnectionEvent.RETRY)
                publish("Reconnecting to ${device.name}")
                openSocket(device, generation)
            }
        }
    }

    private fun send(payload: ByteArray, generation: Long = gate.activeGeneration) {
        scope.launch {
            sendMutex.withLock {
                if (!gate.isCurrent(generation)) return@withLock
                val active = socket ?: return@withLock
                try {
                    VarintFraming.writeFrame(active.outputStream, payload)
                } catch (error: Exception) {
                    handleDrop(generation, error)
                }
            }
        }
    }

    private fun closeSocket(generation: Long? = null) {
        if (generation != null && socketGeneration != 0L && generation != socketGeneration) {
            return
        }
        runCatching { socket?.close() }
        socket = null
        socketGeneration = 0L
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
