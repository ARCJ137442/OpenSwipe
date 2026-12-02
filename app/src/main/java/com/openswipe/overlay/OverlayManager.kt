package com.openswipe.overlay

import android.content.Context
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams

class OverlayManager(
    val context: Context,
    private val windowManager: WindowManager,
) {
    private val windows = mutableMapOf<String, OverlayWindow>()

    /** Attach a window; return true only when it is actually attached. */
    fun addWindow(tag: String, window: OverlayWindow): Boolean {
        if (windows.containsKey(tag)) return true
        return try {
            windowManager.addView(window.view, window.params)
            windows[tag] = window
            true
        } catch (_: Exception) {
            false
        }
    }

    fun removeWindow(tag: String) {
        windows.remove(tag)?.let { window ->
            try {
                if (window.view.windowToken != null) {
                    windowManager.removeView(window.view)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun updateWindow(tag: String) {
        windows[tag]?.let { window ->
            try {
                windowManager.updateViewLayout(window.view, window.params)
            } catch (_: Exception) {
            }
        }
    }

    fun removeAll() {
        windows.keys.toList().forEach { removeWindow(it) }
    }
}

data class OverlayWindow(
    val view: View,
    val params: LayoutParams,
)

enum class Edge { LEFT, RIGHT, BOTTOM }
