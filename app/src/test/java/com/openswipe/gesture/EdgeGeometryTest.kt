package com.openswipe.gesture

import com.openswipe.model.ActionNode
import com.openswipe.model.EdgeConfig
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge
import org.junit.Assert.assertEquals
import org.junit.Test

class EdgeGeometryTest {
    private val screen = DisplayRect(0, 0, 1080, 2400)

    @Test
    fun bottomUsesHorizontalOffsetsAndPartitionsCoverEveryPixelExactlyOnce() {
        val width = 2032
        val group = EdgeConfig.defaults().getValue(Edge.BOTTOM).resized(3)
        val whole = EdgeGeometry.band(Edge.BOTTOM, alongStart = 0, alongEnd = width, thicknessPx = 100)
        assertEquals(EdgeGeometry(x = 0, y = 0, width = width, height = 100), whole)
        var expectedStart = 0
        for (index in group.partitions.indices) {
            val start = group.pixelBoundary(index, width)
            val end = group.pixelBoundary(index + 1, width)
            val band = EdgeGeometry.band(Edge.BOTTOM, alongStart = start, alongEnd = end, thicknessPx = 100)
            assertEquals(expectedStart, start)
            assertEquals(EdgeGeometry(x = start, y = 0, width = end - start, height = 100), band)
            for (x in start until end) {
                assertEquals(index, EdgeGeometry.partitionAt(group, alongPx = x + 0.75f, lengthPx = width))
            }
            expectedStart = band.x + band.width
        }
        assertEquals(width, expectedStart)
    }

    @Test
    fun sideBandsUseVerticalOffsetsWithThicknessAsWidth() {
        for (edge in listOf(Edge.LEFT, Edge.RIGHT)) {
            assertEquals(
                EdgeGeometry(x = 0, y = 700, width = 50, height = 1500),
                EdgeGeometry.band(edge, alongStart = 700, alongEnd = 2200, thicknessPx = 50),
            )
        }
    }

    @Test
    fun activeSpansMergeAdjacentEnabledPartitionsAndYieldDisabledOnes() {
        val bottom = EdgeConfig.defaults().getValue(Edge.BOTTOM).resized(3)
        assertEquals(listOf(EdgeSpan(0, 1080)), EdgeGeometry.activeSpans(bottom, screen, 100))
        val middleOff = bottom.updatePartition(1) { it.copy(enabled = false) }
        assertEquals(listOf(EdgeSpan(0, 360), EdgeSpan(720, 1080)), EdgeGeometry.activeSpans(middleOff, screen, 100))
        assertEquals(emptyList<EdgeSpan>(), EdgeGeometry.activeSpans(bottom.copy(enabled = false), screen, 100))
        val side = EdgeConfig.defaults().getValue(Edge.LEFT).resized(4)
            .updatePartition(1) { it.copy(enabled = false) }
        assertEquals(listOf(EdgeSpan(0, 600), EdgeSpan(1200, 2400)), EdgeGeometry.activeSpans(side, screen, 50))
    }

    @Test
    fun actionlessPartitionsAreNotCaptured() {
        val bottom = EdgeConfig.defaults().getValue(Edge.BOTTOM).resized(3)
            .updatePartition(0) {
                it.copy(primary = ActionNode.NoAction, secondary = ActionNode.Recents, triggerMode = TriggerMode.TOUCH)
            }
        assertEquals(listOf(EdgeSpan(360, 1080)), EdgeGeometry.activeSpans(bottom, screen, 100))
        val swipe = bottom.updatePartition(0) { it.copy(triggerMode = TriggerMode.SWIPE) }
        assertEquals(listOf(EdgeSpan(0, 1080)), EdgeGeometry.activeSpans(swipe, screen, 100))
    }

    @Test
    fun sideSpansFollowTheReportedScreenHeightEvenWithNonZeroOrigin() {
        val bounds = DisplayRect(100, 150, 1101, 750)
        val left = EdgeConfig.defaults().getValue(Edge.LEFT)
        assertEquals(600, EdgeGeometry.length(Edge.LEFT, bounds))
        assertEquals(listOf(EdgeSpan(0, 600)), EdgeGeometry.activeSpans(left, bounds, 60))
    }
}
