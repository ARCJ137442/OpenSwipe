package com.openswipe.gesture

import com.openswipe.model.ActionNode
import com.openswipe.model.PartitionConfig
import com.openswipe.model.TouchDirection
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge

/** One immutable DOWN binding. Only finish() can emit a replay or action, and only once. */
internal class PartitionSession(
    private val edge: Edge,
    private val part: PartitionConfig,
    private val config: GestureConfig,
    private val slop: Int,
    private val holdMs: Long,
) {
    sealed interface Outcome {
        data class Perform(val action: ActionNode) : Outcome
        data object Replay : Outcome
        data object Discard : Outcome
    }

    private enum class State { PENDING, DETECTED, NON_GESTURE, FINISHED }
    private var state = State.PENDING
    private val anyDirection = part.triggerMode == TriggerMode.TOUCH && part.touchDirection == TouchDirection.ANY_DIRECTION

    fun move(dx: Float, dy: Float, elapsed: Long): Boolean {
        if (state == State.PENDING) {
            val moved = exceedsSlop(dx, dy, slop)
            state = when {
                !part.enabled || elapsed >= holdMs && (part.triggerMode == TriggerMode.SWIPE || !moved) ->
                    State.NON_GESTURE
                !moved -> State.PENDING
                directionMatches(dx, dy) -> State.DETECTED
                else -> State.NON_GESTURE
            }
        }
        return state == State.DETECTED && SwipeDecision.directionAccepted(edge, dx, dy)
    }

    fun stretchAt(dx: Float, dy: Float): Float =
        if (state == State.DETECTED && SwipeDecision.directionAccepted(edge, dx, dy)) {
            SwipeDecision.damped(SwipeDecision.inward(edge, dx, dy), config.dampingFactor)
                .coerceAtMost(config.peakThreshold)
        } else 0f

    fun finish(dx: Float, dy: Float): Outcome {
        if (state == State.FINISHED) return Outcome.Discard
        val action = actionOnRelease(dx, dy)
        state = State.FINISHED
        return if (action == null) Outcome.Replay else Outcome.Perform(action)
    }

    /** Read-only prediction at the current point; only finish settles the stream. */
    fun actionOnRelease(dx: Float, dy: Float): ActionNode? {
        if (state != State.DETECTED || !directionMatches(dx, dy)) return null
        val action = if (part.triggerMode == TriggerMode.TOUCH) part.primary else swipeAction(dx, dy)
        return action.takeUnless { it == ActionNode.NoAction }
    }

    private fun directionMatches(dx: Float, dy: Float) = anyDirection || SwipeDecision.directionAccepted(edge, dx, dy)

    private fun swipeAction(dx: Float, dy: Float): ActionNode {
        val distance = SwipeDecision.damped(SwipeDecision.inward(edge, dx, dy), config.dampingFactor)
        if (distance <= config.minSwipeThresholdPx) return ActionNode.NoAction
        val longDistance = SwipeDecision.secondaryThreshold(part, config.minSwipeThresholdPx)
        return if (longDistance != null && distance >= longDistance) part.secondary else part.primary
    }

    fun keepSinglePointer(count: Int, matchesDown: Boolean, pointerChanged: Boolean): Boolean {
        if (count == 1 && matchesDown && !pointerChanged) return true
        cancel()
        return false
    }

    fun cancel() { state = State.FINISHED }
}

internal fun exceedsSlop(dx: Float, dy: Float, slop: Int): Boolean = dx * dx + dy * dy > slop.toFloat() * slop
