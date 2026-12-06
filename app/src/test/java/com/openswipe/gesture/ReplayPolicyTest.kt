package com.openswipe.gesture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayPolicyTest {
    private val tap = TouchReplay.Tap(ScreenPoint(10f, 20f))
    private val trail = TouchReplay.Trail(listOf(ScreenPoint(10f, 20f), ScreenPoint(40f, 20f)), 50L)

    @Test fun alwaysReplaysTapsAndTrails() {
        assertTrue(ReplayPolicy.ALWAYS.allows(tap))
        assertTrue(ReplayPolicy.ALWAYS.allows(trail))
    }

    @Test fun tapsOnlySuppressesFailedSwipes() {
        assertTrue(ReplayPolicy.TAPS_ONLY.allows(tap))
        assertFalse(ReplayPolicy.TAPS_ONLY.allows(trail))
    }

    @Test fun neverSuppressesBoth() {
        assertFalse(ReplayPolicy.NEVER.allows(tap))
        assertFalse(ReplayPolicy.NEVER.allows(trail))
    }

    @Test fun recommendedPolicyIsTapsOnly() {
        assertTrue(ReplayPolicy.recommended == ReplayPolicy.TAPS_ONLY)
    }
}
