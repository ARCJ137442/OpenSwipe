package com.openswipe.model

import com.openswipe.overlay.Edge

internal enum class EdgeSaveResult { SAVED, CONFLICT, UNREADABLE, WRITE_FAILED }

/** Compare only the edges the editor owns, inside the same transaction that writes them. */
internal fun mergeEdgeEdits(
    current: Map<Edge, EdgeConfig>,
    base: Map<Edge, EdgeConfig>,
    draft: Map<Edge, EdgeConfig>,
): Map<Edge, EdgeConfig>? {
    require(base.keys == draft.keys)
    require(draft.all { (edge, value) -> value.edge == edge })
    if (draft.all { (edge, value) -> current[edge] == value }) return current
    if (base.any { (edge, value) -> current[edge] != value }) return null
    return current + draft
}
