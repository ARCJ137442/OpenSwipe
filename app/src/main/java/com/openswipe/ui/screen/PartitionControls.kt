package com.openswipe.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.openswipe.model.ActionNode
import com.openswipe.model.PartitionConfig
import com.openswipe.model.TouchDirection
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge
import com.openswipe.ui.component.SectionTitle
import com.openswipe.ui.component.SettingHelp
import com.openswipe.ui.component.SettingToggle
import com.openswipe.ui.util.inwardLabel
import kotlin.math.roundToInt

@Composable
internal fun PartitionControls(
    edge: Edge,
    part: PartitionConfig,
    writable: Boolean,
    change: ((PartitionConfig) -> PartitionConfig) -> Unit,
    onColor: () -> Unit,
    onActions: () -> Unit,
) {
    SettingToggle("启用分区", part.enabled, writable,
        help = "关闭仅移除这个起点区域的手势。其他分区不挪动，重新开启时恢复原动作和颜色。") { enabled ->
        change { it.copy(enabled = enabled) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("反馈颜色", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IconButton(onClick = onColor, enabled = writable, modifier = Modifier.semantics { contentDescription = "编辑反馈颜色" }) {
            Box(Modifier.size(22.dp).background(Color(part.color), CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        }
        SettingHelp("反馈颜色", "颜色用于在地图定位分区，以及滑动时的瞬态形状。不会常驻显示在桌面或键盘边缘。")
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("主动作 · ${part.primary.label}")
            Text("次动作 · ${part.secondary.label}", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onActions, enabled = writable) { Icon(Icons.Outlined.Edit, contentDescription = "编辑主动作与次动作") }
        SettingHelp("动作绑定", "松手时才结算。滑动足够长时用次动作替代主动作，不会接连执行两个。轻推只执行主动作，但保留次动作的设置。")
    }
    SectionTitle("触发方式")
    Column(Modifier.selectableGroup()) {
        ChoiceRow("滑动", part.triggerMode == TriggerMode.SWIPE, writable,
            "从这条边${inwardLabel(edge)}滑动。超过短滑门槛后可执行主动作；滑得更远、达到长滑门槛时可执行次动作。") {
            change { it.copy(triggerMode = TriggerMode.SWIPE) }
        }
        ChoiceRow("轻推", part.triggerMode == TriggerMode.TOUCH, writable,
            "移动超过设备的触摸阈值后，松手即可执行主动作，不必达到短滑距离。可以选择方向；静止点按不是手势。") {
            change { it.copy(triggerMode = TriggerMode.TOUCH) }
        }
    }
    if (part.triggerMode == TriggerMode.TOUCH) {
        SectionTitle("轻推方向")
        Column(Modifier.selectableGroup()) {
            TouchDirection.entries.forEach { direction ->
                val recommended = direction == TouchDirection.recommended
                val label = when (direction) {
                    TouchDirection.INWARD -> "仅向内"
                    TouchDirection.ANY_DIRECTION -> "任意方向（兼容旧版）"
                }
                val explanation = when (direction) {
                    TouchDirection.INWARD -> "此边需${inwardLabel(edge)}推，且向内位移大于沿边位移。降低靠边滚动或斜拖误触发的可能。"
                    TouchDirection.ANY_DIRECTION -> "沿边、斜向或外向移动超过阈值也会在松手时执行主动作；靠边滚动更容易误触。换回仅向内不会清除其他设置。"
                }
                val summary = when {
                    !recommended -> null
                    part.touchDirectionOverride == null -> "使用推荐值"
                    else -> "推荐方式"
                }
                ChoiceRow(label, part.touchDirection == direction, writable, explanation, summary) {
                    change { it.copy(touchDirectionOverride = direction) }
                }
            }
        }
        if (part.touchDirectionOverride != null) TextButton(enabled = writable, onClick = {
            change { it.copy(touchDirectionOverride = null) }
        }) { Text("恢复推荐方向") }
    }
    val distanceEnabled = part.triggerMode == TriggerMode.SWIPE && part.secondary != ActionNode.NoAction
    SectionTitle("长滑距离 · ${part.secondaryDistancePx.roundToInt()} px",
        "滑动达到这个距离，松手时用次动作代替主动作。这里是阻尼后的像素；默认阻尼为 2，120 px 对应 240 个实际像素的向内移动。")
    Slider(value = part.secondaryDistancePx.coerceIn(PartitionConfig.SECONDARY_DISTANCE_RANGE),
        valueRange = PartitionConfig.SECONDARY_DISTANCE_RANGE, steps = 168,
        enabled = writable && distanceEnabled, modifier = Modifier.semantics { contentDescription = "长滑距离，阻尼后像素" },
        onValueChange = { value -> change { it.copy(secondaryDistancePx = value.roundToInt().toFloat()) } })
    if (!distanceEnabled) Text(if (part.triggerMode == TriggerMode.TOUCH) "轻推不使用长滑距离" else "绑定次动作后可调",
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun ChoiceRow(label: String, selected: Boolean, enabled: Boolean, help: String, summary: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min = 48.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RadioButton(selected = selected, onClick = null, enabled = enabled)
            Column(Modifier.weight(1f)) {
                Text(label)
                if (summary != null) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SettingHelp(label, help)
    }
}
