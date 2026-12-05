package com.openswipe.gesture

import com.openswipe.model.ActionNode
import com.openswipe.model.PartitionConfig
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge
import kotlin.math.abs

/** Pure threshold math, kept outside MotionEvent for JVM tests. */
object SwipeDecision {
    fun inward(edge: Edge, dx: Float, dy: Float): Float = when (edge) {
        Edge.LEFT -> dx
        Edge.RIGHT -> -dx
        Edge.BOTTOM -> -dy
    }.coerceAtLeast(0f)

    fun tangential(edge: Edge, dx: Float, dy: Float): Float = when (edge) {
        Edge.LEFT, Edge.RIGHT -> dy
        Edge.BOTTOM -> dx
    }

    fun directionAccepted(edge: Edge, dx: Float, dy: Float): Boolean {
        val inward = inward(edge, dx, dy)
        return inward > 0f && inward > abs(tangential(edge, dx, dy))
    }

    fun damped(inwardPx: Float, dampingFactor: Float): Float {
        return inwardPx / effectiveDamping(dampingFactor)
    }

    internal fun effectiveDamping(factor: Float): Float = if (factor.isFinite() && factor > 0f) factor else 2f

    internal fun secondaryThreshold(part: PartitionConfig, primaryThreshold: Float): Float? =
        if (part.triggerMode == TriggerMode.SWIPE && part.secondary != ActionNode.NoAction) {
            part.secondaryDistancePx.coerceAtLeast(primaryThreshold + 1f)
        } else {
            null
        }

    /** Strictly greater than the threshold, matching the pilot contract. */
    fun passesSwipeThreshold(inwardPx: Float, dampingFactor: Float, thresholdPx: Float): Boolean =
        damped(inwardPx, dampingFactor) > thresholdPx
}
