package com.openswipe.gesture

import com.openswipe.model.ActionNode
import com.openswipe.model.PartitionConfig
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge

/** One immutable DOWN binding. Only finish() can return an action, and only once. */
internal class PartitionSession(
    private val edge: Edge,
    private val part: PartitionConfig,
    private val config: GestureConfig,
    slop: Int,
    private val holdMs: Long,
) {
    private val slopSquared = slop.toFloat() * slop
    private enum class State { PENDING, DETECTED, CLOSED }
    private var state = State.PENDING

    fun move(dx: Float, dy: Float, elapsed: Long): Boolean {
        if (state == State.PENDING) {
            val moved = dx * dx + dy * dy > slopSquared
            val touch = part.triggerMode == TriggerMode.TOUCH
            state = when {
                elapsed >= holdMs && (!touch || !moved) -> State.CLOSED
                !moved -> State.PENDING
                touch || SwipeDecision.directionAccepted(edge, dx, dy) -> State.DETECTED
                else -> State.CLOSED
            }
        }
        return state == State.DETECTED && SwipeDecision.directionAccepted(edge, dx, dy)
    }

    fun finish(dx: Float, dy: Float): ActionNode? {
        val detected = state == State.DETECTED
        state = State.CLOSED
        if (!detected || !part.enabled) return null
        if (part.triggerMode == TriggerMode.TOUCH) return part.primary.takeUnless { it == ActionNode.NoAction }
        if (!SwipeDecision.directionAccepted(edge, dx, dy)) return null
        val distance = SwipeDecision.damped(SwipeDecision.inward(edge, dx, dy), config.dampingFactor)
        if (distance <= config.minSwipeThresholdPx) return null
        val longDistance = part.secondaryDistancePx.coerceAtLeast(config.minSwipeThresholdPx + 1f)
        return if (distance >= longDistance && part.secondary != ActionNode.NoAction) part.secondary
        else part.primary.takeUnless { it == ActionNode.NoAction }
    }

    fun keepSinglePointer(count: Int, matchesDown: Boolean, pointerChanged: Boolean): Boolean {
        if (count == 1 && matchesDown && !pointerChanged) return true
        cancel()
        return false
    }

    fun cancel() { state = State.CLOSED }
}
