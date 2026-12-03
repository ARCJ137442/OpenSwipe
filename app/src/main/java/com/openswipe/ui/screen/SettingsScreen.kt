package com.openswipe.ui.screen

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.openswipe.OpenSwipeApp
import com.openswipe.gesture.GestureConfig
import kotlin.math.roundToInt

@Composable
internal fun SettingsScreen(app: OpenSwipeApp, config: GestureConfig) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Form {
        if (config.configReadError) Text("配置读取失败。当前使用内存默认值，原始分区配置已保留。",
            color = MaterialTheme.colorScheme.error)
        SettingSlider("左右触发宽度", config.edgeTriggerWidthDp, 10f..50f, 39, "dp") { app.save { app.updateEdgeTriggerWidth(it) } }
        SettingSlider("底部触发高度", config.bottomTriggerHeightDp, 20f..80f, 59, "dp") { app.save { app.updateBottomTriggerHeight(it) } }
        Toggle("边缘视觉反馈", config.feedbackEnabled) { app.save { app.updateFeedbackEnabled(it) } }
        Toggle("滑动时播放声音", config.soundEnabled) { app.save { app.updateSoundEnabled(it) } }
        SettingSlider("振动时长", config.vibrationMs.toFloat(), 0f..100f, 19, "ms") {
            app.save { app.updateVibrationMs(it.roundToInt()) }
        }
        HorizontalDivider()
        Text("关于 OpenSwipe", style = MaterialTheme.typography.titleMedium)
        Text("版本 $version · MIT License")
        Text("本应用不联网、不采集用户数据、不进行使用情况分析。")
        OutlinedButton(onClick = {
            openExternal(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ARCJ137442/OpenSwipe")))
        }) { Text("GitHub 仓库") }
    }
}

@Composable
private fun SettingSlider(label: String, saved: Float, range: ClosedFloatingPointRange<Float>, steps: Int,
                          unit: String, commit: (Float) -> Unit) {
    var draft by remember { mutableStateOf<Float?>(null) }
    val value = draft ?: saved
    Column(Modifier.fillMaxWidth()) {
        Text("$label · ${value.roundToInt()} $unit")
        Slider(value = value, valueRange = range, steps = steps, onValueChange = { draft = it },
            onValueChangeFinished = { draft?.let(commit); draft = null })
    }
}
