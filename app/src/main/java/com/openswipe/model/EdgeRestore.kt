package com.openswipe.model

import com.openswipe.overlay.Edge

internal data class EdgeRestore(
    val edges: Map<Edge, EdgeConfig>,
    val writeV2: Boolean = false,
    val readError: Boolean = false,
)

/** Prefer v2 even when invalid. A damaged saved configuration stays available for recovery. */
internal fun restoreEdges(
    v2: String?,
    legacy: () -> Map<Edge, EdgeConfig>,
    decode: (String) -> Map<Edge, EdgeConfig> = EdgeConfigJson::decode,
): EdgeRestore = try {
    if (v2 != null) EdgeRestore(decode(v2)) else EdgeRestore(legacy(), writeV2 = true)
} catch (_: Exception) {
    EdgeRestore(EdgeConfig.defaults(), readError = true)
}
