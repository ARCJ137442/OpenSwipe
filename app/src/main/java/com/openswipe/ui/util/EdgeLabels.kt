package com.openswipe.ui.util

import com.openswipe.model.ActionNode
import com.openswipe.model.PartitionConfig
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge

internal fun edgeLabel(edge: Edge): String = when (edge) {
    Edge.LEFT -> "左侧"
    Edge.RIGHT -> "右侧"
    Edge.BOTTOM -> "底部"
}

internal fun inwardLabel(edge: Edge): String = when (edge) {
    Edge.LEFT -> "向右"
    Edge.RIGHT -> "向左"
    Edge.BOTTOM -> "向上"
}

internal fun partitionNumber(index: Int) = (index + 1).toString().padStart(2, '0')

internal fun partitionActions(part: PartitionConfig): String = when {
    part.triggerMode == TriggerMode.SWIPE && part.secondary != ActionNode.NoAction ->
        "主：${part.primary.label} / 次：${part.secondary.label}"
    else -> part.primary.label
}
