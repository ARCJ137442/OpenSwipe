package com.openswipe.ui.component

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable
internal fun PartitionColorDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val hsv = remember(initial) { FloatArray(3).also { AndroidColor.colorToHSV(initial, it) } }
    var hue by rememberSaveable(initial) { mutableFloatStateOf(hsv[0]) }
    var saturation by rememberSaveable(initial) { mutableFloatStateOf(hsv[1]) }
    var brightness by rememberSaveable(initial) { mutableFloatStateOf(hsv[2]) }
    val argb = AndroidColor.HSVToColor(AndroidColor.alpha(initial), floatArrayOf(hue, saturation, brightness))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("反馈颜色") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                val shape = MaterialTheme.shapes.small
                Box(Modifier.fillMaxWidth().height(30.dp).background(Color(argb), shape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, shape))
                Box(Modifier.fillMaxWidth().height(148.dp)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = minOf(size.width, size.height) * 0.44f
                            if (radius <= 0f || (down.position - center).getDistance() > radius) return@awaitEachGesture
                            var change = down
                            while (!change.isConsumed) {
                                val delta = change.position - center
                                hue = (Math.toDegrees(atan2(delta.y, delta.x).toDouble()).toFloat() + 360f) % 360f
                                saturation = (delta.getDistance() / radius).coerceIn(0f, 1f)
                                change.consume()
                                if (!change.pressed) break
                                change = awaitPointerEvent().changes.singleOrNull()?.takeIf { it.id == down.id } ?: break
                            }
                        }
                    }.drawWithCache {
                        val radius = size.minDimension * 0.44f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val spectrum = Brush.sweepGradient((0..6).map { Color.hsv((60f * it) % 360f, 1f, 1f) }, center)
                        val saturationMask = Brush.radialGradient(listOf(Color.White, Color.Transparent), center, radius.coerceAtLeast(1f))
                        onDrawBehind {
                            drawCircle(spectrum, radius = radius, center = center)
                            drawCircle(saturationMask, radius = radius, center = center)
                            drawCircle(Color.Black.copy(alpha = 1f - brightness), radius = radius, center = center)
                            val angle = Math.toRadians(hue.toDouble())
                            val dot = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius * saturation)
                            drawCircle(Color.Black, 6.dp.toPx(), dot, style = Stroke(3.dp.toPx()))
                            drawCircle(Color.White, 6.dp.toPx(), dot, style = Stroke(1.dp.toPx()))
                        }
                    })
                ColorSlider("色相", hue, 0f..359f, "°") { hue = it }
                ColorSlider("饱和度", saturation * 100, 0f..100f, "%") { saturation = it / 100f }
                ColorSlider("明度", brightness * 100, 0f..100f, "%") { brightness = it / 100f }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(argb) }) { Text("确定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun ColorSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, unit: String, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text("$label · ${value.roundToInt()}$unit", style = MaterialTheme.typography.labelMedium)
        Slider(value.coerceIn(range), onChange, valueRange = range, modifier = Modifier.semantics { contentDescription = label })
    }
}
