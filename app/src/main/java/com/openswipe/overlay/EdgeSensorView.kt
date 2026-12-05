package com.openswipe.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import com.openswipe.diag.Diag

@SuppressLint("ViewConstructor")
class EdgeSensorView(
    context: Context,
    val edge: Edge,
) : View(context) {

    fun interface OnEdgeTouchListener {
        fun onEdgeTouch(source: EdgeSensorView, event: MotionEvent): Boolean
    }

    var onEdgeTouchListener: OnEdgeTouchListener? = null
    var onPlaced: ((EdgeSensorView) -> Unit)? = null
    private var placementLogged = false

    init {
        // 透明窗口，不绘制任何内容
        setBackgroundColor(0x00000000)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (placementLogged || width <= 0 || height <= 0) return
        placementLogged = true
        val location = IntArray(2)
        getLocationOnScreen(location)
        val bars = if (Build.VERSION.SDK_INT >= 30) {
            rootWindowInsets?.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.systemGestures() or WindowInsets.Type.displayCutout()
            )?.let { "insets=${it.left},${it.top},${it.right},${it.bottom}" } ?: "insets=?"
        } else "insets=legacy"
        Diag.i("SensorView", "$edge placed at ${location[0]},${location[1]} size ${width}x$height $bars")
        onPlaced?.invoke(this)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        return onEdgeTouchListener?.onEdgeTouch(this, event) ?: false
    }
}
