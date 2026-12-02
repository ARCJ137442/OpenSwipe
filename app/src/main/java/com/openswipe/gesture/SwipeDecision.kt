package com.openswipe.gesture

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
        val damping = if (dampingFactor.isFinite() && dampingFactor > 0f) dampingFactor else 2f
        return inwardPx / damping
    }

    /** Strictly greater than the threshold, matching the pilot contract. */
    fun passesSwipeThreshold(inwardPx: Float, dampingFactor: Float, thresholdPx: Float): Boolean =
        damped(inwardPx, dampingFactor) > thresholdPx
}
