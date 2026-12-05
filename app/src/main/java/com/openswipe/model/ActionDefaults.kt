package com.openswipe.model

/**
 * Defaults and hard safety bounds for user-defined actions. Values in
 * [RANGES] are writable by the user; bounds marked hard are enforced because
 * they protect the host (no unbounded requests, no unbounded bodies).
 */
object ActionDefaults {
    const val HTTP_TIMEOUT_MS = 5000
    const val HTTP_TIMEOUT_MIN_MS = 1000
    const val HTTP_TIMEOUT_MAX_MS = 30000
    val HTTP_TIMEOUT_RANGE = HTTP_TIMEOUT_MIN_MS..HTTP_TIMEOUT_MAX_MS

    /** Hard cap: bodies larger than this are rejected, not truncated silently. */
    const val HTTP_BODY_MAX_CHARS = 64 * 1024
    /** Hard cap: response bytes are drained only to free the connection, never stored. */
    const val HTTP_RESPONSE_DRAIN_BYTES = 4096

    const val NOTIFY_TITLE = "OpenSwipe"
    const val NOTIFY_TEXT = "手势已触发"
    const val NOTIFY_TITLE_MAX = 80
    const val NOTIFY_TEXT_MAX = 1000
    const val NOTIFY_CHANNEL_PREFIX = "openswipe_action_"
    const val NOTIFY_REQUEST_CODE = 4401
}
