package com.openswipe.gesture

import com.openswipe.gesture.PartitionSession.Outcome
import com.openswipe.model.*
import com.openswipe.overlay.Edge
import com.openswipe.service.ForegroundWindow
import org.junit.Assert.*
import org.junit.Test

class PartitionSessionTest {
    private val partition = PartitionConfig(primary = ActionNode.Back, secondary = ActionNode.Home)
    private fun session(p: PartitionConfig = partition, edge: Edge = Edge.LEFT) =
        PartitionSession(edge, p, GestureConfig(), slop = 8, holdMs = 500L)
    private fun inward(p: PartitionConfig = partition) = session(p).apply { assertTrue(move(20f, 0f, 10L)) }

    @Test fun primaryAndSecondaryUseFinalDampedDisplacementAndSettleOnce() {
        for ((dx, expected) in listOf(60f to Outcome.Replay, 61f to Outcome.Perform(ActionNode.Back),
                239f to Outcome.Perform(ActionNode.Back), 240f to Outcome.Perform(ActionNode.Home),
                440f to Outcome.Perform(ActionNode.Home))) {
            val s = inward()
            s.move(400f, 0f, 20L)
            assertEquals(expected, s.finish(dx, 0f))
            assertEquals(Outcome.Discard, s.finish(500f, 0f))
        }
    }

    @Test fun noExecutableActionReplaysIncludingDisabledPartitions() {
        assertEquals(Outcome.Perform(ActionNode.Back),
            inward(partition.copy(secondary = ActionNode.NoAction)).finish(600f, 0f))
        assertEquals(Outcome.Replay, inward(partition.copy(primary = ActionNode.NoAction)).finish(100f, 0f))
        val disabled = session(partition.copy(enabled = false))
        assertFalse(disabled.move(40f, 0f, 20L))
        assertEquals(Outcome.Replay, disabled.finish(600f, 0f))
        assertEquals(Outcome.Perform(ActionNode.Back), inward(partition.copy(secondaryDistancePx = 10f)).finish(61f, 0f))
        assertEquals(Outcome.Perform(ActionNode.Home), inward(partition.copy(secondaryDistancePx = 10f)).finish(62f, 0f))
    }

    @Test fun diagonalAlongEdgeOrOutwardDragReplaysEvenIfLaterInward() {
        for (mode in TriggerMode.entries) {
            for ((x, y) in listOf(-20f to 0f, 20f to 20f, 1f to -40f)) {
                val s = session(partition.copy(triggerMode = mode))
                assertFalse(s.move(x, y, 20L))
                assertFalse(s.move(200f, 0f, 30L))
                assertEquals(Outcome.Replay, s.finish(300f, 0f))
                assertEquals(Outcome.Replay, inward(partition.copy(triggerMode = mode)).finish(x, y))
            }
        }
    }

    @Test fun clickAndHoldReplayInBothModes() {
        for (mode in TriggerMode.entries) {
            val tap = session(partition.copy(triggerMode = mode))
            assertFalse(tap.move(8f, 0f, 30L))
            assertEquals(Outcome.Replay, tap.finish(8f, 0f))
            val held = session(partition.copy(triggerMode = mode))
            assertFalse(held.move(0f, 0f, 510))
            assertEquals(Outcome.Replay, held.finish(0f, 0f))
        }
    }

    @Test fun bottomTouchRequiresInwardMotionPastSlopAndUsesOnlyPrimary() {
        val touch = partition.copy(triggerMode = TriggerMode.TOUCH)
        val short = session(touch, edge = Edge.BOTTOM)
        assertTrue(short.move(0f, -9f, 30L))
        assertEquals(Outcome.Perform(ActionNode.Back), short.finish(0f, -9f))
        val long = session(touch, edge = Edge.BOTTOM)
        assertTrue(long.move(0f, -400f, 40L))
        assertEquals(Outcome.Perform(ActionNode.Back), long.finish(0f, -400f))
        for ((dx, dy) in listOf(10f to -10f, 40f to 0f, 0f to 40f)) {
            val wrong = session(touch, edge = Edge.BOTTOM)
            assertFalse(wrong.move(dx, dy, 40L))
            assertEquals(Outcome.Replay, wrong.finish(dx, dy))
        }
    }

    @Test fun legacyTouchAcceptsMotionInAnyDirectionButNotTapsOrCancelledTouches() {
        val legacy = partition.copy(triggerMode = TriggerMode.TOUCH, touchDirectionOverride = TouchDirection.ANY_DIRECTION)
        for ((dx, dy) in listOf(0f to 9f, 200f to 0f, 9f to -9f)) {
            val s = session(legacy, edge = Edge.BOTTOM)
            s.move(dx, dy, 20L)
            assertEquals(ActionNode.Back, s.actionOnRelease(dx, dy))
            assertEquals(Outcome.Perform(ActionNode.Back), s.finish(dx, dy))
            assertEquals(Outcome.Discard, s.finish(dx, dy))
        }
        val touch = session(legacy)
        touch.move(8f, 0f, 20L)
        assertEquals(Outcome.Replay, touch.finish(8f, 0f))
        val held = session(legacy)
        held.move(0f, 0f, 510L)
        held.move(0f, 40f, 530L)
        assertEquals(Outcome.Replay, held.finish(0f, 40f))
        val cancelled = session(legacy)
        cancelled.move(0f, 60f, 20L)
        cancelled.cancel()
        assertEquals(Outcome.Discard, cancelled.finish(0f, 60f))
        val normal = session(legacy.copy(triggerMode = TriggerMode.SWIPE))
        normal.move(0f, 80f, 20L)
        assertEquals(Outcome.Replay, normal.finish(0f, 80f))
    }

    @Test fun previewPredictionAndStretchFollowCurrentDisplacementWithoutSettling() {
        val s = inward()
        s.move(240f, 0f, 20L)
        assertEquals(120f, s.stretchAt(240f, 0f), 0f)
        assertEquals(ActionNode.Home, s.actionOnRelease(240f, 0f))
        assertNull(s.actionOnRelease(60f, 0f))
        assertEquals(0f, s.stretchAt(30f, 40f), 0f)
        assertEquals(200f, s.stretchAt(500f, 0f), 0f)
        assertEquals(Outcome.Perform(ActionNode.Back), s.finish(80f, 0f))
        assertNull(s.actionOnRelease(240f, 0f))
    }

    @Test fun cancellationPointerChangeAndLateUpDiscardWithoutReplayOrAction() {
        val abort = inward()
        abort.cancel()
        assertEquals(Outcome.Discard, abort.finish(400f, 0f))
        for ((count, matches, changed) in listOf(Triple(2, true, false), Triple(1, false, false), Triple(1, true, true))) {
            val s = inward()
            assertFalse(s.keepSinglePointer(count, matches, changed))
            assertEquals(Outcome.Discard, s.finish(400f, 0f))
        }
    }

    @Test fun sameAppWindowSwitchAndDifferentAppCancel() {
        for ((pkg, id) in listOf("A" to 2, "B" to 1)) {
            val windows = ForegroundWindow()
            windows.observe("A", 1) {}
            val s = inward()
            windows.observe("A", 1) { fail("same window") }
            windows.observe(pkg, id, s::cancel)
            assertEquals(Outcome.Discard, s.finish(500f, 0f))
        }
    }
}
