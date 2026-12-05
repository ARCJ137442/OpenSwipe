package com.openswipe.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import android.view.ViewConfiguration
import com.openswipe.feedback.BezierStretchRenderer
import com.openswipe.gesture.EdgeGeometry
import com.openswipe.gesture.GestureConfig
import com.openswipe.gesture.PartitionSession
import com.openswipe.gesture.SwipeDecision
import com.openswipe.model.ActionNode
import com.openswipe.model.EdgeConfig
import com.openswipe.model.PartitionConfig
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge
import com.openswipe.ui.util.edgeLabel
import com.openswipe.ui.util.inwardLabel

private data class PracticeFrame(val stretch: Float, val along: Float, val scale: Float, val part: PartitionConfig)

@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun SwipePractice(group: EdgeConfig, config: GestureConfig, selectedIndex: Int) {
    val edge = group.edge
    val context = LocalContext.current
    val slop = ViewConfiguration.get(context).scaledTouchSlop
    val holdMs = ViewConfiguration.getLongPressTimeout().toLong()
    val density = LocalDensity.current.density
    val band = config.triggerThicknessPx(edge, density)
    val damping = SwipeDecision.effectiveDamping(config.dampingFactor)
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val renderer = remember(density) { BezierStretchRenderer(density) }
    val previewPart = group.partitions[selectedIndex]
    var frame by remember(group, config) { mutableStateOf<PracticeFrame?>(null) }
    var startIndex by remember(group, config, selectedIndex) { mutableStateOf<Int?>(null) }
    var prediction by remember(group, config) { mutableStateOf<ActionNode?>(null) }
    var outcome by remember(group, config, selectedIndex) { mutableStateOf<PartitionSession.Outcome?>(null) }
    val bottom = edge == Edge.BOTTOM

    fun session(part: PartitionConfig) = PartitionSession(edge, part, config, slop, holdMs)
    fun example(inwardPx: Float, alongPx: Float) {
        val (dx, dy) = when (edge) {
            Edge.LEFT -> inwardPx to alongPx
            Edge.RIGHT -> -inwardPx to alongPx
            Edge.BOTTOM -> alongPx to -inwardPx
        }
        val probe = session(previewPart.copy(enabled = group.enabled && previewPart.enabled))
        probe.move(dx, dy, elapsed = 0L)
        startIndex = selectedIndex
        prediction = null
        outcome = probe.finish(dx, dy)
    }

    Box(
        Modifier.fillMaxWidth().height(166.dp).clip(shape)
            .background(colors.surfaceContainerLow).border(1.dp, colors.outlineVariant, shape),
    ) {
        Canvas(Modifier.matchParentSize()
            .semantics { contentDescription = "${edgeLabel(edge)}试滑区，${inwardLabel(edge)}划；也可用下方样例" }
            .pointerInput(group, config, selectedIndex, density, slop) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val length = if (bottom) size.width else size.height
                    val extent = if (bottom) size.height else size.width
                    if (length <= 0 || extent <= 0) return@awaitEachGesture
                    // Represent the same pixel distances in a smaller canvas, including both axes.
                    val scale = minOf(1f, extent / (band + config.peakThreshold * damping + slop))
                    val fromEdge = when (edge) {
                        Edge.LEFT -> down.position.x
                        Edge.RIGHT -> size.width - down.position.x
                        Edge.BOTTOM -> size.height - down.position.y
                    }
                    if (fromEdge !in 0f..(band * scale).coerceAtLeast(24.dp.toPx())) return@awaitEachGesture
                    val index = EdgeGeometry.partitionAt(group, alongPx = if (bottom) down.position.x else down.position.y, lengthPx = length)
                    val part = group.partitions[index]
                    val probe = session(part.copy(enabled = group.enabled && part.enabled))
                    startIndex = index
                    outcome = null
                    prediction = null
                    down.consume()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.singleOrNull()
                            if (change == null || change.id != down.id || change.isConsumed) {
                                probe.cancel()
                                outcome = PartitionSession.Outcome.Discard
                                break
                            }
                            for (sample in change.historical) {
                                val d = (sample.position - down.position) / scale
                                probe.move(d.x, d.y, sample.uptimeMillis - down.uptimeMillis)
                            }
                            val delta = (change.position - down.position) / scale
                            probe.move(delta.x, delta.y, change.uptimeMillis - down.uptimeMillis)
                            change.consume()
                            if (!change.pressed) {
                                outcome = probe.finish(delta.x, delta.y)
                                break
                            }
                            prediction = probe.actionOnRelease(delta.x, delta.y)
                            frame = PracticeFrame(probe.stretchAt(delta.x, delta.y),
                                along = if (bottom) change.position.x else change.position.y, scale = scale, part = part)
                        }
                    } finally {
                        frame = null
                        prediction = null
                    }
                }
            },
        ) {
            val length = if (bottom) size.width else size.height
            if (length < 1f) return@Canvas
            fun point(along: Float, inset: Float): Offset = when (edge) {
                Edge.LEFT -> Offset(inset, along)
                Edge.RIGHT -> Offset(size.width - inset, along)
                Edge.BOTTOM -> Offset(along, size.height - inset)
            }
            val count = group.partitions.size
            for (index in 1 until count) {
                val split = group.pixelBoundary(index, length.toInt()).toFloat()
                drawLine(colors.outline, point(split, 0f), point(split, 8.dp.toPx()), 1.dp.toPx())
            }
            val index = startIndex ?: selectedIndex
            val center = (group.pixelBoundary(index, length.toInt()) + group.pixelBoundary(index + 1, length.toInt())) / 2f
            drawCircle(colors.primary, radius = 3.dp.toPx(), center = point(center, 9.dp.toPx()))
            val visual = frame ?: return@Canvas
            if (!config.feedbackEnabled) return@Canvas
            val ratio = visual.scale
            renderer.curveColor = visual.part.color
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                val saveCount = native.save()
                native.scale(ratio, ratio)
                renderer.draw(
                    canvas = native, edge = edge, stretch = visual.stretch, touchPosition = visual.along / ratio,
                    secondaryThreshold = SwipeDecision.secondaryThreshold(visual.part, config.minSwipeThresholdPx) ?: Float.POSITIVE_INFINITY,
                    canvasWidth = size.width / ratio, canvasHeight = size.height / ratio,
                    arrowAlpha = BezierStretchRenderer.arrowOpacity(visual.stretch, config.peakThreshold),
                )
                native.restoreToCount(saveCount)
            }
        }
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${edgeLabel(edge)} · ${(startIndex ?: selectedIndex) + 1} 区", color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge)
            Text("模拟", color = colors.primary, style = MaterialTheme.typography.labelMedium)
        }
    }
    val verdict = when (val result = outcome) {
        is PartitionSession.Outcome.Perform -> "模拟命中：${result.action.label}"
        PartitionSession.Outcome.Replay -> "未触发动作"
        PartitionSession.Outcome.Discard -> "已取消"
        null -> prediction?.let { "松手将命中：${it.label}" } ?: "尚未试滑"
    }
    Text(verdict, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.heightIn(min = 24.dp)
        .semantics { if (outcome != null) liveRegion = LiveRegionMode.Polite })
    val short = if (previewPart.triggerMode == TriggerMode.TOUCH) slop + 1f else
        maxOf(slop + 1f, (config.minSwipeThresholdPx + 0.5f) * damping)
    val long = SwipeDecision.secondaryThreshold(previewPart, config.minSwipeThresholdPx)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = { example(inwardPx = short, alongPx = 0f) }) {
            Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp))
            Text(if (previewPart.triggerMode == TriggerMode.SWIPE) "短滑样例" else "向内样例")
        }
        if (long != null) TextButton(onClick = { example(inwardPx = long * damping + 1f, alongPx = 0f) }) { Text("长滑样例") }
        TextButton(onClick = { example(inwardPx = 0f, alongPx = slop + 1f) }) { Text("沿边样例") }
    }
}
