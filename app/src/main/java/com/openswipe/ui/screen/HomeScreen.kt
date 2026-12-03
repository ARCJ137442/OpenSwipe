package com.openswipe.ui.screen

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.openswipe.OpenSwipeApp
import com.openswipe.gesture.GestureConfig
import com.openswipe.overlay.Edge
import com.openswipe.service.GestureAccessibilityService
import com.openswipe.service.KeepAliveService
import com.openswipe.ui.util.edgeLabel
import com.openswipe.ui.viewmodel.RuleConfigViewModel
import com.openswipe.util.PermissionHelper

internal fun openExternal(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: RuntimeException) {
        Toast.makeText(context, "系统未提供可用入口", Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun Form(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

@Composable
internal fun Toggle(label: String, checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = change, enabled = enabled)
    }
}

@Composable
internal fun HomeScreen(app: OpenSwipeApp, config: GestureConfig, guide: () -> Unit, openEdge: (Edge) -> Unit) {
    val context = LocalContext.current
    val service by GestureAccessibilityService.serviceState.collectAsState()
    var enabled by remember { mutableStateOf(PermissionHelper.isAccessibilityServiceEnabled(context)) }
    var optimized by remember { mutableStateOf(!PermissionHelper.isBatteryOptimizationIgnored(context)) }
    var navMode by remember { mutableIntStateOf(-1) }
    fun hasNotificationPermission() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var notifications by remember { mutableStateOf(hasNotificationPermission()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifications = it
        if (it) KeepAliveService.refreshNotification(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        navMode = runCatching { Settings.Secure.getInt(context.contentResolver, "navigation_mode", -1) }.getOrDefault(-1)
        optimized = !PermissionHelper.isBatteryOptimizationIgnored(context)
        enabled = PermissionHelper.isAccessibilityServiceEnabled(context)
        notifications = hasNotificationPermission()
        if (notifications) KeepAliveService.refreshNotification(context)
    }
    Form {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                val connected = service == GestureAccessibilityService.ServiceState.CONNECTED
                if (!connected && !enabled) TextButton(onClick = guide) { Text("无障碍未开启，点击去开启") }
                Toggle(if (!enabled && !connected) "手势服务" else if (!connected) "等待服务连接"
                    else if (config.serviceEnabled) "手势已开启" else "手势已暂停", config.serviceEnabled) {
                    if (!enabled && !connected) guide() else app.save { app.updateServiceEnabled(it) }
                }
                if (!notifications && Build.VERSION.SDK_INT >= 33) TextButton(onClick = {
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("允许显示手势服务通知") }
            }
        }
        if (!config.navigationHintDismissed && (navMode == 2 || navMode == -1)) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("系统边缘手势可能先截走滑动，建议切换到三键导航。")
                    Row {
                        TextButton(onClick = { openExternal(context, Intent(Settings.ACTION_SETTINGS)) }) { Text("打开系统设置") }
                        TextButton(onClick = { app.save { app.dismissNavigationHint() } }) { Text("不再提示") }
                    }
                }
            }
        }
        if (optimized) Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("电池优化可能中断后台手势识别")
                TextButton(onClick = { PermissionHelper.requestIgnoreBatteryOptimization(context) }) { Text("电池优化设置") }
            }
        }
        EdgeCards(app, config, openEdge)
    }
}

@Composable
internal fun EdgesScreen(app: OpenSwipeApp, config: GestureConfig, openEdge: (Edge) -> Unit) {
    var presets by remember { mutableStateOf(false) }
    Form {
        EdgeCards(app, config, openEdge)
        OutlinedButton(enabled = !config.configReadError, onClick = { presets = true }) { Text("应用预设") }
    }
    if (presets) AlertDialog(onDismissRequest = { presets = false }, title = { Text("替换三边分区配置") },
        text = { Column { RuleConfigViewModel.presets.forEach { (name, graph) ->
            TextButton(onClick = { app.save { app.applyRules(graph) }; presets = false }) { Text(name) }
        } } }, confirmButton = { TextButton(onClick = { presets = false }) { Text("取消") } })
}

@Composable
private fun EdgeCards(app: OpenSwipeApp, config: GestureConfig, openEdge: (Edge) -> Unit) {
    Edge.entries.forEach { edge ->
        val group = config.edges.getValue(edge)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Toggle("${edgeLabel(edge)}边缘 · ${group.partitions.size} 个分区", group.enabled, !config.configReadError) {
                    app.save { app.updateEdgeEnabled(edge, it) }
                }
                TextButton(onClick = { openEdge(edge) }) { Text("颜色、动作与分区") }
            }
        }
    }
}
