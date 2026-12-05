package com.openswipe.overlay

import android.content.Context
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import com.openswipe.diag.Diag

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
        } catch (error: RuntimeException) {
            Diag.e("Overlay", "attach failed: $tag", error)
            false
        }
    }

    fun removeWindow(tag: String) {
        windows.remove(tag)?.let { window ->
            try {
                windowManager.removeViewImmediate(window.view)
            } catch (error: RuntimeException) {
                Diag.e("Overlay", "remove failed: $tag", error)
            }
        }
    }

    fun setTouchable(tag: String, touchable: Boolean): Boolean {
        val window = windows[tag] ?: return false
        val flag = LayoutParams.FLAG_NOT_TOUCHABLE
        val previous = window.params.flags
        window.params.flags = if (touchable) previous and flag.inv() else previous or flag
        return try {
            windowManager.updateViewLayout(window.view, window.params)
            true
        } catch (e: RuntimeException) {
            window.params.flags = previous
            Diag.e("Overlay", "setTouchable($tag, $touchable) failed", e)
            false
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
