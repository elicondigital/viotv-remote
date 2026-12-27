package dev.tvhome.remote

import android.app.Application
import android.os.Build
import dev.tvhome.remote.companion.CompanionClient
import dev.tvhome.remote.companion.UnavailableCompanionClient
import dev.tvhome.remote.data.DeviceStore
import dev.tvhome.remote.pairing.ClientCertificateStore
import dev.tvhome.remote.protocol.DeviceIdentity
import dev.tvhome.remote.remote.RemoteSession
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

    override fun onCreate() {
        super.onCreate()
        certificates = ClientCertificateStore(File(filesDir, "certs"))
        store = DeviceStore(File(filesDir, "devices.db"))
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
    }
}
