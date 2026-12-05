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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import com.openswipe.OpenSwipeApp
import com.openswipe.gesture.GestureConfig
import com.openswipe.service.GestureAccessibilityService
import com.openswipe.service.KeepAliveService
import com.openswipe.ui.component.SettingHelp
import com.openswipe.ui.component.SettingToggle
import com.openswipe.util.PermissionHelper

internal data class ServiceStatus(val authorized: Boolean, val connected: Boolean)

@Composable
internal fun rememberServiceStatus(): ServiceStatus {
    val context = LocalContext.current
    val service by GestureAccessibilityService.serviceState.collectAsState()
    var authorized by remember { mutableStateOf(PermissionHelper.isAccessibilityServiceEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { authorized = PermissionHelper.isAccessibilityServiceEnabled(context) }
    LaunchedEffect(service) { authorized = PermissionHelper.isAccessibilityServiceEnabled(context) }
    return ServiceStatus(authorized, service == GestureAccessibilityService.ServiceState.CONNECTED)
}

@Composable
internal fun ServiceStrip(app: OpenSwipeApp, config: GestureConfig, status: ServiceStatus, openPermissions: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            val connection = when {
                status.authorized && status.connected -> "已授权 · 服务已连接"
                status.authorized -> "已授权 · 服务未连接"
                status.connected -> "未授权 · 服务尚未断开"
                else -> "未授权 · 服务未连接"
            }
            SettingToggle(
                "暂停手势", checked = !config.serviceEnabled && !config.configReadError,
                enabled = status.authorized && !config.configReadError, summary = connection,
                help = "此开关只暂停手势，不撤销无障碍授权，也不会清除三边配置。授权、连接与暂停是三个独立状态。",
                onChange = { paused -> app.save { app.updateServiceEnabled(!paused) } },
            )
            if (!status.authorized || !status.connected) {
                TextButton(onClick = openPermissions) { Text(if (status.authorized) "检查权限与连接" else "启用无障碍") }
            }
            if (config.configReadError) {
                Text("无法读取配置，当前不接管触摸。已保留原数据；地图显示默认值。", color = colors.error,
                    style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = app::reloadSettings) { Text("重新读取") }
            }
        }
    }
}

@Composable
internal fun SystemOptions(app: OpenSwipeApp, config: GestureConfig) {
    val context = LocalContext.current
    fun hasNotifications() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var notifications by remember { mutableStateOf(hasNotifications()) }
    var gestureNavigation by remember { mutableStateOf(false) }
    val requestNotification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifications = granted
        if (granted) KeepAliveService.refreshNotification(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notifications = hasNotifications()
        gestureNavigation = runCatching { Settings.Secure.getInt(context.contentResolver, "navigation_mode") }.getOrNull() == 2
        if (notifications) KeepAliveService.refreshNotification(context)
    }
    if (Build.VERSION.SDK_INT >= 33) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (notifications) "已允许服务通知" else "未允许服务通知", Modifier.weight(1f))
            SettingHelp("服务通知", "用于查看服务状态与暂停手势。通知权限不等于无障碍授权；不允许通知并不等于关闭手势。")
        }
        if (!notifications) {
            TextButton(onClick = { requestNotification.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("允许服务通知") }
            TextButton(onClick = {
                openExternal(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("打开通知设置") }
        }
    }
    if (gestureNavigation && !config.navigationHintDismissed) {
        Text("系统可能正在使用手势导航。发生冲突时可在系统设置中比较三键导航。", style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = { openExternal(context, Intent(Settings.ACTION_SETTINGS)) }) { Text("打开系统设置") }
        TextButton(onClick = { app.save { app.dismissNavigationHint() } }) { Text("不再提示") }
    }
}

@Composable
internal fun AccessibilityConflictWarning() {
    val context = LocalContext.current
    var others by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        others = PermissionHelper.otherEnabledAccessibilityServices(context)
    }
    if (others.isNotEmpty()) {
        Surface(color = MaterialTheme.colorScheme.errorContainer) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text("检测到同时启用的无障碍服务", style = MaterialTheme.typography.titleSmall)
                Text(others.joinToString("、") { it.second }, style = MaterialTheme.typography.bodyMedium)
                Text("它们会和 OpenSwipe 争抢同一条边缘的触摸。测试时只保留 OpenSwipe。",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

internal fun openExternal(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: RuntimeException) {
        Toast.makeText(context, "系统未提供可用入口", Toast.LENGTH_SHORT).show()
    }
}
