package com.openswipe.ui.screen

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.openswipe.OpenSwipeApp
import com.openswipe.gesture.GestureConfig
import com.openswipe.gesture.ReplayPolicy
import com.openswipe.model.GestureDefaults
import com.openswipe.service.GestureAccessibilityService
import com.openswipe.ui.component.Form
import com.openswipe.ui.component.SectionTitle
import com.openswipe.ui.component.SettingSlider
import com.openswipe.ui.component.SettingToggle
import kotlin.math.roundToInt
import android.widget.Toast

@Composable
internal fun SettingsScreen(app: OpenSwipeApp, config: GestureConfig, wallpaperSurfaces: Boolean, openPermissions: () -> Unit) {
    val context = LocalContext.current
    val hideFromRecents by app.hideFromRecents.collectAsState()
    @Suppress("DEPRECATION")
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    Form {
        SectionTitle("手势识别（高级）", "以下都是默认值而非上限：默认来自本项目的实机验证与保守取值；可随时调整，也可一键恢复。")
        SettingSlider("滑动阻尼", config.dampingFactor, GestureDefaults.DAMPING_RANGE, 29, "×",
            "原始内向位移除以阻尼，得到用于判定的距离。默认 2；调大要划得更远、误触更少，调小更灵敏。") {
            app.save { app.updateDampingFactor((it * 10).roundToInt() / 10f) }
        }
        SettingSlider("短滑阈值", config.minSwipeThresholdPx, GestureDefaults.MIN_SWIPE_RANGE, 21, "px",
            "阻尼后的最小触发距离。默认 30；低于它松手不算手势，会走点击回放。") {
            app.save { app.updateMinSwipeThreshold(it) }
        }
        SettingSlider("反馈峰值", config.peakThreshold, GestureDefaults.PEAK_RANGE, 59, "px",
            "反馈形状达到满幅的阻尼距离，只影响视觉，不改变动作判定。默认 200。") {
            app.save { app.updatePeakThreshold(it) }
        }
        SectionTitle("未命中回放", "手势没有命中动作时，是否把原始触摸交给下层应用。点按指没有移动超过系统触摸阈值的触摸。")
        Column(Modifier.selectableGroup()) {
            for (policy in listOf(ReplayPolicy.TAPS_ONLY, ReplayPolicy.ALWAYS, ReplayPolicy.NEVER)) {
                val label = when (policy) {
                    ReplayPolicy.TAPS_ONLY -> "只回放点按"
                    ReplayPolicy.ALWAYS -> "总是回放"
                    ReplayPolicy.NEVER -> "从不回放"
                }
                val help = when (policy) {
                    ReplayPolicy.TAPS_ONLY ->
                        "条带内的点按（如输入法边缘按键）仍交给下层；滑动未命中或回撤时不回放，避免手势被重放一次。"
                    ReplayPolicy.ALWAYS ->
                        "点按和未命中的滑动都交给下层。更接近完全透传，但滑动失败时可能被重放一次。"
                    ReplayPolicy.NEVER ->
                        "条带内所有未命中触摸都由 OpenSwipe 吞掉。输入法边缘按键也会失效，只在确定不需要透传时使用。"
                }
                ChoiceRow(label, config.replayPolicy == policy, true, help,
                    summary = if (policy == ReplayPolicy.recommended) "推荐" else null) {
                    app.save { app.updateReplayPolicy(policy) }
                }
            }
        }
        TextButton(onClick = {
            app.save { app.resetGestureDefaults() }
            Toast.makeText(context, "已恢复手势默认值", Toast.LENGTH_SHORT).show()
        }) { Text("恢复全局识别默认值（未单独设置的边缘使用 20/10dp；阻尼 2 / 短滑 30 / 峰值 200 / 回放=只点按）") }
        HorizontalDivider()
        SectionTitle("动作反馈")
        SettingToggle("边缘视觉反馈", config.feedbackEnabled,
            help = "跟手显示分区颜色和向内拉伸的形状。关闭只隐藏图形，不改变判定或动作。") {
            app.save { app.updateFeedbackEnabled(it) }
        }
        SettingToggle("动作提示音", config.soundEnabled, help = "只在系统动作执行成功后播放，试滑与未触发的点击不播放。") {
            app.save { app.updateSoundEnabled(it) }
        }
        SettingSlider("振动时长", config.vibrationMs.toFloat(), 0f..100f, 19, "ms",
            "成功执行动作后的振动时间。0 ms 不振动；试滑不请求振动。") {
            app.save { app.updateVibrationMs(it.roundToInt()) }
        }
        HorizontalDivider()
        SectionTitle("外观")
        SettingToggle("界面表面随壁纸", wallpaperSurfaces && Build.VERSION.SDK_INT >= 31,
            enabled = Build.VERSION.SDK_INT >= 31,
            summary = if (Build.VERSION.SDK_INT >= 31) null else "需要 Android 12 或更高版本",
            help = "开启后仅背景、表面与对应文字颜色随系统壁纸。OpenSwipe 标志、强调色和分区自选颜色不会改变。关闭后使用固定浅色或深色表面。") {
            app.save { app.updateWallpaperSurfaces(it) }
        }
        HorizontalDivider()
        SectionTitle("系统与权限")
        AccessibilityConflictWarning()
        SettingToggle("在最近任务中隐藏", hideFromRecents,
            help = "开启后 OpenSwipe 不出现在最近任务列表；进程仍由无障碍服务与保活通知维持。关闭后可作为普通设置任务出现。") {
            app.save { app.updateHideFromRecents(it) }
        }
        TextButton(onClick = openPermissions) { Text("权限与后台运行") }
        SystemOptions(app, config)
        HorizontalDivider()
        SectionTitle("诊断", "运行日志记录服务连接、传感器创建/移除、触摸判定与回放结果，不含输入内容。")
        SettingToggle("开发者可视化", config.developerOverlay,
            summary = "触发带、触摸点与判定实时显示；非触摸窗口",
            help = "在屏幕上画出实际触发带、最近触摸点/轨迹、判定结果和状态 HUD。窗口不可触摸，不会制造新的死区；在本应用内也显示。") {
            app.save { app.updateDeveloperOverlay(it) }
        }
        TextButton(onClick = {
            val service = GestureAccessibilityService.getInstance()
            if (service == null) {
                Toast.makeText(context, "服务未连接，无法自检", Toast.LENGTH_SHORT).show()
            } else {
                service.scheduleSelfTest(1500)
                Toast.makeText(context, "1.5 秒后注入左边缘滑动（会执行该区动作）", Toast.LENGTH_LONG).show()
            }
        }) { Text("自检：注入左边缘滑动（会执行该区动作）") }
        TextButton(onClick = { showDiagnostics = true }) { Text("查看与复制运行日志") }
        HorizontalDivider()
        SectionTitle("关于 OpenSwipe")
        Text("版本 $version · MIT License", style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = {
            openExternal(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ARCJ137442/OpenSwipe")))
        }) { Text("GitHub 仓库") }
    }
    if (showDiagnostics) DiagDialog { showDiagnostics = false }
}
