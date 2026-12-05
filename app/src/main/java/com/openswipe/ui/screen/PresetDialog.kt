package com.openswipe.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.openswipe.OpenSwipeApp
import com.openswipe.model.EdgeConfig
import com.openswipe.model.EdgeConfigJson
import com.openswipe.model.EdgeSaveResult
import com.openswipe.overlay.Edge
import com.openswipe.rule.Presets
import com.openswipe.ui.util.edgeLabel
import com.openswipe.ui.util.partitionActions
import kotlinx.coroutines.launch

@Composable
internal fun PresetDialog(app: OpenSwipeApp, current: Map<Edge, EdgeConfig>, onDismiss: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var snapshot by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<EdgeSaveResult?>(null) }
    val scope = rememberCoroutineScope()
    val preview = remember(selected) { Presets.choices[selected]?.let { EdgeConfig.fromRules(it.rules) } }
    val base = remember(snapshot) { snapshot?.let(EdgeConfigJson::decode) }
    val conflict = base != null && base != current || failure == EdgeSaveResult.CONFLICT
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(selected ?: "选择预设") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (preview == null) {
                    Presets.choices.keys.forEach { name ->
                        OutlinedButton(onClick = {
                            snapshot = EdgeConfigJson.encode(current)
                            selected = name
                            failure = null
                        }, modifier = Modifier.fillMaxWidth()) { Text(name) }
                    }
                } else {
                    Text("预览 · 尚未应用", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    Edge.entries.forEach { edge ->
                        val group = preview.getValue(edge)
                        Text(edgeLabel(edge), style = MaterialTheme.typography.titleMedium)
                        Text(if (group.enabled) group.partitions.mapIndexed { i, part -> "${i + 1} 区 · ${partitionActions(part)}" }.joinToString("\n")
                            else "停用整条边缘", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("这会替换三条边的分区、动作、颜色和收起的分区。全局设置不变；没有一键撤销。")
                    if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    val error = if (conflict) EdgeSaveResult.CONFLICT else failure
                    error?.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            if (preview != null && base != null) TextButton(
                enabled = !saving && !conflict,
                onClick = {
                    if (saving) return@TextButton
                    saving = true
                    val request = app.submitEdgeEdits(base, preview)
                    scope.launch {
                        val result = request.await()
                        saving = false
                        if (result == EdgeSaveResult.SAVED) onDismiss() else failure = result
                    }
                },
            ) { Text(if (saving) "正在应用" else "替换三边") }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = { if (selected == null) onDismiss() else selected = null }) {
                Text(if (selected == null) "关闭" else "返回预设")
            }
        },
    )
}

internal val EdgeSaveResult.message: String?
    get() = when (this) {
        EdgeSaveResult.SAVED -> null
        EdgeSaveResult.CONFLICT -> "已保存的配置有变化，未覆盖。"
        EdgeSaveResult.UNREADABLE -> "无法读取当前配置，未覆盖原数据。"
        EdgeSaveResult.WRITE_FAILED -> "保存失败，改动尚未应用。可重试。"
    }
