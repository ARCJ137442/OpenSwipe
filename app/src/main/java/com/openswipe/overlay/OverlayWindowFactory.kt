package com.openswipe.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager.LayoutParams
import com.openswipe.feedback.FeedbackView

object OverlayWindowFactory {

    private const val BASE_FLAGS =
        LayoutParams.FLAG_NOT_FOCUSABLE or
        LayoutParams.FLAG_LAYOUT_IN_SCREEN

    /**
     * Create an edge touch sensor window. LEFT/RIGHT are physical screen
     * sides, not layout-direction START/END, so RTL does not swap them.
     */
    fun createEdgeSensor(
        context: Context,
        edge: Edge,
        widthPx: Int,
        heightPx: Int,
        offsetPx: Int = 0,
        onTouchListener: EdgeSensorView.OnEdgeTouchListener? = null,
    ): OverlayWindow {
        val params = LayoutParams(
            widthPx, heightPx,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            BASE_FLAGS or
                LayoutParams.FLAG_NOT_TOUCH_MODAL or
                LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            when (edge) {
                Edge.LEFT -> {
                    gravity = Gravity.TOP or Gravity.LEFT
                    x = 0
                    y = offsetPx
                }
                Edge.RIGHT -> {
                    gravity = Gravity.TOP or Gravity.RIGHT
                    x = 0
                    y = offsetPx
                }
                Edge.BOTTOM -> {
                    gravity = Gravity.BOTTOM or Gravity.LEFT
                    x = offsetPx
                    y = 0
                }
            }
        }
        val view = EdgeSensorView(context, edge).apply {
            this.onEdgeTouchListener = onTouchListener
        }
        return OverlayWindow(view, params)
    }

    /**
     * Full-screen, non-touchable, non-focusable feedback surface. The window
     * is created once and its View is shown/hidden; it must never take input
     * from the underlying app or the sensor windows.
     */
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
}
