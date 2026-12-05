package com.openswipe.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import com.openswipe.feedback.FeedbackView
import com.openswipe.gesture.EdgeGeometry

object OverlayWindowFactory {

    private const val BASE_FLAGS =
        LayoutParams.FLAG_NOT_FOCUSABLE or
        LayoutParams.FLAG_LAYOUT_IN_SCREEN

    internal fun createEdgeSensor(
        context: Context,
        edge: Edge,
        band: EdgeGeometry,
        touchable: Boolean,
        onTouchListener: EdgeSensorView.OnEdgeTouchListener,
        onPlaced: ((EdgeSensorView) -> Unit)? = null,
    ): OverlayWindow {
        val sensorFlags = BASE_FLAGS or LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_LAYOUT_NO_LIMITS
        val params = LayoutParams(
            band.width, band.height,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            if (touchable) sensorFlags else sensorFlags or LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            // These are physical display edges. START/END would swap side sensors in RTL.
            gravity = when (edge) {
                Edge.LEFT -> Gravity.TOP or Gravity.LEFT
                Edge.RIGHT -> Gravity.TOP or Gravity.RIGHT
                Edge.BOTTOM -> Gravity.BOTTOM or Gravity.LEFT
            }
            x = band.x
            y = band.y
            // Do NOT call setFitInsetsTypes(0). The 1.1.0 build (flags=808) and
            // edge-gesture implementation both keep default system-bar insets: the strip sits
            // inside the usable area. Zero insets moved it into the system gesture
            // area, where the OS consumes the touch before the overlay sees it.
        }
        val view = EdgeSensorView(context, edge).apply {
            onEdgeTouchListener = onTouchListener
            this.onPlaced = onPlaced
        }
        return OverlayWindow(view, params)
    }

    /** Full-screen feedback must never take input from the underlying app or sensors. */
    fun createFeedbackWindow(context: Context): OverlayWindow {
        val params = LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.MATCH_PARENT,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            BASE_FLAGS or
                LayoutParams.FLAG_NOT_TOUCHABLE or
                LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = 0
            y = 0
            dimAmount = 0f
        }
        val view = FeedbackView(context).apply {
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        return OverlayWindow(view, params)
    }

    /** Developer visualization: full-screen, never touchable. */
    fun createDebugWindow(context: Context): OverlayWindow {
        // Use the real display bounds. On MIUI the service's DisplayMetrics can be
        // 2320 while the physical display is 2400, which clipped the bottom band.
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val bounds = if (Build.VERSION.SDK_INT >= 30) {
            windowManager.currentWindowMetrics.bounds
        } else {
            val metrics = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            android.graphics.Rect(0, 0, metrics.widthPixels, metrics.heightPixels)
        }
        val params = LayoutParams(
            bounds.width(),
            bounds.height(),
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            BASE_FLAGS or LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = -bounds.left
            y = -bounds.top
            if (Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
        }
        val view = DebugOverlayView(context)
        return OverlayWindow(view, params)
    }
}
