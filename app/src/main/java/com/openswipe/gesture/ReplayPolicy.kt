package com.openswipe.gesture

/**
 * What to do with a touch that did not settle an action.
 *
 * A tap is a touch that never moved past the system touch slop; it is what an
 * edge keyboard key or a button tap looks like. A trail is a move that went
 * past slop but failed to match a route (too short, wrong direction, retracted,
 * and so on).
 */
enum class ReplayPolicy {
    /** Replay both taps and failed trails to the app below. */
    ALWAYS,

    /** Replay taps only; a failed swipe is swallowed instead of being replayed. */
    TAPS_ONLY,

    /** Swallow every non-action touch; this can make edge keys unreachable. */
    NEVER;

    internal fun allows(touch: TouchReplay): Boolean = when (this) {
        ALWAYS -> true
        TAPS_ONLY -> touch is TouchReplay.Tap
        NEVER -> false
    }

    companion object {
        val recommended = TAPS_ONLY
    }
}
