package com.openswipe.service

internal class ForegroundWindow {
    private var previous: Pair<String?, Int>? = null
    fun observeActiveId(windowId: Int, onChange: () -> Unit): Boolean {
        return observe(previous?.first, windowId, onChange)
    }

    fun observe(packageName: String?, windowId: Int, onChange: () -> Unit): Boolean {
        val identity = packageName to windowId
        if (identity == previous) return false
        previous = identity
        onChange()
        return true
    }
}
