package com.openswipe.model

/**
 * Named defaults for gesture recognition. These are starting points, not
 * limits: users may change every value in this list from the settings screen.
 * Security, protocol and platform bounds live with the feature that owns them.
 */
object GestureDefaults {
    const val TRIGGER_WIDTH_DP = TriggerGeometry.DEFAULT_WIDTH_DP
    const val TRIGGER_HEIGHT_DP = TriggerGeometry.DEFAULT_HEIGHT_DP
    const val DAMPING = 2f
    const val MIN_SWIPE_PX = 30f
    const val PEAK_PX = 200f
    const val SECONDARY_DISTANCE_PX = 120f
    /**
     * Duration of a replayed tap.
     *
     * A [android.accessibilityservice.GestureDescription.StrokeDescription] is a path
     * traversed over time, not a pair of timestamped events. AOSP rejects duration <= 0
     * ("Duration must be positive") and divides by it when sampling, so 0 ms cannot mean
     * "instant tap"; 1 ms is the API floor. The system always samples stroke start and
     * end even when the display refresh interval is longer, so 10 ms still yields DOWN
     * then UP. That is far below the framework's 100 ms tap/scroll decision window and
     * the 500 ms long-press threshold, while keeping the sensor's NOT_TOUCHABLE window
     * and the synthetic gesture's lifetime short enough for the next physical tap not to
     * overlap it.
     *
     * Do not derive this from [android.view.ViewConfiguration.getTapTimeout]: that is a
     * framework decision deadline (and the AOSP tap example uses it as a convenient
     * value), not the contact time a tap requires.
     */
    const val REPLAY_TAP_DURATION_MS = 10L

    val DAMPING_RANGE = 1f..4f
    val MIN_SWIPE_RANGE = 10f..120f
    val PEAK_RANGE = 100f..400f
    val TRIGGER_WIDTH_RANGE = 6f..50f
    val TRIGGER_HEIGHT_RANGE = 6f..80f
}
