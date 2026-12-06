package com.openswipe.gesture

import android.view.MotionEvent
import android.view.View
import com.openswipe.model.ActionNode
import com.openswipe.model.EdgeConfig
import com.openswipe.model.PartitionConfig
import com.openswipe.overlay.Edge
import com.openswipe.diag.Diag

internal interface GestureSessionListener {
    val replayInProgress: Boolean
    fun claim(owner: EdgeGestureDetector): Boolean
    fun progress(edge: Edge, x: Float, y: Float, stretch: Float, part: PartitionConfig)
    fun release(owner: EdgeGestureDetector, action: ActionNode)
    fun replay(owner: EdgeGestureDetector, source: View, touch: TouchReplay)
    fun cancelled(owner: EdgeGestureDetector)
    fun debug(edge: Edge, x: Float, y: Float, phase: String, detail: String)
}

/** One detector per edge; the DOWN position binds the partition for the whole stream. */
internal class EdgeGestureDetector(
    private val group: EdgeConfig,
    private val config: GestureConfig,
    private val alongStart: Int,
    private val edgeLength: Int,
    private val slop: Int,
    private val holdMs: Long,
    private val listener: GestureSessionListener,
) {
    private val edge = group.edge
    private data class Stream(
        val pointer: Int,
        val downTime: Long,
        val part: PartitionConfig,
        val session: PartitionSession,
        val trace: TouchTrace,
    ) {
        fun sample(point: ScreenPoint, time: Long) {
            trace.add(point)
            session.move(point.x - trace.start.x, point.y - trace.start.y, time - downTime)
        }
    }

    private var stream: Stream? = null

    fun onTouchEvent(source: View, event: MotionEvent): Boolean {
        // Self-injection protection is the replay queue plus FLAG_NOT_TOUCHABLE.
        // Do NOT test FLAG_IS_ACCESSIBILITY_EVENT (0x800): it is not service-specific,
        // and other accessibility services / OEM input handling can put it on the
        // user's real gesture. Checking it made every edge swipe show as IGNORED
        // with touches=0 even though the same physical touch was valid.
        if (listener.replayInProgress) {
            if (stream != null) cancel()
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                Diag.w("Replay", "$edge ignored synthetic/real DOWN while replaying (flags=0x${event.flags.toString(16)})")
            }
            listener.debug(edge, event.rawX, event.rawY, "IGNORED",
                "replayBusy action=${event.actionMasked} flags=0x${event.flags.toString(16)}")
            return true
        }
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            if (stream != null) { cancel(); return true }
            if (event.pointerCount != 1) return true
            if (!listener.claim(this)) return true
            // Use screen coordinates: the sensor window is inset by system bars,
            // so local coordinates would shift partition boundaries.
            val along = if (edge == Edge.BOTTOM) event.rawX else event.rawY
            val index = EdgeGeometry.partitionAt(group, alongPx = along, lengthPx = edgeLength)
            val part = group.partitions[index]
            Diag.i("Touch", "$edge DOWN along=${along.toInt()} index=$index " +
                "enabled=${part.enabled} mode=${part.triggerMode} raw=${event.rawX.toInt()},${event.rawY.toInt()} " +
                "flags=0x${event.flags.toString(16)}")
            listener.debug(edge, event.rawX, event.rawY, "DOWN", "idx=$index ${part.primary.label}")
            stream = Stream(event.getPointerId(0), event.downTime, part,
                PartitionSession(edge, part, config, slop, holdMs),
                TouchTrace(ScreenPoint(event.rawX, event.rawY), event.downTime, slop))
            return true
        }

        val active = stream ?: return true
        if (event.downTime != active.downTime) return true
        val pointerChanged = event.actionMasked == MotionEvent.ACTION_POINTER_UP ||
            event.actionMasked == MotionEvent.ACTION_POINTER_DOWN
        if (event.actionMasked == MotionEvent.ACTION_CANCEL || !active.session.keepSinglePointer(
                event.pointerCount, event.pointerCount == 1 && event.getPointerId(0) == active.pointer, pointerChanged,
            )) {
            cancel()
            return true
        }
        if (event.actionMasked != MotionEvent.ACTION_MOVE && event.actionMasked != MotionEvent.ACTION_UP) return true

        // Batch coordinates are local; translate them with the same raw/local offset as the current sample.
        val offsetX = event.rawX - event.x
        val offsetY = event.rawY - event.y
        for (i in 0 until event.historySize) {
            active.sample(ScreenPoint(event.getHistoricalX(i) + offsetX, event.getHistoricalY(i) + offsetY),
                event.getHistoricalEventTime(i))
        }
        val point = ScreenPoint(event.rawX, event.rawY)
        active.sample(point, event.eventTime)
        val dx = point.x - active.trace.start.x
        val dy = point.y - active.trace.start.y
        if (event.actionMasked == MotionEvent.ACTION_MOVE) {
            val stretch = active.session.stretchAt(dx, dy)
            listener.progress(edge, point.x, point.y, stretch, active.part)
            listener.debug(edge, point.x, point.y, if (stretch > 0f) "DETECTED" else "MOVE",
                "dx=${dx.toInt()} dy=${dy.toInt()}")
        } else {
            stream = null
            when (val outcome = active.session.finish(dx, dy)) {
                is PartitionSession.Outcome.Perform -> {
                    Diag.i("Touch", "$edge UP action=${outcome.action.label} dx=${dx.toInt()} dy=${dy.toInt()}")
                    listener.debug(edge, point.x, point.y, "ACTION", outcome.action.label)
                    listener.release(this, outcome.action)
                }
                PartitionSession.Outcome.Replay -> {
                    val touch = active.trace.replay(event.eventTime)
                    if (!config.replayPolicy.allows(touch)) {
                        val kind = if (touch is TouchReplay.Tap) "tap" else "trail"
                        Diag.i("Touch", "$edge UP swallowed $kind policy=${config.replayPolicy} dx=${dx.toInt()} dy=${dy.toInt()}")
                        listener.debug(edge, point.x, point.y, "SWALLOW", "policy=${config.replayPolicy} $kind")
                        listener.cancelled(this)
                    } else {
                        val kind = if (touch is TouchReplay.Tap) "tap" else "trail"
                        Diag.i("Touch", "$edge UP replay $kind dx=${dx.toInt()} dy=${dy.toInt()}")
                        listener.debug(edge, point.x, point.y, "REPLAY", "dx=${dx.toInt()}")
                        listener.replay(this, source, touch)
                    }
                }
                PartitionSession.Outcome.Discard -> {
                    Diag.w("Touch", "$edge UP discarded")
                    listener.debug(edge, point.x, point.y, "DISCARD", "dx=${dx.toInt()}")
                    listener.cancelled(this)
                }
            }
        }
        return true
    }

    fun cancel() {
        val active = stream ?: return
        stream = null
        active.session.cancel()
        Diag.i("Touch", "$edge session cancelled")
        listener.debug(edge, 0f, 0f, "CANCEL", "")
        listener.cancelled(this)
    }

}
