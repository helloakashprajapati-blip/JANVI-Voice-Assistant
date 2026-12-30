package com.heysiri.assistant

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.heysiri.assistant.ui.AssistantScreen
import com.heysiri.assistant.ui.AssistantViewModel
import com.heysiri.assistant.ui.theme.HeySiriTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AssistantViewModel by viewModels()

    private val runtimePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissions()
        if (Settings.canDrawOverlays(this)) {
            viewModel.toggleFloatingOrbService(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            HeySiriTheme {
                AssistantScreen(
                    viewModel = viewModel,
                    onRequestRuntimePermissions = { requestAllRuntimePermissions() },
                    onRequestOverlayPermission = { requestOverlayPermission() }
                )
            }
        }

        handleTriggerIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTriggerIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }

    private fun handleTriggerIntent(intent: Intent?) {
        if (intent == null) return
        val shouldTrigger = intent.getBooleanExtra(EXTRA_TRIGGER_LISTENING, false) ||
            intent.action == Intent.ACTION_ASSIST
        if (!shouldTrigger) return

        val inlineCommand = intent.getStringExtra(EXTRA_INLINE_COMMAND)
        intent.removeExtra(EXTRA_TRIGGER_LISTENING)
        intent.removeExtra(EXTRA_INLINE_COMMAND)

        viewModel.handleWakeTrigger(inlineCommand)
    }

    private fun requestAllRuntimePermissions() {
        val permissions = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_CONTACTS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        runtimePermissionLauncher.launch(permissions.toTypedArray())
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            viewModel.refreshPermissions()
            return
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        overlayPermissionLauncher.launch(intent)
    }

    companion object {
        const val EXTRA_TRIGGER_LISTENING = "com.heysiri.assistant.extra.TRIGGER_LISTENING"
        const val EXTRA_INLINE_COMMAND = "com.heysiri.assistant.extra.INLINE_COMMAND"
    }
}
