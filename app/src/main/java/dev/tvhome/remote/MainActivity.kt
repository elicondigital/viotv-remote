package dev.tvhome.remote

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.tvhome.remote.ui.RemoteViewModel
import dev.tvhome.remote.ui.VioTvApp
import dev.tvhome.remote.ui.VioTvTheme

class MainActivity : ComponentActivity() {
    private val viewModel: RemoteViewModel by viewModels()
    private var pendingMicAction by mutableStateOf<MicAction?>(null)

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VioTvTheme {
                VioTvApp(
                    viewModel = viewModel,
                    onNeedMic = { action ->
                        pendingMicAction = action
                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
    }
}

enum class MicAction { TV_VOICE, PHONE_DICTATION }
