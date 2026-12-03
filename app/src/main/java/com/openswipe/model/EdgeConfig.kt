package com.openswipe.model

import com.openswipe.overlay.Edge

data class PartitionConfig(
    val primary: ActionNode,
    val secondary: ActionNode = ActionNode.NoAction,
    val color: Int = 0xCC333333.toInt(),
    val secondaryDistancePx: Float = 120f,
    val triggerMode: TriggerMode = TriggerMode.SWIPE,
    val enabled: Boolean = true,
)

data class EdgeConfig(val edge: Edge, val enabled: Boolean, val partitions: List<PartitionConfig>) {
    fun resized(count: Int): EdgeConfig = copy(partitions = List(count.coerceIn(1, limit(edge))) { index ->
        partitions.getOrNull(index) ?: defaultPartition(edge, index)
    })

    /** First integer coordinate at or beyond a normalized partition boundary. */
    fun pixelBoundary(index: Int, length: Int): Int {
        require(index in 0..partitions.size && length >= 0)
        return ((index.toLong() * length + partitions.size - 1) / partitions.size).toInt()
    }

    fun indexAt(fraction: Float): Int {
        require(fraction in 0f..1f)
        return (fraction * partitions.size).toInt().coerceAtMost(partitions.lastIndex)
    }

    companion object {
        private val palette = intArrayOf(0xCC333333.toInt(), 0xCC2F6FED.toInt(), 0xCC1FA37A.toInt(), 0xCCE08A2E.toInt())
        fun limit(edge: Edge) = if (edge == Edge.BOTTOM) 3 else 4
        fun defaultPartition(edge: Edge, index: Int) = PartitionConfig(
            primary = if (edge == Edge.BOTTOM) ActionNode.Home else ActionNode.Back,
            color = palette[index],
        )
        fun defaults() = Edge.entries.associateWith { EdgeConfig(it, true, listOf(defaultPartition(it, 0))) }
        fun fromRules(rules: List<GestureRule>) = Edge.entries.associateWith { edge ->
            val selected = rules.filter { it.enabled && it.trigger.edge == edge }.take(limit(edge))
                .sortedBy { it.trigger.section.start }
            val parts = selected.mapIndexed { index, rule ->
                defaultPartition(edge, index).copy(primary = rule.action, triggerMode = rule.triggerMode)
            }
            EdgeConfig(edge, selected.isNotEmpty(), parts.ifEmpty { listOf(defaultPartition(edge, 0)) })
        }
    }
}
