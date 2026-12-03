package com.openswipe.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.openswipe.OpenSwipeApp
import com.openswipe.model.*
import com.openswipe.ui.component.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun EdgeSettingsScreen(app: OpenSwipeApp, group: EdgeConfig, writable: Boolean) {
    val edge = group.edge
    val scope = rememberCoroutineScope()
    val count = group.partitions.size
    var previewIndex by remember(edge, count) { mutableIntStateOf(0) }
    var distance by remember(edge, count) { mutableFloatStateOf(0f) }
    var dragDistance by remember(edge, count) { mutableStateOf<Float?>(null) }
    var animation by remember { mutableStateOf<Job?>(null) }
    val selected = group.partitions.getOrElse(previewIndex) { group.partitions.first() }
    var colorIndex by remember(edge, count) { mutableStateOf<Int?>(null) }
    var actionsIndex by remember(edge, count) { mutableStateOf<Int?>(null) }
    DisposableEffect(edge, count) { onDispose { animation?.cancel() } }

    fun play(index: Int, from: Float, trial: Boolean) {
        animation?.cancel()
        previewIndex = index
        animation = scope.launch {
            val stretch = Animatable(if (trial) 0f else from)
            if (trial) stretch.animateTo(from, tween(260, easing = LinearEasing)) { distance = value }
            stretch.animateTo(0f, tween(160, easing = { u -> 1f - (1f-u)*(1f-u)*(1f-u) })) { distance = value }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            EdgePreview(edge, group.partitions.map { it.color }, previewIndex, distance,
                dragDistance ?: selected.secondaryDistancePx, selected.secondary != ActionNode.NoAction && selected.triggerMode == TriggerMode.SWIPE)
        }
        Form {
            Text("分区数量 · $count")
            val max = EdgeConfig.limit(edge)
            Slider(value = count.toFloat(), valueRange = 1f..max.toFloat(), steps = max-2, enabled = writable,
                onValueChange = { value -> app.save { app.resizePartitions(edge, value.roundToInt()) } })
            group.partitions.forEachIndexed { index, part ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Toggle("分区 ${index + 1}", part.enabled, writable) { state ->
                            app.save { app.updatePartition(edge, index) { it.copy(enabled = state) } }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(enabled = writable, onClick = { colorIndex = index }) {
                                Box(Modifier.size(24.dp).background(Color(part.color), CircleShape))
                                Text(" 颜色")
                            }
                            TextButton(enabled = writable, onClick = { actionsIndex = index }) { Text("⚙ 动作") }
                            TextButton(onClick = {
                                dragDistance = null
                                play(index, (part.secondaryDistancePx + 12f).coerceAtMost(200f), true)
                            }) { Text("试滑") }
                        }
                        Text("主动作 · ${part.primary.label}　次动作 · ${part.secondary.label}")
                        Toggle("接触跟踪（兼容模式）", part.triggerMode == TriggerMode.TOUCH, writable) { touch ->
                            app.save { app.updatePartition(edge, index) {
                                it.copy(triggerMode = if (touch) TriggerMode.TOUCH else TriggerMode.SWIPE)
                            } }
                        }
                        val value = if (previewIndex == index) dragDistance ?: part.secondaryDistancePx else part.secondaryDistancePx
                        Text("长滑距离 · ${value.roundToInt()} px")
                        Slider(value = value.coerceIn(40f, 200f), valueRange = 40f..200f, steps = 159,
                            enabled = writable && part.secondary != ActionNode.NoAction && part.triggerMode == TriggerMode.SWIPE,
                            onValueChange = {
                                animation?.cancel()
                                previewIndex = index
                                dragDistance = it.roundToInt().toFloat()
                                distance = dragDistance ?: 0f
                            },
                            onValueChangeFinished = {
                                val target = dragDistance
                                if (target != null) {
                                    app.save { app.updatePartition(edge, index) { it.copy(secondaryDistancePx = target) } }
                                    play(index, target, false)
                                    dragDistance = null
                                }
                            })
                        if (part.secondary == ActionNode.NoAction) Text("选择次动作后可调")
                        else if (part.triggerMode == TriggerMode.TOUCH) Text("接触跟踪只执行主动作")
                    }
                }
            }
        }
    }
    colorIndex?.let { i ->
        PartitionColorDialog(group.partitions[i].color, { colorIndex = null }) { color ->
            app.save { app.updatePartition(edge, i) { it.copy(color = color) } }
            colorIndex = null
        }
    }
    actionsIndex?.let { i ->
        val part = group.partitions[i]
        PartitionActionDialog(part.primary, part.secondary, { actionsIndex = null }) { p, s ->
            app.save { app.updatePartition(edge, i) { it.copy(primary = p, secondary = s) } }
            actionsIndex = null
        }
    }
}
