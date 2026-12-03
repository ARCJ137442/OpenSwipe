package com.openswipe.gesture

import com.openswipe.model.EdgeConfig
import com.openswipe.overlay.Edge

data class GestureConfig(
    val ready: Boolean = false,
    val serviceEnabled: Boolean = true,
    val edges: Map<Edge, EdgeConfig> = EdgeConfig.defaults(),
    val configReadError: Boolean = false,
    val edgeTriggerWidthDp: Float = 20f,
    val bottomTriggerHeightDp: Float = 40f,
    val dampingFactor: Float = 2.0f,
    val peakThreshold: Float = 200f,
    val minSwipeThresholdPx: Float = 30f,
    val soundEnabled: Boolean = true,
    val vibrationMs: Int = 30,
    val feedbackEnabled: Boolean = true,
    val navigationHintDismissed: Boolean = false,
)
