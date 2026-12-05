package com.openswipe.gesture

import com.openswipe.model.ActionNode
import com.openswipe.model.EdgeConfig
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge

internal data class DisplayRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

/** Half-open interval along the whole physical edge. */
internal data class EdgeSpan(val start: Int, val end: Int)

/** Sensor offsets relative to the edge's physical WindowManager gravity. */
internal data class EdgeGeometry(val x: Int, val y: Int, val width: Int, val height: Int) {
    companion object {
        fun band(edge: Edge, alongStart: Int, alongEnd: Int, thicknessPx: Int): EdgeGeometry {
            val length = alongEnd - alongStart
            val thickness = thicknessPx.coerceAtLeast(1)
            // For BOTTOM, Gravity treats y as an inward offset, not an x coordinate.
            return when (edge) {
                Edge.BOTTOM -> EdgeGeometry(x = alongStart, y = 0, width = length, height = thickness)
                Edge.LEFT, Edge.RIGHT -> EdgeGeometry(x = 0, y = alongStart, width = thickness, height = length)
            }
        }

        fun partitionAt(group: EdgeConfig, alongPx: Float, lengthPx: Int): Int {
            // Invert the same integer boundaries as EdgeConfig.pixelBoundary().
            val pixel = alongPx.toInt().coerceIn(0, lengthPx - 1)
            return (pixel.toLong() * group.partitions.size / lengthPx).toInt()
        }

        fun length(edge: Edge, screen: DisplayRect) = if (edge == Edge.BOTTOM) screen.width else screen.height

        /**
         * Spans that can actually settle an action. Disabled or action-less partitions
         * are left to the underlying window instead of being intercepted and replayed.
         */
        fun activeSpans(group: EdgeConfig, screen: DisplayRect, thicknessPx: Int): List<EdgeSpan> {
            if (!group.enabled || screen.width <= 0 || screen.height <= 0) return emptyList()
            val edge = group.edge
            val length = length(edge, screen)
            val spans = mutableListOf<EdgeSpan>()
            for ((index, part) in group.partitions.withIndex()) {
                val hasAction = part.primary != ActionNode.NoAction ||
                    (part.triggerMode == TriggerMode.SWIPE && part.secondary != ActionNode.NoAction)
                if (!part.enabled || !hasAction) continue
                val start = group.pixelBoundary(index, length)
                val end = group.pixelBoundary(index + 1, length)
                if (start == end) continue
                if (spans.lastOrNull()?.end == start) {
                    spans[spans.lastIndex] = spans.last().copy(end = end)
                } else {
                    spans.add(EdgeSpan(start, end))
                }
            }
            return spans
        }
    }
}
