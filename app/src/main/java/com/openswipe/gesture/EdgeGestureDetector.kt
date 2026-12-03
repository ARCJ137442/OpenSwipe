package com.openswipe.gesture

import android.view.MotionEvent
import com.openswipe.model.ActionNode
import com.openswipe.model.PartitionConfig
import com.openswipe.overlay.Edge

internal interface GestureSessionListener {
    fun claim(owner: EdgeGestureDetector): Boolean
    fun progress(edge: Edge, x: Float, y: Float, stretch: Float, part: PartitionConfig)
    fun release(owner: EdgeGestureDetector, action: ActionNode?)
    fun cancelled(owner: EdgeGestureDetector)
}

internal class EdgeGestureDetector(
    private val edge: Edge,
    private val part: PartitionConfig,
    private val config: GestureConfig,
    private val slop: Int,
    private val holdMs: Long,
    private val listener: GestureSessionListener,
) {
    private var session: PartitionSession? = null
    private var pointer = -1
    private var downTime = 0L
    private var x = 0f
    private var y = 0f

    fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            if (session != null) { cancel(); return true }
            if (event.pointerCount != 1 || !listener.claim(this)) return true
            pointer = event.getPointerId(0)
            downTime = event.downTime
            x = event.rawX
            y = event.rawY
            session = PartitionSession(edge, part, config, slop, holdMs)
            return true
        }
        val active = session ?: return true
        if (event.downTime != downTime) return true
        val pointerChanged = event.actionMasked == MotionEvent.ACTION_POINTER_UP || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN
        if (event.actionMasked == MotionEvent.ACTION_CANCEL ||
            !active.keepSinglePointer(event.pointerCount, event.pointerCount == 1 && event.getPointerId(0) == pointer, pointerChanged)) {
            cancel()
            return true
        }
        val dx = event.rawX - x
        val dy = event.rawY - y
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                // A batched MOVE can contain the first sample beyond slop.
                for (i in 0 until event.historySize) {
                    active.move(dx + event.getHistoricalX(i) - event.x, dy + event.getHistoricalY(i) - event.y,
                        event.getHistoricalEventTime(i) - downTime)
                }
                val show = active.move(dx, dy, event.eventTime - downTime)
                val stretch = if (show) SwipeDecision.damped(SwipeDecision.inward(edge, dx, dy), config.dampingFactor) else 0f
                listener.progress(edge, event.rawX, event.rawY, stretch, part)
            }
            MotionEvent.ACTION_UP -> {
                session = null
                val action = active.finish(dx, dy)
                listener.release(this, action)
            }
        }
        return true
    }

    fun cancel() {
        session?.cancel()
        session = null
        listener.cancelled(this)
    }
}
