package com.openswipe.gesture

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import com.openswipe.action.ActionDispatcher
import com.openswipe.action.ActionResult
import com.openswipe.diag.Diag
import com.openswipe.feedback.ActionFeedback
import com.openswipe.feedback.FeedbackView
import com.openswipe.model.*
import com.openswipe.overlay.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

class GestureEngine(
    private val configFlow: StateFlow<GestureConfig>,
    private val uiForeground: StateFlow<Boolean>,
    private val actionDispatcher: ActionDispatcher,
    private val overlays: OverlayManager,
    service: AccessibilityService,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val context = overlays.context
    private val effects = ActionFeedback(context)

    private data class Sensor(val group: EdgeConfig, val span: EdgeSpan, val edgeLength: Int, val thickness: Int) {
        val edge get() = group.edge
        val tag get() = "sensor_${edge.name}_${span.start}_${span.end}"
    }

    private val sensors = mutableSetOf<Sensor>()
    private val relay = TouchRelay(service, ::setSensorsTouchable)
    private var owner: EdgeGestureDetector? = null
    private var feedback: FeedbackView? = null
    private var debugView: DebugOverlayView? = null
    private val debugRects = mutableMapOf<String, Rect>()
    private var debugTouches = 0
    private var debugIgnored = 0
    private var lastDebug = ""
    private var current = GestureConfig()
    private var uiActive = false

    private val listener = object : GestureSessionListener {
        override val replayInProgress: Boolean get() = relay.isBusy

        override fun claim(owner: EdgeGestureDetector): Boolean {
            if (this@GestureEngine.owner != null) {
                Diag.w("Touch", "claim rejected: another session is active")
                cancelActiveSession()
                return false
            }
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
            surface.secondaryThreshold = SwipeDecision.secondaryThreshold(part, current.minSwipeThresholdPx)
                ?: Float.POSITIVE_INFINITY
            surface.updateGestureState(edge, x, y, stretch.coerceAtMost(current.peakThreshold), current.peakThreshold, true)
        }

        override fun release(owner: EdgeGestureDetector, action: ActionNode) {
            if (!settle(owner)) return
            Diag.i("Touch", "settled as action: ${action.label}")
            val settings = current
            scope.launch {
                val result = try {
                    actionDispatcher.dispatch(action)
                } catch (error: SecurityException) {
                    Diag.e("Action", "dispatch blocked: ${action.label}", error)
                    return@launch
                }
                Diag.i("Action", "${action.label} -> $result")
                if (result == ActionResult.Success) effects.onExecuted(settings.soundEnabled, settings.vibrationMs)
            }
        }

        override fun replay(owner: EdgeGestureDetector, source: View, touch: TouchReplay) {
            if (!settle(owner)) return
            val kind = if (touch is TouchReplay.Tap) "tap" else "trail"
            Diag.i("Touch", "settled as replay: $kind")
            relay.replay(source, touch)
        }

        override fun cancelled(owner: EdgeGestureDetector) {
            if (this@GestureEngine.owner === owner) {
                this@GestureEngine.owner = null
                clearFeedback()
            }
        }

        override fun debug(edge: Edge, x: Float, y: Float, phase: String, detail: String) {
            if (phase == "DOWN") debugTouches += 1
            if (phase == "IGNORED") debugIgnored += 1
            lastDebug = "last: $phase $edge (${x.toInt()},${y.toInt()}) $detail"
            val view = debugView ?: return
            view.touch(x, y, markerColor(phase))
            view.setStatus(statusLines())
        }
    }

    private fun settle(detector: EdgeGestureDetector): Boolean {
        if (detector !== owner) {
            Diag.w("Touch", "settle ignored: detector is not the owner")
            return false
        }
        owner = null
        if (configFlow.value != current) {
            clearFeedback()
            Diag.w("Touch", "settle discarded: config changed during the gesture")
            return false
        }
        val surface = feedback
        surface?.release { if (feedback === surface) clearFeedback() }
        return true
    }

    private fun setSensorsTouchable(touchable: Boolean): Boolean {
        var updated = true
        for (sensor in sensors.toList()) {
            if (!overlays.setTouchable(sensor.tag, touchable)) {
                updated = false
                if (touchable) {
                    // Replace a sensor that failed to come back after replay instead of
                    // leaving a tracked, permanently untouchable window behind.
                    Diag.w("Sensors", "restore failed for ${sensor.tag}; recreating")
                    overlays.removeWindow(sensor.tag)
                    sensors.remove(sensor)
                    addSensor(sensor)
                }
            }
        }
        return updated
    }

    fun start() {
        Diag.i("Engine", "start")
        scope.launch {
            configFlow.combine(uiForeground, ::Pair).collect { (config, foreground) ->
                val foregroundChanged = uiActive != foreground
                uiActive = foreground
                applyConfig(config, force = foregroundChanged)
            }
        }
    }

    private fun applyConfig(next: GestureConfig, force: Boolean = false) {
        if (!force && current == next) return
        cancelActiveSession()
        val recognitionChanged = current.dampingFactor != next.dampingFactor ||
            current.minSwipeThresholdPx != next.minSwipeThresholdPx ||
            current.peakThreshold != next.peakThreshold ||
            current.replayPolicy != next.replayPolicy
        current = next
        Diag.i("Engine", "apply ready=${next.ready} service=${next.serviceEnabled} readError=${next.configReadError} " +
            "uiForeground=$uiActive damping=${next.dampingFactor} threshold=${next.minSwipeThresholdPx}")
        reconcileSensors(force || recognitionChanged)
    }

    private fun reconcileSensors(force: Boolean = false) {
        val screen = screenBounds()
        val density = context.resources.displayMetrics.density
        val expected = if (!current.capturesEdges) emptySet() else buildSet {
            for (edge in Edge.entries) {
                val group = current.edges[edge] ?: continue
                val length = EdgeGeometry.length(edge, screen)
                val thickness = current.triggerThicknessPx(edge, density)
                for (span in EdgeGeometry.activeSpans(group, screen, thickness)) {
                    add(Sensor(group, span, length, thickness))
                }
            }
        }
        for (sensor in sensors.toList()) {
            if (force || sensor !in expected) {
                Diag.i("Sensors", "remove ${sensor.tag}")
                overlays.removeWindow(sensor.tag)
                sensors.remove(sensor)
                debugRects.remove(sensor.tag)
            }
        }
        for (sensor in expected) if (sensor !in sensors) addSensor(sensor)
        Diag.note("sensors", if (sensors.isEmpty()) "0" else sensors.joinToString(" ") { it.tag })
        if (expected.isEmpty() && current.capturesEdges) {
            Diag.w("Sensors", "no spans on ${screen.width}x${screen.height}: ${explain(screen, density)}")
        }
        syncDebugWindow()
    }

    private fun explain(screen: DisplayRect, density: Float): String = Edge.entries.joinToString("; ") { edge ->
        val group = current.edges[edge]
        if (group == null) "$edge=missing"
        else "enabled=${group.enabled} parts=${group.partitions.size} " +
            "actions=${group.partitions.joinToString(",") { if (it.primary == ActionNode.NoAction) "none" else it.primary.id }}" +
            " spans=${EdgeGeometry.activeSpans(group, screen, current.triggerThicknessPx(edge, density)).size}"
    }

    fun cancelActiveSession() {
        val active = owner
        owner = null
        active?.cancel()
        clearFeedback()
        relay.cancelPending()
    }

    /** Used by the developer self-test: a stuck replay must not swallow the injected probe. */
    internal fun forceResetReplay() {
        relay.forceReset()
        clearFeedback()
        owner = null
    }

    fun onForegroundAppChanged() {
        Diag.i("Engine", "active window changed; cancel session")
        cancelActiveSession()
    }

    internal fun onConfigurationChanged() {
        Diag.i("Engine", "configuration changed")
        applyConfig(current, force = true)
    }

    fun stop() {
        Diag.i("Engine", "stop")
        scope.cancel()
        cancelActiveSession()
        overlays.removeAll()
        sensors.clear()
        debugView = null
        debugRects.clear()
        relay.stop()
        Diag.note("sensors", "stopped")
    }

    private fun clearFeedback() {
        val old = feedback ?: return
        feedback = null
        old.cancel()
        overlays.removeWindow("feedback")
    }

    private fun addSensor(sensor: Sensor) {
        val edge = sensor.edge
        val band = EdgeGeometry.band(edge, alongStart = sensor.span.start, alongEnd = sensor.span.end,
            thicknessPx = sensor.thickness)
        val detector = EdgeGestureDetector(
            group = sensor.group, config = current,
            alongStart = sensor.span.start, edgeLength = sensor.edgeLength,
            slop = ViewConfiguration.get(context).scaledTouchSlop, holdMs = ViewConfiguration.getLongPressTimeout().toLong(),
            listener = listener,
        )
        val window = OverlayWindowFactory.createEdgeSensor(context, edge, band, touchable = !relay.isBusy,
            onTouchListener = detector::onTouchEvent,
            onPlaced = { view -> onSensorPlaced(sensor, view) })
        if (overlays.addWindow(sensor.tag, window)) {
            sensors.add(sensor)
            Diag.i("Sensors", "add ${sensor.tag} band=${band.x},${band.y},${band.width}x${band.height}")
        } else {
            Diag.e("Sensors", "add failed ${sensor.tag} band=${band.x},${band.y},${band.width}x${band.height}")
        }
    }

    private fun onSensorPlaced(sensor: Sensor, view: com.openswipe.overlay.EdgeSensorView) {
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        debugRects[sensor.tag] = Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
        refreshDebug()
    }

    private fun syncDebugWindow() {
        val wanted = current.developerOverlay && current.capturesEdges
        if (wanted) {
            if (debugView == null) {
                val window = OverlayWindowFactory.createDebugWindow(context)
                if (overlays.addWindow("debug", window)) {
                    debugView = window.view as DebugOverlayView
                    Diag.i("DebugOverlay", "enabled")
                    refreshDebug()
                }
            }
        } else if (debugView != null) {
            overlays.removeWindow("debug")
            debugView = null
            Diag.i("DebugOverlay", "disabled")
        }
    }

    private fun refreshDebug() {
        val view = debugView ?: return
        val bands = mutableListOf<DebugOverlayView.Band>()
        for (sensor in sensors) {
            val rect = debugRects[sensor.tag] ?: continue
            val group = sensor.group
            for (index in group.partitions.indices) {
                val partStart = group.pixelBoundary(index, sensor.edgeLength)
                val partEnd = group.pixelBoundary(index + 1, sensor.edgeLength)
                val start = maxOf(partStart, sensor.span.start)
                val end = minOf(partEnd, sensor.span.end)
                if (start >= end) continue
                val localStart = start - sensor.span.start
                val localEnd = end - sensor.span.start
                val bandRect = when (sensor.edge) {
                    Edge.LEFT, Edge.RIGHT -> Rect(rect.left, rect.top + localStart, rect.right, rect.top + localEnd)
                    Edge.BOTTOM -> Rect(rect.left + localStart, rect.top, rect.left + localEnd, rect.bottom)
                }
                val part = group.partitions[index]
                bands += DebugOverlayView.Band(
                    label = "${edgeName(sensor.edge)}${index + 1} ${if (part.enabled) part.primary.label else "停用"}",
                    rect = bandRect,
                    color = if (part.enabled) part.color else Color.GRAY,
                )
            }
        }
        view.setBands(bands)
        view.setStatus(statusLines())
    }

    private fun statusLines(): List<String> {
        val bands = sensors.joinToString(" ") { "${it.edge.name.first()}:${it.thickness}px" }
        val parts = Edge.entries.joinToString("/") { current.edges[it]?.partitions?.size?.toString() ?: "0" }
        return listOf(
            "DEV  sensors=${sensors.size}  touches=$debugTouches  ignored=$debugIgnored",
            "uiFg=$uiActive  service=${current.serviceEnabled}  damping=${current.dampingFactor}",
            "${bands.ifBlank { "bands: none" }}  parts=$parts",
            lastDebug.ifBlank { "last: waiting for touch" },
        )
    }

    private fun edgeName(edge: Edge): String = when (edge) {
        Edge.LEFT -> "左"
        Edge.RIGHT -> "右"
        Edge.BOTTOM -> "底"
    }

    private fun markerColor(phase: String): Int = when (phase) {
        "DOWN" -> Color.WHITE
        "MOVE" -> Color.CYAN
        "DETECTED" -> Color.GREEN
        "ACTION" -> Color.BLUE
        "REPLAY" -> Color.rgb(255, 165, 0)
        "SWALLOW" -> Color.rgb(255, 152, 0)
        "DISCARD", "CANCEL" -> Color.RED
        else -> Color.GRAY
    }

    private fun edgeColor(edge: Edge): Int = when (edge) {
        Edge.LEFT -> Color.rgb(0, 191, 165)
        Edge.RIGHT -> Color.rgb(61, 90, 254)
        Edge.BOTTOM -> Color.rgb(255, 152, 0)
    }

    private fun screenBounds(): DisplayRect {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= 30) {
            val bounds = wm.currentWindowMetrics.bounds
            return DisplayRect(bounds.left, bounds.top, bounds.right, bounds.bottom)
        }
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        return DisplayRect(0, 0, metrics.widthPixels, metrics.heightPixels)
    }
}
