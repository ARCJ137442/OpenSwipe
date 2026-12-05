package com.openswipe.model

import com.openswipe.overlay.Edge
import org.junit.Assert.*
import org.junit.Test

class EdgeConfigTest {
    @Test fun partitionBoundariesMatchSensorPixelsOnEveryEdge() {
        for (edge in Edge.entries) for (n in 1..EdgeConfig.limit(edge)) {
            val group = EdgeConfig.defaults().getValue(edge).resized(n)
            for (i in 0 until n) {
                val boundary = i.toFloat() / n
                assertEquals(i, group.indexAt(boundary))
                if (i > 0) assertEquals(i - 1, group.indexAt(boundary - 0.0001f))
                val start = group.pixelBoundary(i, 101)
                val end = group.pixelBoundary(i + 1, 101)
                for (px in start until end) assertEquals(i, group.indexAt(px / 101f))
            }
            assertEquals(n - 1, group.indexAt(1f))
            assertEquals(0, group.pixelBoundary(0, 101))
            assertEquals(101, group.pixelBoundary(n, 101))
        }
    }

    @Test fun resizeParksAndRestoresTheExactTail() {
        val original = EdgeConfig.defaults().getValue(Edge.LEFT).resized(4)
        assertEquals(listOf(0xCC333333,0xCC2F6FED,0xCC1FA37A,0xCCE08A2E).map { it.toInt() },
            original.partitions.map { it.color })
        val modified = original.updatePartition(2) {
            it.copy(primary = ActionNode.Browser, enabled = false, touchDirectionOverride = TouchDirection.ANY_DIRECTION)
        }
        val shrunk = modified.resized(1)
        assertEquals(modified.partitions.take(1), shrunk.partitions)
        assertEquals(modified.partitions.drop(1), shrunk.parkedPartitions)
        assertEquals(modified, shrunk.resized(3).resized(2).resized(4))
        assertEquals(modified, shrunk.resized(4))
        for (p in original.partitions) {
            assertEquals(0xCC, p.color ushr 24)
            assertEquals(120f, p.secondaryDistancePx, 0f)
            assertEquals(ActionNode.NoAction, p.secondary)
        }
        assertEquals(ActionNode.Home, EdgeConfig.defaults().getValue(Edge.BOTTOM).partitions.single().primary)
    }

    @Test fun compareAndSaveDoesNotOverwriteAnInterveningEdit() {
        val before = EdgeConfig.defaults()
        val left = before.getValue(Edge.LEFT)
        val bottom = before.getValue(Edge.BOTTOM)
        val edited = left.resized(2)
        val unrelated = before + (Edge.BOTTOM to bottom.copy(enabled = false))
        val expected = mapOf(Edge.LEFT to left)
        val draft = mapOf(Edge.LEFT to edited)
        assertEquals(unrelated + draft, mergeEdgeEdits(unrelated, expected, draft))
        assertEquals(unrelated + draft, mergeEdgeEdits(unrelated + draft, expected, draft))
        assertNull(mergeEdgeEdits(before + (Edge.LEFT to left.copy(enabled = false)), expected, draft))
        assertNull(mergeEdgeEdits(unrelated, before, EdgeConfig.defaults()))
    }

    private fun rule(edge: Edge, start: Float, action: ActionNode, enabled: Boolean = true,
                     mode: TriggerMode = TriggerMode.SWIPE) =
        GestureRule(trigger = TriggerNode(edge, SectionRange(start, 1f), GestureType.SWIPE),
            action = action, enabled = enabled, triggerMode = mode)

    @Test fun migrationFiltersCapsSortsAndPreservesMode() {
        val migrated = EdgeConfig.fromRules(listOf(
            rule(Edge.BOTTOM, 0.8f, ActionNode.Home),
            rule(Edge.BOTTOM, 0.1f, ActionNode.Screenshot, false),
            rule(Edge.BOTTOM, 0.2f, ActionNode.Back, mode = TriggerMode.TOUCH),
            rule(Edge.BOTTOM, 0.5f, ActionNode.Recents),
            rule(Edge.BOTTOM, 0.0f, ActionNode.Dialer),
            rule(Edge.RIGHT, 0f, ActionNode.LaunchApp("sample.app", "Sample")),
            rule(Edge.LEFT, 0f, ActionNode.Home, false),
        ))
        val bottom = migrated.getValue(Edge.BOTTOM)
        assertTrue(bottom.enabled)
        assertEquals(listOf(ActionNode.Back, ActionNode.Recents, ActionNode.Home), bottom.partitions.map { it.primary })
        assertEquals(TriggerMode.TOUCH, bottom.partitions.first().triggerMode)
        assertFalse(migrated.getValue(Edge.LEFT).enabled)
        assertEquals(ActionNode.LaunchApp("sample.app", "Sample"), migrated.getValue(Edge.RIGHT).partitions.single().primary)
        assertTrue(EdgeConfig.fromRules(emptyList()).values.none { it.enabled })
    }

    @Test fun initialWriteIsIdempotentAndDamagedV2CannotFallThrough() {
        val first = restoreEdges(null, { EdgeConfig.defaults() }, { throw AssertionError("no saved v2") })
        assertTrue(first.writeV2)
        val second = restoreEdges("saved", { throw AssertionError("must not migrate twice") }, { first.edges })
        assertFalse(second.writeV2)
        assertFalse(second.readError)
        assertEquals(first.edges, second.edges)
        val broken = restoreEdges("damaged", { throw AssertionError("must not read v1") }, { throw IllegalArgumentException() })
        assertFalse(broken.writeV2)
        assertTrue(broken.readError)
        assertEquals(EdgeConfig.defaults(), broken.edges)
    }
}
