package com.openswipe.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.os.Build
import android.view.accessibility.AccessibilityWindowInfo
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.openswipe.OpenSwipeApp
import com.openswipe.action.ActionDispatcher
import com.openswipe.action.ActionDispatcherImpl
import com.openswipe.gesture.GestureEngine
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
    private lateinit var overlayManager: OverlayManager
    private lateinit var gestureEngine: GestureEngine
    private lateinit var actionDispatcher: ActionDispatcher
    private val foreground = ForegroundWindow()
    private val keepAlive = KeepAliveConnection()

    // Phase 1 保活增强: 1x1px 透明 overlay 窗口，提高进程优先级
    // 参考 reference implementation A11yService.useAliveOverlayView() 策略
    private var keepAliveView: View? = null
    private var screenReceiverRegistered = false
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF && ::gestureEngine.isInitialized) {
                gestureEngine.cancelActiveSession()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (::gestureEngine.isInitialized) cleanup()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        serviceInfo = serviceInfo?.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.DEFAULT or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            notificationTimeout = 0L
        }

        val app = application as OpenSwipeApp

        val configFlow = app.gestureConfigFlow
        overlayManager = OverlayManager(this, windowManager)
        actionDispatcher = ActionDispatcherImpl(this)
        gestureEngine = GestureEngine(configFlow, actionDispatcher, overlayManager)

        gestureEngine.start()
        _serviceState.value = ServiceState.CONNECTED

        if (!screenReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                screenOffReceiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            screenReceiverRegistered = true
        }

        // 启动前台保活服务 — 关键：防止进程被杀后不恢复
        keepAlive.connect(this)

        // Phase 1 保活增强: 添加 1x1px 透明 overlay 窗口
        // 持有 TYPE_ACCESSIBILITY_OVERLAY 窗口使系统对进程有更高保护优先级
        // Issue #5: 保活策略持续改进中
        try {
            keepAliveView = View(this).apply {
                setBackgroundColor(Color.TRANSPARENT)
            }
            val keepAliveParams = WindowManager.LayoutParams(
                1, 1,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.START or Gravity.TOP
                x = 0; y = 0
            }
            windowManager.addView(keepAliveView, keepAliveParams)
        } catch (_: Exception) { /* overlay 添加失败不影响核心功能 */ }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        if (!::gestureEngine.isInitialized) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            // Ignore the non-interactive feedback surface. Changes to the active
            // application window cancel even between two windows of one package.
            if (Build.VERSION.SDK_INT < 28 || (event.windowChanges and AccessibilityEvent.WINDOWS_CHANGE_ACTIVE) != 0) {
                val active = windows.firstOrNull { it.isActive && it.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY }
                if (active != null) foreground.observeActiveId(active.id, gestureEngine::onForegroundAppChanged)
            }
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            val windowId = event.windowId
            foreground.observe(pkg, windowId, gestureEngine::onForegroundAppChanged)
        }
    }

    override fun onInterrupt() {
        // 手势类服务不提供持续反馈；中断时清理在途会话。
        if (::gestureEngine.isInitialized) gestureEngine.cancelActiveSession()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::gestureEngine.isInitialized) gestureEngine.onConfigurationChanged()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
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
        if (::gestureEngine.isInitialized) gestureEngine.stop()
        if (::overlayManager.isInitialized) overlayManager.removeAll()

        // 移除 1x1 保活 overlay 窗口
        keepAliveView?.let { view ->
            try {
                if (view.windowToken != null) windowManager.removeView(view)
            } catch (_: Exception) {}
            keepAliveView = null
        }

        instance = null
        _serviceState.value = ServiceState.DISCONNECTED
        // 注意: 不主动停止 KeepAliveService，让系统自动重启 AccessibilityService
        // 时能重新走 onServiceConnected 流程 (Phase 1 改进 3)
    }

    fun doPerformGlobalAction(actionId: Int): Boolean {
        return performGlobalAction(actionId)
    }

    enum class ServiceState { DISCONNECTED, CONNECTED }
}
