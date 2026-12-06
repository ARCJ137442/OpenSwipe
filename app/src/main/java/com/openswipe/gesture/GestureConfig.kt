package com.openswipe.gesture

import com.openswipe.model.EdgeConfig
import com.openswipe.overlay.Edge
import kotlin.math.roundToInt

data class GestureConfig(
    val ready: Boolean = false,
    val serviceEnabled: Boolean = true,
    val edges: Map<Edge, EdgeConfig> = EdgeConfig.defaults(),
    val configReadError: Boolean = false,
    // Ten-dp strips at rest keep thin rims below the IME key area instead of
    // covering the space bar.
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
    val replayPolicy: ReplayPolicy = ReplayPolicy.recommended,
) {
    /** Keep capturing with saved defaults if storage reports an error: a silent "all dead" state is worse. */
    internal val capturesEdges get() = ready && serviceEnabled

    internal fun triggerThicknessPx(edge: Edge, density: Float): Int {
        val dp = edges[edge]?.triggerThicknessDp
            ?: if (edge == Edge.BOTTOM) bottomTriggerHeightDp else edgeTriggerWidthDp
        return (dp * density).roundToInt().coerceAtLeast(1)
    }
}
