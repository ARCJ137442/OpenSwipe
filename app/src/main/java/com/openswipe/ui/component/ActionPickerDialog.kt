package com.openswipe.ui.component

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.openswipe.model.ActionNode
import com.openswipe.ui.util.actionCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PartitionActionDialog(
    primary: ActionNode,
    secondary: ActionNode,
    onDismiss: () -> Unit,
    onDone: (ActionNode, ActionNode) -> Unit,
) {
    var first by remember(primary) { mutableStateOf(primary) }
    var second by remember(secondary) { mutableStateOf(secondary) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("分区动作") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionDropdown("主动作", first, "分区的主要操作。达到短滑门槛或轻推成立后，松手执行。") { first = it }
                ActionDropdown("次动作", second, "只在滑动模式达到长滑距离时替代主动作。轻推时不会触发，但设置会保留。选无操作可关闭次动作。") { second = it }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(first, second) }) { Text("完成") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun ActionDropdown(label: String, selected: ActionNode, help: String, onSelect: (ActionNode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var chooseApp by remember { mutableStateOf(false) }
    var customStart by remember { mutableStateOf<CustomActionKind?>(null) }
    val groups = remember { actionCategories() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text("$label · ${selected.label}", Modifier.weight(1f, fill = false))
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
            }
            DropdownMenu(expanded, { expanded = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                groups.forEach { (category, actions) ->
                    Text(category, Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium)
                    actions.forEach { action ->
                        val reason = action.unavailableReason(Build.VERSION.SDK_INT)
                        DropdownMenuItem(
                            text = { Text(if (reason == null) action.label else "${action.label}（$reason）") },
                            enabled = reason == null,
                            onClick = { expanded = false; onSelect(action) },
                        )
                    }
                    if (category == "应用") {
                        DropdownMenuItem(text = { Text("启动应用…") }, onClick = {
                            expanded = false
                            chooseApp = true
                        })
                    }
                }
                Text("自定义", Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium)
                DropdownMenuItem(
                    text = { Text(if (selected is ActionNode.HttpAction) "编辑 HTTP 请求…" else "HTTP 请求…") },
                    onClick = { expanded = false; customStart = CustomActionKind.HTTP },
                )
                DropdownMenuItem(
                    text = { Text(if (selected is ActionNode.Notify) "编辑通知…" else "发送通知…") },
                    onClick = { expanded = false; customStart = CustomActionKind.NOTIFY },
                )
            }
        }
        SettingHelp(label, help)
    }
    if (chooseApp) LauncherDialog({ chooseApp = false }) {
        chooseApp = false
        onSelect(it)
    }
    customStart?.let { start ->
        CustomActionDialog(
            start = start,
            initial = selected,
            onDismiss = { customStart = null },
            onSave = { customStart = null; onSelect(it) },
        )
    }
}

@Composable
private fun LauncherDialog(onDismiss: () -> Unit, onSelect: (ActionNode) -> Unit) {
    val pm = LocalContext.current.packageManager
    val apps by produceState<List<ActionNode.LaunchApp>?>(null, pm) {
        value = withContext(Dispatchers.IO) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            runCatching {
                pm.queryIntentActivities(intent, 0).map { app ->
                    ActionNode.LaunchApp(app.activityInfo.packageName, app.loadLabel(pm).toString())
                }.distinctBy { it.packageName }.sortedBy { it.appName }
            }.getOrDefault(emptyList())
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择要启动的应用") },
        text = {
            val choices = apps
            when {
                choices == null -> CircularProgressIndicator()
                choices.isEmpty() -> Text("没有可用的启动入口")
                else -> LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(choices, key = { it.packageName }) { app ->
                        TextButton(onClick = { onSelect(app) }, modifier = Modifier.fillMaxWidth()) {
                            Text(app.appName)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
