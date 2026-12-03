package com.openswipe.service

internal class ForegroundWindow {
    private var previous: Pair<String?, Int>? = null
    fun observeActiveId(windowId: Int, onChange: () -> Unit) {
        observe(previous?.first, windowId, onChange)
    }

    fun observe(packageName: String?, windowId: Int, onChange: () -> Unit) {
        val identity = packageName to windowId
        if (identity == previous) return
        previous = identity
        onChange()
    }
}
