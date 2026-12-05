package com.openswipe.gesture

import com.openswipe.model.EdgeConfig
import com.openswipe.overlay.Edge
import kotlin.math.roundToInt

data class GestureConfig(
    val ready: Boolean = false,
    val serviceEnabled: Boolean = true,
    val edges: Map<Edge, EdgeConfig> = EdgeConfig.defaults(),
    val configReadError: Boolean = false,
    // edge-gesture implementation 2.1/3.2 static analysisd: 10dp strip + user offset. Thin rims stay
    // below the IME key area instead of covering the space bar.
    val edgeTriggerWidthDp: Float = com.openswipe.model.GestureDefaults.TRIGGER_WIDTH_DP,
    val bottomTriggerHeightDp: Float = com.openswipe.model.GestureDefaults.TRIGGER_HEIGHT_DP,
    val dampingFactor: Float = com.openswipe.model.GestureDefaults.DAMPING,
    val peakThreshold: Float = com.openswipe.model.GestureDefaults.PEAK_PX,
    val minSwipeThresholdPx: Float = com.openswipe.model.GestureDefaults.MIN_SWIPE_PX,
    val soundEnabled: Boolean = true,
    val vibrationMs: Int = 30,
    val feedbackEnabled: Boolean = true,
    val navigationHintDismissed: Boolean = false,
    val developerOverlay: Boolean = false,
) {
    /** Keep capturing with saved defaults if storage reports an error: a silent "all dead" state is worse. */
    internal val capturesEdges get() = ready && serviceEnabled

    internal fun triggerThicknessPx(edge: Edge, density: Float): Int {
        val dp = edges[edge]?.triggerThicknessDp
            ?: if (edge == Edge.BOTTOM) bottomTriggerHeightDp else edgeTriggerWidthDp
        return (dp * density).roundToInt().coerceAtLeast(1)
    }
}
