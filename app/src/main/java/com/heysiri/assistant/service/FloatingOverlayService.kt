package com.heysiri.assistant.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.heysiri.assistant.MainActivity
import com.heysiri.assistant.data.AssistantRepository
import com.heysiri.assistant.ui.components.FloatingOrbButton
import com.heysiri.assistant.ui.theme.HeySiriTheme
import kotlin.math.roundToInt

/**
 * Displays a draggable floating Siri orb over other apps when `SYSTEM_ALERT_WINDOW` is granted.
 * Tapping the orb opens the translucent Siri bottom overlay and starts listening immediately.
 */
class FloatingOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ServiceNotificationHelper.createChannels(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "SYSTEM_ALERT_WINDOW permission not granted")
            stopSelf()
            return START_NOT_STICKY
        }

        runCatching {
            val notification = ServiceNotificationHelper.buildOverlayNotification(this)
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                ServiceNotificationHelper.NOTIFICATION_ID_OVERLAY,
                notification,
                type
            )
        }.onFailure { e ->
            Log.e(TAG, "Could not start overlay foreground service", e)
            stopSelf()
            return START_NOT_STICKY
        }

        if (composeView == null) {
            attachFloatingOrb()
        }
        AssistantRepository.setFloatingOrbRunning(true)
        return START_STICKY
    }

    private fun attachFloatingOrb() {
        val wm = windowManager ?: return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = 24
            y = 220
        }
        layoutParams = params

        val owner = OverlayLifecycleOwner().also {
            it.onCreate()
            it.onResume()
        }
        lifecycleOwner = owner

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                HeySiriTheme {
                    val state by AssistantRepository.state.collectAsState()
                    val audioLevel by AssistantRepository.audioLevel.collectAsState()
                    Box(
                        modifier = Modifier
                            .padding(8.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val lp = this@FloatingOverlayService.layoutParams
                                        ?: return@detectDragGestures
                                    lp.x = (lp.x - dragAmount.x.roundToInt()).coerceAtLeast(0)
                                    lp.y = (lp.y - dragAmount.y.roundToInt()).coerceAtLeast(40)
                                    runCatching { wm.updateViewLayout(this@apply, lp) }
                                }
                            }
                    ) {
                        FloatingOrbButton(
                            state = state,
                            audioLevel = audioLevel,
                            onClick = { launchAssistantOverlay() }
                        )
                    }
                }
            }
        }

        composeView = view
        runCatching { wm.addView(view, params) }
            .onFailure { Log.e(TAG, "Failed to add floating orb overlay", it) }
    }

    private fun launchAssistantOverlay() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(MainActivity.EXTRA_TRIGGER_LISTENING, true)
        }
        runCatching { startActivity(intent) }
    }

    override fun onDestroy() {
        composeView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        composeView = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        AssistantRepository.setFloatingOrbRunning(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    /**
     * Minimal Lifecycle/ViewModelStore/SavedState owner required to host a [ComposeView]
     * inside a [WindowManager] system overlay.
     */
    private class OverlayLifecycleOwner :
        LifecycleOwner,
        ViewModelStoreOwner,
        SavedStateRegistryOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateRegistryController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val viewModelStore: ViewModelStore get() = store
        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateRegistryController.savedStateRegistry

        fun onCreate() {
            savedStateRegistryController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        }

        fun onResume() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun onDestroy() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            store.clear()
        }
    }

    companion object {
        private const val TAG = "FloatingOverlayService"
        const val ACTION_START = "com.heysiri.assistant.action.START_OVERLAY"
        const val ACTION_STOP = "com.heysiri.assistant.action.STOP_OVERLAY"

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingOverlayService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
