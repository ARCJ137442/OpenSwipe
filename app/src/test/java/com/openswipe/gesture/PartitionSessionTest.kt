package com.openswipe.gesture

import com.openswipe.model.*
import com.openswipe.overlay.Edge
import com.openswipe.service.ForegroundWindow
import org.junit.Assert.*
import org.junit.Test

class PartitionSessionTest {
    private val partition = PartitionConfig(primary = ActionNode.Back, secondary = ActionNode.Home)
    private fun session(p: PartitionConfig = partition) = PartitionSession(Edge.LEFT, p, GestureConfig(), 8, 500L)
    private fun inward(p: PartitionConfig = partition) = session(p).apply { assertTrue(move(20f, 0f, 10L)) }

    @Test fun primaryAndSecondaryUseFinalDampedDisplacementAndSettleOnce() {
        for ((dx, expected) in listOf(60f to null, 61f to ActionNode.Back, 239f to ActionNode.Back,
                240f to ActionNode.Home, 440f to ActionNode.Home)) {
            val s = inward()
            s.move(400f, 0f, 20L)
            assertEquals(expected, s.finish(dx, 0f))
            assertNull(s.finish(500f, 0f))
        }
    }

    @Test fun secondaryWithoutAnActionAlwaysFallsBackToPrimary() {
        assertEquals(ActionNode.Back, inward(partition.copy(secondary = ActionNode.NoAction)).finish(600f, 0f))
        assertNull(inward(partition.copy(primary = ActionNode.NoAction)).finish(100f, 0f))
        assertNull(inward(partition.copy(enabled = false)).finish(600f, 0f))
        assertEquals(ActionNode.Back, inward(partition.copy(secondaryDistancePx = 10f)).finish(61f, 0f))
        assertEquals(ActionNode.Home, inward(partition.copy(secondaryDistancePx = 10f)).finish(62f, 0f))
    }

    @Test fun wrongDirectionLocksAndReleaseRechecksCone() {
        for ((x, y) in listOf(-20f to 0f, 20f to 20f, 1f to -40f)) {
            val s = session()
            assertFalse(s.move(x, y, 20L))
            assertFalse(s.move(200f, 0f, 30L))
            assertNull(s.finish(300f, 0f))
            assertNull(inward().finish(x, y))
        }
    }

    @Test fun tapHoldAndTouchNeverRunASecondary() {
        val held = session()
        assertFalse(held.move(0f, 0f, 510))
        assertNull(held.finish(300f, 0f))
        val touch = partition.copy(triggerMode = TriggerMode.TOUCH)
        assertNull(session(touch).finish(0f, 0f))
        assertEquals(ActionNode.Back, inward(touch).finish(600f, 0f))
    }

    @Test fun cancellationPointerChangeAndLateUpLeaveNoAction() {
        val abort = inward()
        abort.cancel()
        assertNull(abort.finish(400f, 0f))
        for ((count, matches, changed) in listOf(Triple(2, true, false), Triple(1, false, false), Triple(1, true, true))) {
            val s = inward()
            assertFalse(s.keepSinglePointer(count, matches, changed))
            assertNull(s.finish(400f, 0f))
        }
    }

    @Test fun sameAppWindowSwitchAndDifferentAppCancel() {
        for ((pkg, id) in listOf("A" to 2, "B" to 1)) {
            val windows = ForegroundWindow()
            windows.observe("A", 1) {}
            val s = inward()
            windows.observe("A", 1) { fail("same window") }
            windows.observe(pkg, id, s::cancel)
            assertNull(s.finish(500f, 0f))
        }
    }
}
