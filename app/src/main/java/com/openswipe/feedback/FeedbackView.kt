package com.openswipe.feedback

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.view.View
import android.view.animation.LinearInterpolator
import com.openswipe.overlay.Edge
import kotlin.math.pow

/**
 * Visual feedback View used inside a full-screen, non-touchable accessibility
 * overlay. It never receives touch and never dispatches an action.
 */
class FeedbackView(context: Context) : View(context) {

    private val renderer = BezierStretchRenderer(resources.displayMetrics.density)
    private var animator: ValueAnimator? = null
    private var animationGeneration = 0
    private var originX = 0f
    private var originY = 0f
    private var animationAlpha = 1f

    var secondaryThreshold: Float = Float.POSITIVE_INFINITY
    var edge: Edge = Edge.LEFT

    var stretchDistance: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    /** Touch position in this View's coordinates (Y for sides, X for bottom). */
    var touchPosition: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    var peakThreshold: Float = 200f
        set(value) {
            field = value.coerceAtLeast(1f)
            invalidate()
        }

    var isActive: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val arrowAlpha: Float
        get() = if (peakThreshold > 0f) {
            (stretchDistance / peakThreshold).coerceIn(0f, 1f) * animationAlpha
        } else {
            0f
        }

    var curveColor: Int
        get() = renderer.curveColor
        set(value) {
            renderer.curveColor = value
        }

    var curveAlpha: Int
        get() = renderer.curveAlpha
        set(value) {
            renderer.curveAlpha = value
        }

    var halfSpan: Float
        get() = renderer.halfSpan
        set(value) {
            renderer.halfSpan = value
        }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateOrigin()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        updateOrigin()
    }

    private fun updateOrigin() {
        val location = IntArray(2)
        getLocationOnScreen(location)
        originX = location[0].toFloat()
        originY = location[1].toFloat()
    }

    /** Called from the engine on the main thread. */
    fun updateGestureState(
        edge: Edge,
        rawX: Float,
        rawY: Float,
        stretch: Float,
        peak: Float,
        active: Boolean,
    ) {
        animator?.cancel()
        animator = null
        animationGeneration += 1
        this.edge = edge
        this.peakThreshold = peak
        this.touchPosition = when (edge) {
            Edge.LEFT, Edge.RIGHT -> rawY - originY
            Edge.BOTTOM -> rawX - originX
        }
        this.animationAlpha = 1f
        this.stretchDistance = stretch
        this.isActive = active
        invalidate()
    }

    /** Animate the current stretch to zero over 160 ms. */
    fun release(onFinished: () -> Unit) {
        animator?.cancel()
        val start = stretchDistance
        if (!isActive || start < 0.5f) {
            hide()
            onFinished()
            return
        }
        val generation = ++animationGeneration
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 160L
            interpolator = LinearInterpolator()
            addUpdateListener { valueAnimator ->
                if (generation != animationGeneration) return@addUpdateListener
                val u = valueAnimator.animatedValue as Float
                stretchDistance = start * (1f - u).pow(3)
                animationAlpha = 1f - u
                isActive = true
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (generation == animationGeneration) {
                        animator = null
                        hide()
                        onFinished()
                    }
                }
            })
            start()
        }
    }

    /** Immediately clear, used for CANCEL and lifecycle invalidation. */
    fun cancel() {
        animationGeneration += 1
        animator?.cancel()
        animator = null
        hide()
    }

    private fun hide() {
        animationAlpha = 1f
        stretchDistance = 0f
        isActive = false
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!isActive || stretchDistance < 0.5f) return
        renderer.draw(
            canvas = canvas,
            edge = edge,
            stretch = stretchDistance,
            touchPosition = touchPosition,
            secondaryThreshold = secondaryThreshold,
            canvasWidth = width.toFloat(),
            canvasHeight = height.toFloat(),
            arrowAlpha = arrowAlpha,
        )
    }
}
