package com.openswipe.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import com.openswipe.diag.Diag

/**
 * Developer-only visualization. The window is never touchable: it must not
 * change the input path it is trying to explain.
 */
class DebugOverlayView(context: Context) : View(context) {
    data class Band(val label: String, val rect: Rect, val color: Int)

    private val density = resources.displayMetrics.density
    private val bands = mutableListOf<Band>()
    private val lines = mutableListOf<String>()
    private val trail = ArrayDeque<PointF>()
    private var point: PointF? = null
    private var markerColor = Color.WHITE
    private var surfaceLogged = false

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    private val marker = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f * density }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 10f * density
        typeface = Typeface.MONOSPACE
    }
    private val hud = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 0, 0, 0) }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (surfaceLogged) return
        surfaceLogged = true
        Diag.i("DebugOverlay", "drawing surface ${width}x$height")
    }

    fun setBands(next: List<Band>) {
        bands.clear()
        bands.addAll(next)
        invalidate()
    }

    fun setStatus(next: List<String>) {
        lines.clear()
        lines.addAll(next)
        invalidate()
    }

    fun touch(x: Float, y: Float, color: Int) {
        point = PointF(x, y)
        markerColor = color
        trail.addLast(PointF(x, y))
        while (trail.size > 32) trail.removeFirst()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (band in bands) {
            fill.color = (band.color and 0x00FFFFFF) or 0x4D000000
            canvas.drawRect(band.rect, fill)
            border.color = band.color
            canvas.drawRect(RectF(band.rect), border)
            drawBandLabel(canvas, band)
        }
        for (i in 1 until trail.size) {
            canvas.drawLine(trail[i - 1].x, trail[i - 1].y, trail[i].x, trail[i].y, marker.apply { color = markerColor })
        }
        point?.let { canvas.drawCircle(it.x, it.y, 12f * density, marker.apply { color = markerColor }) }
        drawHud(canvas)
    }

    private fun drawBandLabel(canvas: Canvas, band: Band) {
        val rect = band.rect
        val width = text.measureText(band.label)
        if (rect.width() < rect.height()) {
            val x = if (rect.left < this.width / 2) rect.right + 4f * density else rect.left - width - 4f * density
            val y = (rect.top + rect.height() / 2f).coerceAtLeast(rect.top + text.textSize)
            canvas.drawText(band.label, x, y, text)
        } else {
            canvas.drawText(band.label, rect.left + 4f * density, (rect.top - 3f * density).coerceAtLeast(text.textSize), text)
        }
    }

    private fun drawHud(canvas: Canvas) {
        if (lines.isEmpty()) return
        val pad = 8f * density
        val lineHeight = text.textSize * 1.35f
        val width = (lines.maxOfOrNull { text.measureText(it) } ?: 0f) + pad * 2
        val height = lineHeight * lines.size + pad * 2
        canvas.drawRoundRect(8f * density, 8f * density, 8f * density + width, 8f * density + height,
            8f * density, 8f * density, hud)
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, 8f * density + pad, 8f * density + pad + text.textSize + index * lineHeight, text)
        }
    }
}
