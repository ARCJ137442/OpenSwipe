package com.openswipe.ui.component

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.openswipe.overlay.Edge
import kotlin.math.*

@Composable
fun PartitionColorDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val hsv = remember(initial) { FloatArray(3).also { AndroidColor.colorToHSV(initial, it) } }
    var hue by remember(initial) { mutableFloatStateOf(hsv[0]) }
    var saturation by remember(initial) { mutableFloatStateOf(hsv[1]) }
    var brightness by remember(initial) { mutableFloatStateOf(hsv[2]) }
    val argb = AndroidColor.HSVToColor(0xCC, floatArrayOf(hue, saturation, brightness))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("分区颜色") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(36.dp).background(Color(argb), RoundedCornerShape(8.dp)))
                Canvas(Modifier.fillMaxWidth().height(195.dp)
                    .semantics { contentDescription = "色轮，角度选择色相，半径选择饱和度" }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val radius = min(size.width, size.height) * 0.44f
                            fun select(point: Offset) {
                                if (radius <= 0f) return
                                val dx = point.x - size.width / 2f
                                val dy = point.y - size.height / 2f
                                hue = (Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 360f) % 360f
                                saturation = (hypot(dx, dy) / radius).coerceIn(0f, 1f)
                            }
                            select(down.position)
                            down.consume()
                            do {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                select(change.position)
                                change.consume()
                            } while (change.pressed)
                        }
                    }) {
                    val radius = size.minDimension * 0.44f
                    drawCircle(Color.hsv(0f, 0f, brightness), radius / 23f, center)
                    for (ring in 1..9) {
                        val s = ring / 9f
                        val dots = ring * 6
                        for (dot in 0 until dots) {
                            val h = 360f * dot / dots
                            val radians = Math.toRadians(h.toDouble())
                            val point = center + Offset(cos(radians).toFloat(), sin(radians).toFloat()) * (radius * s)
                            drawCircle(Color.hsv(h, s, brightness), radius / 23f, point)
                        }
                    }
                    val radians = Math.toRadians(hue.toDouble())
                    val chosen = center + Offset(cos(radians).toFloat(), sin(radians).toFloat()) * (radius * saturation)
                    drawCircle(Color.Black, 8.dp.toPx(), chosen, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.White, 8.dp.toPx(), chosen, style = Stroke(1.dp.toPx()))
                }
                Text("明度 ${(brightness * 100).roundToInt()}%")
                Slider(value = brightness, onValueChange = { brightness = it })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(argb) }) { Text("确定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}


@Composable
fun EdgePreview(edge: Edge, colors: List<Int>, index: Int, distance: Float, threshold: Float, hasSecondary: Boolean) {
    Canvas(Modifier.fillMaxWidth().height(if (edge == Edge.BOTTOM) 100.dp else 132.dp)
        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))) {
        if (colors.isEmpty()) return@Canvas
        val bottom = edge == Edge.BOTTOM
        val length = if (bottom) size.width else size.height
        val extent = if (bottom) size.height else size.width
        val segment = length / colors.size
        val band = 5.dp.toPx().coerceAtMost(extent)
        fun point(along: Float, inward: Float): Offset = when (edge) {
            Edge.LEFT -> Offset(inward, along)
            Edge.RIGHT -> Offset(size.width - inward, along)
            Edge.BOTTOM -> Offset(along, size.height - inward)
        }
        colors.forEachIndexed { i, c ->
            val a = point(i * segment, 0f)
            val b = point((i + 1) * segment, band)
            drawRect(Color(c), Offset(min(a.x,b.x), min(a.y,b.y)), Size(abs(a.x-b.x), abs(a.y-b.y)))
        }
        if (index !in colors.indices || distance <= 0f) return@Canvas
        val mid = segment * (index + 0.5f)
        val half = min(segment * 0.48f, 38.dp.toPx())
        val tip = band + distance.coerceIn(0f, 200f) / 200f * (extent - band) * 0.86f
        val path = Path()
        fun curve(c1: Offset, c2: Offset, end: Offset) {
            path.cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
        }
        val start = point(mid - half, band)
        path.moveTo(start.x, start.y)
        curve(point(mid-half*0.45f, band), point(mid-half*0.4f, tip), point(mid, tip))
        curve(point(mid+half*0.4f, tip), point(mid+half*0.45f, band), point(mid+half, band))
        path.close()
        drawPath(path, Color(colors[index]))
        val count = if (hasSecondary && distance >= threshold) 2 else 1
        val arm = min(4.dp.toPx(), (tip-band) / 6f)
        repeat(count) { n ->
            val x = (band + tip) / 2f + (n - (count-1)/2f) * arm * 1.7f
            drawLine(Color.White, point(mid-arm, x-arm/2), point(mid, x+arm/2), 2.dp.toPx())
            drawLine(Color.White, point(mid, x+arm/2), point(mid+arm, x-arm/2), 2.dp.toPx())
        }
    }
}
