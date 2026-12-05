package com.openswipe.gesture

internal data class ScreenPoint(val x: Float, val y: Float)

internal sealed interface TouchReplay {
    data class Tap(val point: ScreenPoint) : TouchReplay
    data class Trail(val points: List<ScreenPoint>, val durationMs: Long) : TouchReplay
}

/** Retain the track through UP: an inward candidate can still fail to settle as an action. */
internal class TouchTrace(val start: ScreenPoint, private val downTime: Long, private val slop: Int) {
    private val points = mutableListOf(start)
    private var movedPastSlop = false

    fun add(point: ScreenPoint) {
        if (point == points.last()) return
        points.add(point)
        movedPastSlop = movedPastSlop || exceedsSlop(point.x - start.x, point.y - start.y, slop)
    }

    fun replay(upTime: Long): TouchReplay = if (movedPastSlop) {
        TouchReplay.Trail(points.toList(), (upTime - downTime).coerceAtLeast(1L))
    } else {
        TouchReplay.Tap(start)
    }
}
