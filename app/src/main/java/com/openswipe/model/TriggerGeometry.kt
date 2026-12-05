package com.openswipe.model

/**
 * Trigger-band defaults. edge-gesture implementation 2.1/3.2 static analysisd: a 10dp touchable
 * strip at rest. The old OpenSwipe defaults (20dp sides, 40dp bottom) reached
 * into the IME key row; migrate untouched defaults to the thin band once.
 */
internal object TriggerGeometry {
    /** Sides do not overlap the IME key row; the 1.1.0 baseline used a wider side band. */
    const val DEFAULT_WIDTH_DP = 20f
    const val DEFAULT_HEIGHT_DP = 10f
    private const val LEGACY_WIDTH_DP = 20f
    private const val LEGACY_HEIGHT_DP = 40f

    fun migrated(width: Float?, height: Float?): Pair<Float, Float> {
        val w = if (width == null || width == LEGACY_WIDTH_DP) DEFAULT_WIDTH_DP else width
        val h = if (height == null || height == LEGACY_HEIGHT_DP) DEFAULT_HEIGHT_DP else height
        return w to h
    }
}
