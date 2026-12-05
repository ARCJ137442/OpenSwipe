package com.openswipe.gesture

import com.openswipe.overlay.Edge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeDecisionTest {

    @Test
    fun inwardDirectionIsPerPhysicalEdge() {
        assertEquals(10f, SwipeDecision.inward(Edge.LEFT, 10f, 0f), 0.001f)
        assertEquals(10f, SwipeDecision.inward(Edge.RIGHT, -10f, 0f), 0.001f)
        assertEquals(10f, SwipeDecision.inward(Edge.BOTTOM, 0f, -10f), 0.001f)
        assertEquals(0f, SwipeDecision.inward(Edge.LEFT, -10f, 0f), 0.001f)
    }

    @Test
    fun diagonalTiesAndEdgeScrollsAreRejected() {
        assertTrue(SwipeDecision.directionAccepted(Edge.LEFT, 10f, 5f))
        assertFalse(SwipeDecision.directionAccepted(Edge.LEFT, 5f, 10f))
        assertFalse(SwipeDecision.directionAccepted(Edge.LEFT, 10f, 10f))
        assertFalse(SwipeDecision.directionAccepted(Edge.LEFT, 10f, -10f))
        assertFalse(SwipeDecision.directionAccepted(Edge.BOTTOM, 10f, 5f))
    }

    @Test
    fun swipeThresholdIsStrictlyGreaterThanThirtyDampedPixels() {
        assertFalse(SwipeDecision.passesSwipeThreshold(59.9f, 2f, 30f))
        assertFalse(SwipeDecision.passesSwipeThreshold(60f, 2f, 30f))
        assertTrue(SwipeDecision.passesSwipeThreshold(60.1f, 2f, 30f))
        assertTrue(SwipeDecision.passesSwipeThreshold(61f, 2f, 30f))
    }

    @Test
    fun invalidDampingFallsBackToFactoryValue() {
        assertEquals(50f, SwipeDecision.damped(100f, 0f), 0.001f)
        assertEquals(50f, SwipeDecision.damped(100f, -1f), 0.001f)
        assertEquals(50f, SwipeDecision.damped(100f, Float.NaN), 0.001f)
    }
}
