package com.openswipe.gesture

import android.content.Context
import android.graphics.Point
import android.os.Build
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import com.openswipe.action.ActionDispatcher
import com.openswipe.feedback.FeedbackView
import com.openswipe.model.ActionNode
import com.openswipe.overlay.Edge
import com.openswipe.overlay.EdgeSensorView
import com.openswipe.overlay.OverlayManager
import com.openswipe.overlay.OverlayWindowFactory
import com.openswipe.rule.CompiledRuleSet
import com.openswipe.rule.CompiledSection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Owns the edge sensor windows, the single active gesture session and the
 * full-screen feedback surface.
 *
 * A/B pilot invariants:
 * - rules are compiled per section and bound at DOWN;
 * - one session may produce at most one action;
 * - SWIPE only acts on a genuinely inward pull beyond the damped threshold;
 * - short pulls, edge scrolls, multi-touch, CANCEL and foreground changes
 *   produce zero actions;
 * - no synthetic tap replay is ever dispatched.
 */
class GestureEngine(
    private val configFlow: StateFlow<GestureConfig>,
    private val actionDispatcher: ActionDispatcher,
    private val overlayManager: OverlayManager,
    private val compiledRuleSetFlow: StateFlow<CompiledRuleSet>,
) {
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var currentConfig: GestureConfig = configFlow.value
    private var currentRuleSet: CompiledRuleSet? = null
    private var started = false

    private val tokenSource = AtomicLong()
    private val sensors = mutableListOf<SensorBinding>()
    private var feedbackView: FeedbackView? = null
    private var activeToken: Long? = null

    private val sessionListener = object : GestureSessionListener {
        override fun onSessionStart(token: Long): Boolean {
            if (activeToken != null) {
                // A second touch anywhere invalidates the first session.
                cancelActiveSession()
                return false
            }
            activeToken = token
            return true
        }

        override fun onSessionProgress(token: Long, edge: Edge, rawX: Float, rawY: Float, inwardPx: Float) {
            if (activeToken != token) return
            val peak = currentConfig.peakThreshold.coerceAtLeast(1f)
            val stretch = SwipeDecision.damped(inwardPx, currentConfig.dampingFactor)
                .coerceIn(0f, peak)
            feedbackView?.updateGestureState(edge, rawX, rawY, stretch, peak, true)
        }

        override fun onSessionRelease(token: Long) {
            if (activeToken != token) return
            activeToken = null
            feedbackView?.release()
        }

        override fun onSessionCancel(token: Long) {
            if (activeToken != token) return
            activeToken = null
            feedbackView?.cancel()
        }

        override fun onSessionAction(token: Long, action: ActionNode) {
            if (activeToken != token) return
            scope.launch { actionDispatcher.dispatch(action) }
        }
    }

    fun start() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope.launch {
            combine(configFlow, compiledRuleSetFlow) { config, ruleSet -> config to ruleSet }
                .collect { (newConfig, newRuleSet) ->
                    val old = currentConfig
                    currentConfig = newConfig
                    val rulesChanged = newRuleSet !== currentRuleSet
                    currentRuleSet = newRuleSet
                    if (!started) {
                        started = true
                        rebuildOverlays(newRuleSet)
                    } else if (rulesChanged
                        || old.edgeTriggerWidthDp != newConfig.edgeTriggerWidthDp
                        || old.bottomTriggerHeightDp != newConfig.bottomTriggerHeightDp
                    ) {
                        rebuildOverlays(newRuleSet)
                    } else if (old.feedbackEnabled != newConfig.feedbackEnabled) {
                        if (newConfig.feedbackEnabled) {
                            ensureFeedbackWindow()
                        } else {
                            cancelActiveSession()
                            removeFeedbackWindow()
                        }
                    }
                }
        }
    }

    fun stop() {
        cancelActiveSession()
        overlayManager.removeAll()
        sensors.clear()
        feedbackView = null
        scope.cancel()
        started = false
        currentRuleSet = null
    }

    fun onForegroundAppChanged(packageName: String) {
        // B pilot: any foreground change invalidates the in-flight session.
        // Per-app rule profiles are C, not part of this pilot.
        cancelActiveSession()
    }

    fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        cancelActiveSession()
        currentRuleSet?.let { rebuildOverlays(it) }
    }

    /** Called by the service on CANCEL/SCREEN_OFF/lifecycle boundaries. */
    fun cancelActiveSession() {
        activeToken = null
        sensors.forEach { it.detector.cancel() }
        feedbackView?.cancel()
    }

    private fun rebuildOverlays(ruleSet: CompiledRuleSet) {
        cancelActiveSession()
        overlayManager.removeAll()
        sensors.clear()
        feedbackView = null

        val metrics = overlayManager.context.resources.displayMetrics
        val screen = screenSize()
        val edgeWidthPx = dpToPx(currentConfig.edgeTriggerWidthDp, metrics)
        val bottomHeightPx = dpToPx(currentConfig.bottomTriggerHeightDp, metrics)
        val slop = ViewConfiguration.get(overlayManager.context).scaledTouchSlop
        val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()

        for (edge in Edge.entries) {
            val sections = ruleSet.sectionsFor(edge)
            sections.forEachIndexed { index, section ->
                addSensor(
                    edge = edge,
                    section = section,
                    index = index,
                    screen = screen,
                    edgeWidthPx = edgeWidthPx,
                    bottomHeightPx = bottomHeightPx,
                    slop = slop,
                    longPressTimeout = longPressTimeout,
                )
            }
        }

        if (currentConfig.feedbackEnabled && sensors.isNotEmpty()) {
            ensureFeedbackWindow()
        }
    }

    private fun addSensor(
        edge: Edge,
        section: CompiledSection,
        index: Int,
        screen: Point,
        edgeWidthPx: Int,
        bottomHeightPx: Int,
        slop: Int,
        longPressTimeout: Long,
    ) {
        val side = edge != Edge.BOTTOM
        val length = if (side) screen.y else screen.x
        if (length <= 0) return
        val startPx = (section.start * length).roundToInt().coerceIn(0, length)
        val endPx = (section.end * length).roundToInt().coerceIn(0, length)
        if (endPx <= startPx) return

        val width = if (side) edgeWidthPx else endPx - startPx
        val height = if (side) endPx - startPx else bottomHeightPx
        val offset = startPx
        if (width <= 0 || height <= 0) return

        val detector = EdgeGestureDetector(
            edge = edge,
            section = section,
            config = currentConfig,
            scaledTouchSlop = slop,
            longPressTimeoutMs = longPressTimeout,
            tokenSource = tokenSource,
            listener = sessionListener,
        )
        val listener = object : EdgeSensorView.OnEdgeTouchListener {
            override fun onEdgeTouch(edge: Edge, event: MotionEvent): Boolean =
                detector.onTouchEvent(event)
        }
        val window = OverlayWindowFactory.createEdgeSensor(
            context = overlayManager.context,
            edge = edge,
            widthPx = width,
            heightPx = height,
            offsetPx = offset,
            onTouchListener = listener,
        )
        val tag = "sensor_${edge.name.lowercase()}_${index}_${section.ruleId}"
        if (overlayManager.addWindow(tag, window)) {
            sensors += SensorBinding(tag, edge, section, detector)
        }
    }

    private fun ensureFeedbackWindow() {
        if (feedbackView != null) return
        val window = OverlayWindowFactory.createFeedbackWindow(overlayManager.context)
        if (overlayManager.addWindow(FEEDBACK_TAG, window)) {
            feedbackView = window.view as? FeedbackView
            feedbackView?.peakThreshold = currentConfig.peakThreshold
        }
    }

    private fun removeFeedbackWindow() {
        overlayManager.removeWindow(FEEDBACK_TAG)
        feedbackView = null
    }

    private fun screenSize(): Point {
        val windowManager = overlayManager.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            Point(bounds.width(), bounds.height())
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            Point(metrics.widthPixels, metrics.heightPixels)
        }
    }

    private fun dpToPx(dp: Float, metrics: DisplayMetrics): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, metrics).roundToInt()

    private data class SensorBinding(
        val tag: String,
        val edge: Edge,
        val section: CompiledSection,
        val detector: EdgeGestureDetector,
    )

    companion object {
        private const val FEEDBACK_TAG = "feedback"
    }
}
