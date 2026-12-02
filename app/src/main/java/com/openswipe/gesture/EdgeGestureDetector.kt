package com.openswipe.gesture

import android.view.MotionEvent
import com.openswipe.model.ActionNode
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge
import com.openswipe.rule.CompiledSection
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/** Callbacks owned by GestureEngine for one bound edge section. */
interface GestureSessionListener {
    fun onSessionStart(token: Long): Boolean
    fun onSessionProgress(token: Long, edge: Edge, rawX: Float, rawY: Float, inwardPx: Float)
    fun onSessionRelease(token: Long)
    fun onSessionCancel(token: Long)
    fun onSessionAction(token: Long, action: ActionNode)
}

/**
 * One detector is bound to one compiled rule section. The rule and trigger
 * mode are frozen at DOWN; no screen-position matching happens at UP.
 *
 * SWIPE mode only dispatches after a genuinely inward pull beyond the
 * configured damped threshold. Taps, short pulls, edge scrolls, multi-touch
 * and cancelled sessions produce zero actions.
 */
class EdgeGestureDetector(
    private val edge: Edge,
    private val section: CompiledSection,
    private val config: GestureConfig,
    private val scaledTouchSlop: Int,
    private val longPressTimeoutMs: Long,
    private val tokenSource: AtomicLong,
    private val listener: GestureSessionListener,
) {
    private var state = GestureState.IDLE
    private var active = false
    private var token = 0L
    private var engineSessionAccepted = false
    private var pointerId = -1
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var actionSubmitted = false

    fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> handleDown(event)
            MotionEvent.ACTION_POINTER_DOWN -> if (active) cancelSession()
            MotionEvent.ACTION_POINTER_UP -> if (active) cancelSession()
            MotionEvent.ACTION_MOVE -> if (active) handleMove(event)
            MotionEvent.ACTION_UP -> if (active) handleUp(event)
            MotionEvent.ACTION_CANCEL -> if (active) cancelSession()
        }
        return true
    }

    /** Called by GestureEngine on foreground/window/lifecycle changes. */
    fun cancel() {
        if (active) cancelSession()
    }

    private fun handleDown(event: MotionEvent) {
        if (active) cancelSession()
        token = tokenSource.incrementAndGet()
        pointerId = event.getPointerId(0)
        downX = event.rawX
        downY = event.rawY
        downTime = event.downTime
        actionSubmitted = false
        state = if (section.triggerMode == TriggerMode.SWIPE) {
            GestureState.AWAITING_DIRECTION
        } else {
            GestureState.TRACKING
        }
        active = true
        engineSessionAccepted = listener.onSessionStart(token)
        if (!engineSessionAccepted) state = GestureState.REJECTED
    }

    private fun handleMove(event: MotionEvent) {
        if (event.pointerCount > 1) {
            cancelSession()
            return
        }
        if (event.findPointerIndex(pointerId) < 0) {
            cancelSession()
            return
        }

        val dx = event.rawX - downX
        val dy = event.rawY - downY
        val distanceSquared = dx * dx + dy * dy
        val slopSquared = scaledTouchSlop.toFloat() * scaledTouchSlop

        when (state) {
            GestureState.AWAITING_DIRECTION -> {
                if (event.eventTime - downTime >= longPressTimeoutMs) {
                    state = GestureState.REJECTED
                    return
                }
                if (distanceSquared > slopSquared) {
                    val inward = SwipeDecision.inward(edge, dx, dy)
                    val tangential = abs(SwipeDecision.tangential(edge, dx, dy))
                    state = if (inward > 0f && inward > tangential) {
                        GestureState.DETECTED
                    } else {
                        GestureState.REJECTED
                    }
                }
            }
            GestureState.TRACKING -> {
                if (event.eventTime - downTime >= longPressTimeoutMs && distanceSquared <= slopSquared) {
                    state = GestureState.REJECTED
                } else if (distanceSquared > slopSquared) {
                    state = GestureState.DETECTED
                }
            }
            else -> Unit
        }

        if (state == GestureState.DETECTED) {
            val inward = SwipeDecision.inward(edge, dx, dy)
            if (engineSessionAccepted) {
                listener.onSessionProgress(token, edge, event.rawX, event.rawY, inward)
            }
        }
    }

    private fun handleUp(event: MotionEvent) {
        if (event.pointerCount > 1) {
            cancelSession()
            return
        }
        if (event.findPointerIndex(pointerId) < 0
            || event.getPointerId(event.actionIndex) != pointerId
        ) {
            cancelSession()
            return
        }

        val dx = event.rawX - downX
        val dy = event.rawY - downY
        val inward = SwipeDecision.inward(edge, dx, dy)

        if (state == GestureState.DETECTED && engineSessionAccepted && !actionSubmitted) {
            val shouldDispatch = when (section.triggerMode) {
                TriggerMode.SWIPE -> SwipeDecision.passesSwipeThreshold(
                    inward,
                    config.dampingFactor,
                    config.minSwipeThresholdPx,
                )
                TriggerMode.TOUCH -> true
            }
            if (shouldDispatch) {
                actionSubmitted = true
                listener.onSessionAction(token, section.action)
            }
        }
        finishSession()
    }

    private fun cancelSession() {
        if (!active) return
        if (engineSessionAccepted) listener.onSessionCancel(token)
        reset()
    }

    private fun finishSession() {
        if (engineSessionAccepted) listener.onSessionRelease(token)
        reset()
    }

    private fun reset() {
        active = false
        engineSessionAccepted = false
        state = GestureState.IDLE
        pointerId = -1
        actionSubmitted = false
    }
}

enum class GestureState {
    IDLE,
    TRACKING,
    DETECTED,
    AWAITING_DIRECTION,
    REJECTED,
}
