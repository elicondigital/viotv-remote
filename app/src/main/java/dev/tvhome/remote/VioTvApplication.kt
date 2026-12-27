package dev.tvhome.remote

import android.app.Application
import android.os.Build
import dev.tvhome.remote.companion.CompanionClient
import dev.tvhome.remote.companion.UnavailableCompanionClient
import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.data.DeviceStore
import dev.tvhome.remote.data.RemotePreferences
import dev.tvhome.remote.pairing.ClientCertificateStore
import dev.tvhome.remote.protocol.DeviceIdentity
import dev.tvhome.remote.remote.RemoteSession
import dev.tvhome.remote.service.KeepAliveController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File

class VioTvApplication : Application() {
    lateinit var certificates: ClientCertificateStore
        private set
    lateinit var store: DeviceStore
        private set
    lateinit var session: RemoteSession
        private set
    lateinit var companion: CompanionClient
        private set
    lateinit var preferences: RemotePreferences
        private set
    lateinit var keepAlive: KeepAliveController
        private set

    val shareBanner = MutableStateFlow<String?>(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        certificates = ClientCertificateStore(File(filesDir, "certs"))
        store = DeviceStore(File(filesDir, "devices.db"))
        preferences = RemotePreferences(this)
        session = RemoteSession(
            certificates = certificates,
            store = store,
            identity = DeviceIdentity(
                model = Build.MODEL ?: "Android",
                vendor = Build.MANUFACTURER ?: "Android",
                osVersion = Build.VERSION.RELEASE ?: "14",
                appName = "VioTV",
                appVersion = BuildConfig.VERSION_NAME,
            ),
        )
        companion = UnavailableCompanionClient()
        keepAlive = KeepAliveController(this)
        keepAlive.bindPreferences(preferences.hardwareVolumeEnabled, preferences.autoPauseOnCall)
        scope.launch {
            session.snapshot.collect { snapshot ->
                keepAlive.onConnectionSnapshot(snapshot)
                val pending = keepAlive.pendingShareUrl
                if (snapshot.status == ConnectionStatus.CONNECTED && !pending.isNullOrBlank()) {
                    keepAlive.pendingShareUrl = null
                    session.launchApp(pending)
                    shareBanner.value = "Opening on TV"
                }
            }
        }
    }
}
