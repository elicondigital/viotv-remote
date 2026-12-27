package dev.tvhome.remote.ui

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.tvhome.remote.VioTvApplication
import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.data.RemoteUiSnapshot
import dev.tvhome.remote.data.SavedDevice
import dev.tvhome.remote.discovery.DiscoveredTv
import dev.tvhome.remote.discovery.TvDiscovery
import dev.tvhome.remote.pairing.PairingClient
import dev.tvhome.remote.pairing.PairingSession
import dev.tvhome.remote.protocol.AppLinks
import dev.tvhome.remote.protocol.AppShortcut
import dev.tvhome.remote.protocol.RemoteKeyCode
import dev.tvhome.remote.update.InstallLaunch
import dev.tvhome.remote.update.UpdateChecker
import dev.tvhome.remote.update.UpdateInstaller
import dev.tvhome.remote.voice.PhoneDictation
import dev.tvhome.remote.voice.TvVoiceStreamer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class RemoteScreenState(
    val snapshot: RemoteUiSnapshot = RemoteUiSnapshot(),
    val discovered: List<DiscoveredTv> = emptyList(),
    val saved: List<SavedDevice> = emptyList(),
    val pairingDevice: SavedDevice? = null,
    val pairingBusy: Boolean = false,
    val pairingError: String? = null,
    val keyboardOpen: Boolean = false,
    val keyboardDraft: String = "",
    val trackpadEnabled: Boolean = true,
    val updateBanner: UpdateBannerState = UpdateBannerState(),
    val tvVoiceActive: Boolean = false,
    val phoneDictationActive: Boolean = false,
    val customLinkDraft: String = "",
    val showCustomLink: Boolean = false,
    val banner: String? = null,
    val shortcuts: List<AppShortcut> = AppLinks.defaults,
)

class RemoteViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VioTvApplication
    private val discovery = TvDiscovery(application)
    private val pairingClient = PairingClient(app.certificates)
    private val tvVoice = TvVoiceStreamer(app.session)
    private val dictation = PhoneDictation(application)
    private var pairingSession: PairingSession? = null

    private val local = MutableStateFlow(RemoteScreenState(saved = app.store.load()))

    val state: StateFlow<RemoteScreenState> = combine(
        local,
        app.session.snapshot,
        discovery.devices,
    ) { ui, snapshot, found ->
        ui.copy(snapshot = snapshot, discovered = found, saved = app.store.load())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, local.value)

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            app.session.onAppResumed()
        }
    }

    init {
        discovery.start()
        val connectivity = application.getSystemService(ConnectivityManager::class.java)
        runCatching { connectivity.registerDefaultNetworkCallback(networkCallback) }
        autoReconnect()
        checkForUpdate()
    }

    fun onResume() {
        discovery.start()
        app.session.onAppResumed()
        autoReconnect()
    }

    fun startDiscovery() {
        discovery.start()
    }

    fun addManualIp(ip: String) {
        val host = ip.trim()
        if (host.isBlank()) return
        discovery.addManual(host)
        connectOrPair(
            SavedDevice(
                id = UUID.randomUUID().toString(),
                name = host,
                host = host,
            ),
        )
    }

    fun selectDiscovered(tv: DiscoveredTv) {
        val existing = app.store.findByHost(tv.host)
        connectOrPair(
            existing ?: SavedDevice(
                id = UUID.randomUUID().toString(),
                name = tv.name,
                host = tv.host,
                remotePort = tv.port,
            ),
        )
    }

    fun selectSaved(device: SavedDevice) {
        connectOrPair(device)
    }

    fun submitPin(pin: String) {
        val session = pairingSession ?: return
        val device = local.value.pairingDevice ?: return
        viewModelScope.launch {
            local.value = local.value.copy(pairingBusy = true, pairingError = null)
            try {
                withContext(Dispatchers.IO) { session.submitPin(pin) }
                val paired = device.copy(
                    paired = true,
                    serverCertSha256 = session.serverFingerprint,
                )
                app.store.upsert(paired)
                closePairing()
                app.session.connect(paired)
            } catch (error: Exception) {
                local.value = local.value.copy(
                    pairingBusy = false,
                    pairingError = error.message ?: "Pairing failed",
                )
            }
        }
    }

    fun cancelPairing() {
        closePairing()
    }

    fun disconnect() {
        app.session.disconnect(userInitiated = true)
    }

    fun key(code: Int) {
        app.session.sendShortKey(code)
    }

    fun dpad(code: Int) = key(code)

    fun launch(shortcut: AppShortcut) {
        app.session.launchApp(shortcut.appLink)
    }

    fun launchCustom() {
        val link = local.value.customLinkDraft.trim()
        if (link.isEmpty()) return
        app.session.launchApp(link)
        local.value = local.value.copy(showCustomLink = false, customLinkDraft = "")
    }

    fun setCustomLinkDraft(value: String) {
        local.value = local.value.copy(customLinkDraft = value)
    }

    fun toggleCustomLink(show: Boolean) {
        local.value = local.value.copy(showCustomLink = show)
    }

    fun toggleTrackpad() {
        local.value = local.value.copy(trackpadEnabled = !local.value.trackpadEnabled)
    }

    fun setTrackpadEnabled(enabled: Boolean) {
        local.value = local.value.copy(trackpadEnabled = enabled)
    }

    fun dismissUpdate() {
        local.value = local.value.copy(
            updateBanner = local.value.updateBanner.copy(dismissed = true, message = null),
        )
    }

    fun startUpdate() {
        val update = local.value.updateBanner.update ?: return
        if (local.value.updateBanner.downloading) return
        viewModelScope.launch {
            local.value = local.value.copy(
                updateBanner = local.value.updateBanner.copy(
                    downloading = true,
                    progress = 0,
                    message = null,
                    dismissed = false,
                ),
            )
            try {
                val installer = UpdateInstaller(getApplication())
                val apk = withContext(Dispatchers.IO) {
                    installer.downloadApk(update.apkDownloadUrl) { pct ->
                        local.value = local.value.copy(
                            updateBanner = local.value.updateBanner.copy(progress = pct),
                        )
                    }
                }
                when (val launch = installer.launchInstaller(apk)) {
                    InstallLaunch.Started -> {
                        local.value = local.value.copy(
                            updateBanner = local.value.updateBanner.copy(
                                downloading = false,
                                progress = 100,
                                message = "Opening installer",
                            ),
                        )
                    }
                    InstallLaunch.NeedsUnknownSources -> {
                        local.value = local.value.copy(
                            updateBanner = local.value.updateBanner.copy(
                                downloading = false,
                                message = "Allow installs from VioTV, then tap Update again",
                            ),
                        )
                    }
                    is InstallLaunch.Failed -> {
                        local.value = local.value.copy(
                            updateBanner = local.value.updateBanner.copy(
                                downloading = false,
                                message = launch.message,
                            ),
                        )
                    }
                }
            } catch (error: Exception) {
                local.value = local.value.copy(
                    updateBanner = local.value.updateBanner.copy(
                        downloading = false,
                        message = error.message ?: "Update download failed",
                    ),
                )
            }
        }
    }

    private fun checkForUpdate() {
        viewModelScope.launch(Dispatchers.IO) {
            val found = UpdateChecker(dev.tvhome.remote.BuildConfig.VERSION_NAME).check() ?: return@launch
            local.value = local.value.copy(
                updateBanner = UpdateBannerState(update = found),
            )
        }
    }

    fun openKeyboard(open: Boolean) {
        local.value = local.value.copy(keyboardOpen = open)
    }

    fun setKeyboardDraft(value: String) {
        val previous = local.value.keyboardDraft
        local.value = local.value.copy(keyboardDraft = value)
        if (value.startsWith(previous) && value.length > previous.length) {
            app.session.sendImeText(value.substring(previous.length))
        } else if (previous.startsWith(value) && previous.length > value.length) {
            repeat(previous.length - value.length) { app.session.imeBackspace() }
        } else {
            app.session.sendImeText(value, replaceAll = true)
        }
    }

    fun sendKeyboard() {
        val draft = local.value.keyboardDraft
        if (draft.isNotEmpty()) {
            app.session.sendImeText(draft, replaceAll = true)
        }
    }

    fun keyboardBackspace() {
        val draft = local.value.keyboardDraft
        if (draft.isNotEmpty()) {
            local.value = local.value.copy(keyboardDraft = draft.dropLast(1))
        }
        app.session.imeBackspace()
    }

    fun keyboardClear() {
        local.value = local.value.copy(keyboardDraft = "")
        app.session.imeClear()
    }

    fun keyboardEnter() {
        app.session.imeEnter()
    }

    fun startTvVoice() {
        local.value = local.value.copy(tvVoiceActive = true, banner = "Listening with TV voice search…")
        tvVoice.start(viewModelScope) { error ->
            local.value = local.value.copy(tvVoiceActive = false, banner = error)
        }
    }

    fun stopTvVoice() {
        tvVoice.stop()
        local.value = local.value.copy(tvVoiceActive = false, banner = null)
    }

    fun startPhoneDictation() {
        local.value = local.value.copy(phoneDictationActive = true, keyboardOpen = true, banner = "Dictating on phone…")
        dictation.start(
            onPartial = { text -> local.value = local.value.copy(keyboardDraft = text) },
            onFinal = { text ->
                local.value = local.value.copy(keyboardDraft = text, phoneDictationActive = false, banner = null)
                app.session.sendImeText(text, replaceAll = false)
            },
            onError = { error ->
                local.value = local.value.copy(phoneDictationActive = false, banner = error)
            },
        )
    }

    fun stopPhoneDictation() {
        dictation.stop()
        local.value = local.value.copy(phoneDictationActive = false)
    }

    fun trackpad(action: TrackpadAction) {
        when (action) {
            TrackpadAction.TAP_OK -> key(RemoteKeyCode.DPAD_CENTER)
            TrackpadAction.SWIPE_LEFT -> key(RemoteKeyCode.DPAD_LEFT)
            TrackpadAction.SWIPE_RIGHT -> key(RemoteKeyCode.DPAD_RIGHT)
            TrackpadAction.SWIPE_UP -> key(RemoteKeyCode.DPAD_UP)
            TrackpadAction.SWIPE_DOWN -> key(RemoteKeyCode.DPAD_DOWN)
        }
    }

    override fun onCleared() {
        discovery.stop()
        dictation.stop()
        tvVoice.stop()
        closePairing()
        val connectivity = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
        runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
        super.onCleared()
    }

    private fun autoReconnect() {
        val snapshot = app.session.snapshot.value
        if (snapshot.status == ConnectionStatus.CONNECTED) return
        val last = app.store.load().filter { it.paired }.maxByOrNull { it.lastConnectedAt } ?: return
        app.session.connect(last, reconnecting = snapshot.status == ConnectionStatus.RECONNECTING)
    }

    private fun connectOrPair(device: SavedDevice) {
        if (device.paired) {
            app.session.connect(device)
            return
        }
        viewModelScope.launch {
            local.value = local.value.copy(pairingBusy = true, pairingError = null, pairingDevice = device)
            try {
                pairingSession = withContext(Dispatchers.IO) {
                    pairingClient.begin(device.host, device.pairingPort, clientName = "VioTV")
                }
                local.value = local.value.copy(pairingBusy = false)
            } catch (error: Exception) {
                local.value = local.value.copy(
                    pairingBusy = false,
                    pairingDevice = null,
                    banner = error.message ?: "Could not start pairing",
                )
            }
        }
    }

    private fun closePairing() {
        pairingSession?.close()
        pairingSession = null
        local.value = local.value.copy(pairingDevice = null, pairingBusy = false, pairingError = null)
    }
}
