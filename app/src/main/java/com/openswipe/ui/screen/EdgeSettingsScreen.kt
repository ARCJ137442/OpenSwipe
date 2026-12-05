package com.openswipe.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.openswipe.OpenSwipeApp
import com.openswipe.gesture.GestureConfig
import com.openswipe.model.EdgeConfig
import com.openswipe.model.EdgeConfigJson
import com.openswipe.model.EdgeSaveResult
import com.openswipe.model.GestureDefaults
import com.openswipe.overlay.Edge
import com.openswipe.ui.component.*
import com.openswipe.ui.util.partitionNumber
import kotlinx.coroutines.launch
import org.json.JSONObject

private val EdgeSaver = Saver<EdgeConfig, String>(
    save = { EdgeConfigJson.encodeEdge(it).toString() },
    restore = { EdgeConfigJson.decodeEdge(JSONObject(it)) },
)

private enum class DiscardTarget { EXIT, RELOAD }
private enum class PartitionDialog { COLOR, ACTIONS }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EdgeSettingsScreen(
    app: OpenSwipeApp,
    config: GestureConfig,
    saved: EdgeConfig,
    initialIndex: Int,
    onDone: () -> Unit,
) {
    val edge = saved.edge
    val scope = rememberCoroutineScope()
    var base by rememberSaveable(edge, stateSaver = EdgeSaver) { mutableStateOf(saved) }
    var draft by rememberSaveable(edge, stateSaver = EdgeSaver) { mutableStateOf(saved) }
    var selectedIndex by rememberSaveable(edge, initialIndex) { mutableIntStateOf(initialIndex) }
    var discarding by rememberSaveable { mutableStateOf<DiscardTarget?>(null) }
    var dialog by rememberSaveable { mutableStateOf<PartitionDialog?>(null) }
    var failure by remember { mutableStateOf<EdgeSaveResult?>(null) }
    var saving by remember { mutableStateOf(false) }
    val dirty = base != draft && draft != saved
    val conflict = dirty && (saved != base || failure == EdgeSaveResult.CONFLICT)
    val writable = !config.configReadError && !saving
    val index = selectedIndex.coerceIn(draft.partitions.indices)
    val selected = draft.partitions[index]

    LaunchedEffect(saved) {
        if (!saving && (base == draft || saved == draft)) {
            base = saved
            draft = saved
            failure = null
        }
    }
    BackHandler(enabled = dirty || saving) { if (!saving) discarding = DiscardTarget.EXIT }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Form(Modifier.weight(1f)) {
            SectionTitle("试滑", "在框内贴近边缘向内划。试滑共用实际判定和反馈，不执行动作、不保存。画布按比例缩放，不模拟系统抢占输入。")
            SwipePractice(group = draft, config = config, selectedIndex = index)
            HorizontalDivider()
            SettingToggle("启用此边缘", draft.enabled, writable,
                help = "只控制当前边缘。关闭后各分区不再接管触摸，动作和颜色保留。") {
                draft = draft.copy(enabled = it)
            }
            SectionTitle("触发范围", "只作用于当前边缘。左右可以分别设置；数值越小越不易误触，越大越容易起手。")
            val bottom = edge == Edge.BOTTOM
            val thicknessRange = if (bottom) GestureDefaults.TRIGGER_HEIGHT_RANGE else GestureDefaults.TRIGGER_WIDTH_RANGE
            val fallbackDp = if (bottom) config.bottomTriggerHeightDp else config.edgeTriggerWidthDp
            SettingSlider(
                label = if (bottom) "触发高度" else "触发宽度",
                saved = draft.triggerThicknessDp ?: fallbackDp,
                range = thicknessRange,
                steps = if (bottom) 73 else 43,
                unit = "dp",
                help = when {
                    bottom -> "从底边向上多高开始识别手势。默认 10dp；加高可能覆盖输入法空格键，非手势点按会走回放。"
                    edge == Edge.RIGHT -> "从右边向内多宽开始识别手势。默认 20dp；20dp 可能覆盖输入法最右列 p 键，点按 p 时有时无时调到 10dp，让该区域原生交给输入法。"
                    else -> "从左边向内多宽开始识别手势。默认 20dp；20dp 可能覆盖输入法最左列按键，受影响时调到 10dp。"
                },
            ) { draft = draft.copy(triggerThicknessDp = it) }
            if (draft.triggerThicknessDp != null) {
                TextButton(enabled = writable, onClick = { draft = draft.copy(triggerThicknessDp = null) }) {
                    Text("恢复全局默认")
                }
            }
            SectionTitle("分区数量", "每条边等分。减少数量时收起最后几个分区，增加时按原编号恢复。应用后才改变实际触发范围。")
            val count = draft.partitions.size
            val limit = EdgeConfig.limit(edge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().semantics { contentDescription = "分区数量" }) {
                for (n in 1..limit) {
                    SegmentedButton(selected = n == count, enabled = writable,
                        shape = SegmentedButtonDefaults.itemShape(index = n - 1, count = limit),
                        onClick = { draft = draft.resized(n) }) { Text(n.toString()) }
                }
            }
            if (draft.parkedPartitions.isNotEmpty()) {
                Text("${draft.parkedPartitions.size} 个分区已收起", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
            SectionTitle("分区", "侧边从上往下、底边从左往右编号。选择只改变当前编辑的分区。")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().semantics { contentDescription = "选择分区" }) {
                for ((i, part) in draft.partitions.withIndex()) {
                    SegmentedButton(selected = i == index, onClick = { selectedIndex = i },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = count),
                        modifier = Modifier.semantics { contentDescription = "第 ${i + 1} 区${if (part.enabled) "" else "，已停用"}" },
                        icon = {}) { Text(partitionNumber(i)) }
                }
            }
            key(index) {
                PartitionControls(edge = edge, part = selected, writable = writable,
                    change = { transform -> draft = draft.updatePartition(index, transform) },
                    onColor = { dialog = PartitionDialog.COLOR }, onActions = { dialog = PartitionDialog.ACTIONS })
            }
        }
        if (dirty || config.configReadError || failure != null) {
            HorizontalDivider()
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                val feedback = when {
                    config.configReadError -> "无法读取保存的配置，暂不能应用。"
                    conflict -> EdgeSaveResult.CONFLICT.message
                    else -> failure?.message
                }
                if (feedback != null) Text(feedback, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalArrangement = Arrangement.Center) {
                    if (config.configReadError) TextButton(onClick = app::reloadSettings, enabled = !saving) { Text("重读设置") }
                    else if (conflict) TextButton(onClick = { discarding = DiscardTarget.RELOAD }, enabled = !saving) { Text("载入已保存版本") }
                    else TextButton(enabled = !saving, onClick = { discarding = DiscardTarget.EXIT }) { Text("取消") }
                    Button(
                        enabled = dirty && writable && !conflict,
                        onClick = {
                            if (saving) return@Button
                            saving = true
                            failure = null
                            val request = app.submitEdgeEdits(mapOf(edge to base), mapOf(edge to draft))
                            scope.launch {
                                val result = request.await()
                                saving = false
                                if (result == EdgeSaveResult.SAVED) onDone() else failure = result
                            }
                        },
                    ) { Text(if (saving) "保存中" else "应用更改") }
                }
            }
        }
    }

    when (dialog) {
        PartitionDialog.COLOR -> PartitionColorDialog(selected.color, { dialog = null }) { color ->
            draft = draft.updatePartition(index) { it.copy(color = color) }
            dialog = null
        }
        PartitionDialog.ACTIONS -> PartitionActionDialog(selected.primary, selected.secondary, { dialog = null }) { primary, secondary ->
            draft = draft.updatePartition(index) { it.copy(primary = primary, secondary = secondary) }
            dialog = null
        }
        null -> Unit
    }
    discarding?.let { target ->
        AlertDialog(
            onDismissRequest = { discarding = null }, title = { Text("放弃本次更改？") },
            text = { Text("此边缘的草稿会丢弃，已经保存的配置不变。") },
            confirmButton = {
                TextButton(onClick = {
                    discarding = null
                    when (target) {
                        DiscardTarget.EXIT -> onDone()
                        DiscardTarget.RELOAD -> {
                            base = saved
                            draft = saved
                            selectedIndex = index.coerceIn(saved.partitions.indices)
                            failure = null
                        }
                    }
                }) { Text("放弃更改") }
            },
            dismissButton = { TextButton(onClick = { discarding = null }) { Text("继续编辑") } },
        )
    }
}
