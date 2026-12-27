package dev.tvhome.remote

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.input.HardwareVolumeMapper
import dev.tvhome.remote.ui.RemoteViewModel
import dev.tvhome.remote.ui.VioTvApp
import dev.tvhome.remote.ui.VioTvTheme

class MainActivity : ComponentActivity() {
    private val viewModel: RemoteViewModel by viewModels()
    private var pendingMicAction by mutableStateOf<MicAction?>(null)
    private var inForeground = false

    private val micPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingMicAction
        pendingMicAction = null
        if (granted && action != null) {
            when (action) {
                MicAction.TV_VOICE -> viewModel.startTvVoice()
                MicAction.PHONE_DICTATION -> viewModel.startPhoneDictation()
            }
        }
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    private val phonePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPhonePermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShareIntent(intent)
        setContent {
            VioTvTheme {
                VioTvApp(
                    viewModel = viewModel,
                    onNeedMic = { action ->
                        pendingMicAction = action
                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onNeedNotifications = { maybeRequestNotifications() },
                    onNeedPhoneState = {
                        phonePermission.launch(Manifest.permission.READ_PHONE_STATE)
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        inForeground = true
        viewModel.onResume()
    }

    override fun onPause() {
        inForeground = false
        super.onPause()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val connected = viewModel.state.value.snapshot.status == ConnectionStatus.CONNECTED
        val intercept = HardwareVolumeMapper.shouldIntercept(
            keyCode = event.keyCode,
            hardwareVolumeEnabled = viewModel.state.value.hardwareVolumeEnabled,
            connected = connected,
            inForeground = inForeground,
        )
        if (intercept) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                HardwareVolumeMapper.tvKeyForPhoneKey(event.keyCode)?.let { viewModel.key(it) }
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        viewModel.handleSharedText(text)
        intent.action = null
    }

    private fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT < 33) return
        val app = application as VioTvApplication
        if (app.preferences.askedNotifications) return
        app.preferences.askedNotifications = true
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

enum class MicAction { TV_VOICE, PHONE_DICTATION }
