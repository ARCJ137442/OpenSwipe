package com.openswipe.gesture

import android.content.Context
import android.graphics.Point
import android.os.Build
import android.util.DisplayMetrics
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import com.openswipe.action.ActionDispatcher
import com.openswipe.action.ActionResult
import com.openswipe.feedback.ActionFeedback
import com.openswipe.feedback.FeedbackView
import com.openswipe.model.*
import com.openswipe.overlay.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

class GestureEngine(
    private val configFlow: StateFlow<GestureConfig>,
    private val actionDispatcher: ActionDispatcher,
    private val overlays: OverlayManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val context = overlays.context
    private val effects = ActionFeedback(context)
    private val sensors = mutableMapOf<Edge, MutableList<String>>()
    private var owner: EdgeGestureDetector? = null
    private var feedback: FeedbackView? = null
    private var current = GestureConfig()

    private val listener = object : GestureSessionListener {
        override fun claim(owner: EdgeGestureDetector): Boolean {
            if (this@GestureEngine.owner != null) { cancelActiveSession(); return false }
            clearFeedback()
            this@GestureEngine.owner = owner
            return true
        }

        override fun progress(edge: Edge, x: Float, y: Float, stretch: Float, part: PartitionConfig) {
            if (!current.feedbackEnabled || stretch <= 0f) { clearFeedback(); return }
            val surface = feedback ?: run {
                val window = OverlayWindowFactory.createFeedbackWindow(context)
                if (!overlays.addWindow("feedback", window)) return
                (window.view as FeedbackView).also { feedback = it }
            }
            surface.curveColor = part.color
            surface.secondaryThreshold = if (part.triggerMode == TriggerMode.SWIPE && part.secondary != ActionNode.NoAction)
                part.secondaryDistancePx.coerceAtLeast(current.minSwipeThresholdPx + 1f) else Float.POSITIVE_INFINITY
            surface.updateGestureState(edge, x, y, stretch.coerceAtMost(current.peakThreshold), current.peakThreshold, true)
        }

        override fun release(owner: EdgeGestureDetector, action: ActionNode?) {
            if (owner !== this@GestureEngine.owner) return
            this@GestureEngine.owner = null
            if (configFlow.value != current) { clearFeedback(); return }
            val surface = feedback
            surface?.release { if (feedback === surface) clearFeedback() }
            if (action == null || action == ActionNode.NoAction) return
            val settings = current
            scope.launch {
                val result = try { actionDispatcher.dispatch(action) } catch (_: SecurityException) { return@launch }
                if (result == ActionResult.Success) effects.onExecuted(settings.soundEnabled, settings.vibrationMs)
            }
        }

        override fun cancelled(owner: EdgeGestureDetector) {
            if (this@GestureEngine.owner === owner) {
                this@GestureEngine.owner = null
                clearFeedback()
            }
        }
    }

    fun start() {
        scope.launch { configFlow.collect { applyConfig(it) } }
    }

    private fun applyConfig(next: GestureConfig, force: Boolean = false) {
        if (!force && current == next) return
        cancelActiveSession()
        val previous = current
        current = next
        val size = screenSize()
        for (edge in Edge.entries) {
            val globalChanged = previous.ready != next.ready || previous.serviceEnabled != next.serviceEnabled
            val thicknessChanged = if (edge == Edge.BOTTOM) previous.bottomTriggerHeightDp != next.bottomTriggerHeightDp
                else previous.edgeTriggerWidthDp != next.edgeTriggerWidthDp
            if (!force && !globalChanged && !thicknessChanged && previous.edges[edge] == next.edges[edge]) continue
            sensors.remove(edge)?.forEach(overlays::removeWindow)
            val group = next.edges[edge] ?: continue
            if (!next.ready || !next.serviceEnabled || !group.enabled) continue
            for ((index, part) in group.partitions.withIndex()) {
                if (part.enabled) addSensor(group, index, part, size)
            }
        }
    }

    fun cancelActiveSession() { owner?.cancel(); clearFeedback() }
    fun onForegroundAppChanged() = cancelActiveSession()
    fun onConfigurationChanged() = applyConfig(current, force = true)

    fun stop() {
        scope.cancel()
        cancelActiveSession()
        overlays.removeAll()
        sensors.clear()
    }

    private fun clearFeedback() {
        val old = feedback ?: return
        feedback = null
        old.cancel()
        overlays.removeWindow("feedback")
    }

    private fun addSensor(group: EdgeConfig, index: Int, part: PartitionConfig, size: Point) {
        val edge = group.edge
        val side = edge != Edge.BOTTOM
        val length = if (side) size.y else size.x
        // Integer pixel p belongs to i when i/N <= p/length < (i+1)/N.
        val start = group.pixelBoundary(index, length)
        val end = group.pixelBoundary(index + 1, length)
        if (end <= start) return
        val density = context.resources.displayMetrics.density
        val width = if (side) (current.edgeTriggerWidthDp * density).roundToInt() else end-start
        val height = if (side) end-start else (current.bottomTriggerHeightDp * density).roundToInt()
        val detector = EdgeGestureDetector(edge, part, current, ViewConfiguration.get(context).scaledTouchSlop,
            ViewConfiguration.getLongPressTimeout().toLong(), listener)
        val tag = "sensor_${edge.name}_$index"
        val window = OverlayWindowFactory.createEdgeSensor(context, edge, width, height, start,
            object : EdgeSensorView.OnEdgeTouchListener {
                override fun onEdgeTouch(edge: Edge, event: MotionEvent) = detector.onTouchEvent(event)
            })
        if (overlays.addWindow(tag, window)) sensors.getOrPut(edge) { mutableListOf() }.add(tag)
    }

    private fun screenSize(): Point {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= 30) {
            val bounds = wm.currentWindowMetrics.bounds
            return Point(bounds.width(), bounds.height())
        }
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        return Point(metrics.widthPixels, metrics.heightPixels)
    }
}
