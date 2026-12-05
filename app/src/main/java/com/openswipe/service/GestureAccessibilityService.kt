package com.openswipe.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import com.openswipe.OpenSwipeApp
import com.openswipe.action.ActionDispatcherImpl
import com.openswipe.diag.Diag
import com.openswipe.gesture.GestureEngine
import com.openswipe.util.PermissionHelper
import com.openswipe.overlay.OverlayManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GestureAccessibilityService : AccessibilityService() {

    companion object {
        private val _serviceState = MutableStateFlow(ServiceState.DISCONNECTED)
        val serviceState: StateFlow<ServiceState> = _serviceState.asStateFlow()

        private var instance: GestureAccessibilityService? = null
        fun getInstance(): GestureAccessibilityService? = instance
    }

    private lateinit var windowManager: WindowManager
    private var gestureEngine: GestureEngine? = null
    private val foreground = ForegroundWindow()
    private val keepAlive = KeepAliveConnection()

    // 1x1px transparent overlay raises the process priority while the service is connected.
    private var keepAliveView: View? = null
    private var screenReceiverRegistered = false
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) gestureEngine?.cancelActiveSession()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Diag.i("Service", "onServiceConnected")
        runCatching { connectService() }.onFailure { error ->
            Diag.e("Service", "initialization failed; gesture capture is off", error)
            Diag.note("service", "INIT_FAILED: ${error.javaClass.simpleName}: ${error.message}")
        }
    }

    private fun connectService() {
        if (gestureEngine != null) cleanup()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        serviceInfo = serviceInfo?.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.DEFAULT or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            notificationTimeout = 0L
        }

        val app = application as OpenSwipeApp
        val overlays = OverlayManager(this, windowManager)
        // Reconnect restores the saved gesture config without creating an Activity/task.
        val engine = GestureEngine(app.gestureConfigFlow, app.uiForeground, ActionDispatcherImpl(this), overlays, this)
        gestureEngine = engine
        engine.start()
        _serviceState.value = ServiceState.CONNECTED
        Diag.note("service", "CONNECTED")
        val others = PermissionHelper.otherEnabledAccessibilityServices(this)
        Diag.note("otherAccessibility", if (others.isEmpty()) "none" else others.joinToString { it.second })
        if (others.isNotEmpty()) Diag.w("Service", "other enabled accessibility services: ${others.joinToString { it.second }}")

        if (!screenReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                screenOffReceiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            screenReceiverRegistered = true
        }

        keepAlive.connect(this)

        try {
            keepAliveView = View(this).apply { setBackgroundColor(Color.TRANSPARENT) }
            val keepAliveParams = WindowManager.LayoutParams(
                1, 1,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.START or Gravity.TOP
                x = 0
                y = 0
            }
            windowManager.addView(keepAliveView, keepAliveParams)
        } catch (error: RuntimeException) {
            Diag.e("Service", "keep-alive window failed", error)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val engine = gestureEngine ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (Build.VERSION.SDK_INT < 28 || (event.windowChanges and AccessibilityEvent.WINDOWS_CHANGE_ACTIVE) != 0) {
                val active = windows.firstOrNull { it.isActive && it.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY }
                if (active != null) {
                    val changed = foreground.observeActiveId(active.id) { engine.onForegroundAppChanged() }
                    if (changed) Diag.i("Window", "active id=${active.id} type=${active.type}")
                }
            }
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            val windowId = event.windowId
            val changed = foreground.observe(pkg, windowId) { engine.onForegroundAppChanged() }
            if (changed) Diag.i("Window", "state pkg=$pkg id=$windowId")
        }
    }

    override fun onInterrupt() {
        Diag.w("Service", "onInterrupt")
        gestureEngine?.cancelActiveSession()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        gestureEngine?.onConfigurationChanged()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Diag.i("Service", "onUnbind")
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        Diag.i("Service", "onDestroy")
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        keepAlive.disconnect(this)
        if (screenReceiverRegistered) {
            try {
                unregisterReceiver(screenOffReceiver)
            } catch (_: Exception) {
            }
            screenReceiverRegistered = false
        }
        val engine = gestureEngine
        gestureEngine = null
        engine?.stop()

        keepAliveView?.let { view ->
            try {
                if (view.windowToken != null) windowManager.removeView(view)
            } catch (_: Exception) {
            }
            keepAliveView = null
        }

        instance = null
        _serviceState.value = ServiceState.DISCONNECTED
        Diag.note("service", "DISCONNECTED")
        // Do not stop KeepAliveService: the system restarts the accessibility service
        // through onServiceConnected, which restores the saved configuration.
    }

    fun doPerformGlobalAction(actionId: Int): Boolean {
        return performGlobalAction(actionId)
    }

    /**
     * Deterministic check of the edge pipeline. The injected swipe carries
     * FLAG_IS_ACCESSIBILITY_EVENT (0x800), exactly the event that the removed
     * guard used to drop. It will execute the left partition's action.
     */
    fun runSelfTest(): Boolean {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val bounds = if (Build.VERSION.SDK_INT >= 30) {
            wm.currentWindowMetrics.bounds
        } else {
            val metrics = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            android.graphics.Rect(0, 0, metrics.widthPixels, metrics.heightPixels)
        }
        if (bounds.width() <= 0 || bounds.height() <= 0) return false
        val y = bounds.centerY().toFloat()
        val path = Path().apply {
            moveTo(bounds.left + 1f, y)
            lineTo(bounds.left + bounds.width() * 0.3f, y)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 300L))
            .build()
        val accepted = dispatchGesture(gesture, null, null)
        Diag.i("SelfTest", "inject left-edge swipe accepted=$accepted")
        return accepted
    }

    /** Delay gives the user time to leave the app; sensors are off while it is foreground. */
    fun scheduleSelfTest(delayMs: Long) {
        Diag.i("SelfTest", "scheduled in ${delayMs}ms; sensors stay active in-app")
        Handler(Looper.getMainLooper()).postDelayed({
            gestureEngine?.forceResetReplay()
            runSelfTest()
        }, delayMs)
    }

    enum class ServiceState { DISCONNECTED, CONNECTED }
}
