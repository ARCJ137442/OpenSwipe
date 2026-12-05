package com.openswipe.gesture

import org.junit.Assert.assertEquals
import org.junit.Test

class TouchReplayTest {
    @Test fun subSlopJitterAndStationaryLongPressReplayAtDownAsTaps() {
        val down = ScreenPoint(240f, 3000f)
        val trace = TouchTrace(down, downTime = 1000L, slop = 8)
        trace.add(ScreenPoint(244f, 2997f))
        assertEquals(TouchReplay.Tap(down), trace.replay(upTime = 1040L))
        assertEquals(TouchReplay.Tap(down), trace.replay(upTime = 1800L))
    }

    @Test fun dragThatReturnsToStartKeepsItsRawSamplesAndDuration() {
        val down = ScreenPoint(240f, 3000f)
        val middle = ScreenPoint(270f, 3000f)
        val trace = TouchTrace(down, downTime = 1000L, slop = 8)
        trace.add(middle)
        trace.add(down)
        assertEquals(TouchReplay.Trail(listOf(down, middle, down), durationMs = 75L), trace.replay(upTime = 1075L))
        assertEquals(TouchReplay.Trail(listOf(down, middle, down), durationMs = 1L), trace.replay(upTime = 1000L))
    }
}
