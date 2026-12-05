package com.openswipe.ui.screen

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.openswipe.gesture.GestureConfig
import com.openswipe.ui.component.Form
import com.openswipe.ui.component.SectionTitle
import com.openswipe.util.PermissionHelper

@Composable
internal fun PermissionGuideScreen(status: ServiceStatus, config: GestureConfig, onBack: () -> Unit) {
    val context = LocalContext.current
    var batteryExempt by remember { mutableStateOf(PermissionHelper.isBatteryOptimizationIgnored(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { batteryExempt = PermissionHelper.isBatteryOptimizationIgnored(context) }
    Form {
        SectionTitle("无障碍授权", "系统授权后才可以在应用之外识别与回放边缘触摸，并执行已绑定动作。你可以随时在系统设置撤销；应用内容不联网、不上传。")
        Text(if (status.authorized) "已授权" else "未授权 · 系统手势不可用")
        if (!status.authorized) Button(onClick = { PermissionHelper.openAccessibilitySettings(context) }) { Text("打开无障碍设置") }
        else TextButton(onClick = { PermissionHelper.openAccessibilitySettings(context) }) { Text("打开无障碍设置") }
        HorizontalDivider()
        SectionTitle("服务连接", "授权和连接不是同一件事。已授权但未连接时可到无障碍设置查看服务状态。未连接也可以编辑分区和试滑。")
        Text(if (status.connected) "已连接" else "未连接")
        Text(when {
            config.configReadError -> "配置读取失败"
            !config.serviceEnabled -> "手势已暂停"
            else -> "已设置为启用"
        }, style = MaterialTheme.typography.bodyMedium)
        HorizontalDivider()
        SectionTitle("电池优化", "忽略电池优化可降低后台被回收的概率，但不保证恢复。系统重连不会打开设置界面；强行停止与普通后台回收不同。")
        Text(if (batteryExempt) "已忽略电池优化" else "使用系统默认策略 · 可选")
        if (!batteryExempt) TextButton(onClick = { PermissionHelper.requestIgnoreBatteryOptimization(context) }) { Text("请求忽略电池优化") }
        TextButton(onClick = onBack) { Text("返回配置") }
    }
}
