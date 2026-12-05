package com.openswipe.gesture

import org.junit.Assert.*
import org.junit.Test

class TouchReplayQueueTest {
    private class Harness(private val canYield: Boolean = true) {
        val events = mutableListOf<String>()
        val frames = ArrayDeque<Runnable>()
        val callbacks = ArrayDeque<() -> Unit>()
        val queue = TouchReplayQueue { touchable ->
            events += if (touchable) "restore" else "yield"
            touchable || canYield
        }

        fun submit(accepted: Boolean = true, canPost: Boolean = true): Long {
            return queue.offer(afterLayoutFrame = { task ->
                events += "post frame"
                if (canPost) frames.addLast(task)
                canPost
            }, dispatch = { result ->
                events += "dispatch"
                if (accepted) callbacks.addLast(result)
                accepted
            })
        }
    }

    @Test fun yieldsBeforeFrameAndNeverEnqueuesASecondReplay() {
        val h = Harness()
        h.submit()
        h.submit()
        assertTrue(h.queue.isBusy)
        assertEquals(listOf("yield", "post frame"), h.events)
        h.frames.removeFirst().run()
        h.submit()
        assertEquals(listOf("yield", "post frame", "dispatch"), h.events)
        h.callbacks.removeFirst().invoke()
        assertEquals(listOf("yield", "post frame", "dispatch", "restore"), h.events)
        assertFalse(h.queue.isBusy)
        assertTrue(h.frames.isEmpty())
    }

    @Test fun restoresOnDispatchRejectionOrAFrameThatCannotBePosted() {
        val rejected = Harness()
        rejected.submit(accepted = false)
        rejected.frames.removeFirst().run()
        assertEquals(listOf("yield", "post frame", "dispatch", "restore"), rejected.events)
        assertFalse(rejected.queue.isBusy)
        val detached = Harness()
        detached.submit(canPost = false)
        assertEquals(listOf("yield", "post frame", "restore"), detached.events)
        assertFalse(detached.queue.isBusy)
    }

    @Test fun aPartialYieldFailureRestoresSensorsWithoutPostingOrDispatching() {
        val h = Harness(canYield = false)
        h.submit()
        assertEquals(listOf("yield", "restore"), h.events)
        assertFalse(h.queue.isBusy)
    }

    @Test fun invalidatedFrameCannotDispatchIntoTheNextWindow() {
        val h = Harness()
        h.submit()
        h.queue.cancelPending()
        h.submit()
        h.frames.removeFirst().run()
        assertEquals(listOf("yield", "post frame", "restore", "yield", "post frame"), h.events)
        assertTrue(h.queue.isBusy)
        h.frames.removeFirst().run()
        h.callbacks.removeFirst().invoke()
        assertEquals(listOf("dispatch", "restore"), h.events.takeLast(2))
        assertFalse(h.queue.isBusy)
    }

    @Test fun submittedReplayRemainsExclusiveUntilItsResultAndLateResultCannotRestoreAnotherReplay() {
        val h = Harness()
        h.submit()
        h.frames.removeFirst().run()
        h.queue.cancelPending()
        assertTrue(h.queue.isBusy)
        val result = h.callbacks.removeFirst()
        result()
        h.submit()
        result()
        assertTrue(h.queue.isBusy)
        assertEquals(listOf("yield", "post frame"), h.events.takeLast(2))
    }

    @Test fun stopRestoresOnceAndIgnoresLateResult() {
        val h = Harness()
        h.submit()
        h.frames.removeFirst().run()
        h.queue.stop()
        h.callbacks.removeFirst().invoke()
        h.submit()
        assertEquals(listOf("yield", "post frame", "dispatch", "restore"), h.events)
        assertFalse(h.queue.isBusy)
    }

    @Test fun watchdogReleasesOnlyTheMatchingRequestAndLateFrameCannotDispatch() {
        val h = Harness()
        val id = h.submit()
        assertEquals(listOf("yield", "post frame"), h.events)
        assertEquals(true, h.queue.abortIfCurrent(id))
        assertFalse(h.queue.isBusy)
        assertEquals(listOf("yield", "post frame", "restore"), h.events)
        h.frames.removeFirst().run()
        assertEquals(listOf("yield", "post frame", "restore"), h.events)
        assertFalse(h.queue.abortIfCurrent(id))
        val next = h.submit()
        assertFalse(h.queue.abortIfCurrent(id))
        assertTrue(h.queue.abortIfCurrent(next))
    }
}
