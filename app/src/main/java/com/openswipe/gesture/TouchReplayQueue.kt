package com.openswipe.gesture

/** Main-thread replay queue with one slot. New physical touches should bypass the sensors while occupied. */
internal class TouchReplayQueue(private val setSensorsTouchable: (Boolean) -> Boolean) {
    private class Request(val id: Long, var submitted: Boolean = false)
    private var active: Request? = null
    private var stopped = false
    private var nextId = 0L

    val isBusy: Boolean get() = active != null

    /** Returns the request id, or 0 when the offer was refused. */
    fun offer(afterLayoutFrame: (Runnable) -> Boolean, dispatch: (onResult: () -> Unit) -> Boolean): Long {
        if (stopped || isBusy) return 0L
        val request = Request(++nextId)
        active = request
        if (!setSensorsTouchable(false) || !afterLayoutFrame(Runnable {
                if (active !== request) return@Runnable
                request.submitted = true
                if (!dispatch { finish(request) }) finish(request)
            })) {
            finish(request)
        }
        return request.id
    }

    /** Watchdog for a dispatch whose result never arrives. Only the matching request is released. */
    fun abortIfCurrent(id: Long): Boolean {
        val request = active?.takeIf { it.id == id } ?: return false
        finish(request)
        return true
    }

    fun cancelPending() {
        // Android has no public way to revoke an accepted injection. Keep the sensors
        // untouchable until the result so that the tail cannot hit a replacement sensor.
        active?.takeUnless { it.submitted }?.let(::finish)
    }

    fun stop() {
        stopped = true
        active?.let(::finish)
    }

    /** Force-release the active request, even if its callback never arrives. */
    fun forceFinishActive(): Boolean {
        val request = active ?: return false
        finish(request)
        return true
    }

    private fun finish(request: Request) {
        if (active !== request) return
        active = null
        setSensorsTouchable(true)
    }
}
