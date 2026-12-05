package com.openswipe.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.openswipe.OpenSwipeApp
import com.openswipe.gesture.GestureConfig
import com.openswipe.overlay.Edge
import com.openswipe.ui.component.EdgeMap
import com.openswipe.ui.component.Form
import com.openswipe.ui.component.SettingHelp
import com.openswipe.ui.util.edgeLabel
import com.openswipe.ui.util.partitionActions

@Composable
internal fun HomeScreen(
    app: OpenSwipeApp,
    config: GestureConfig,
    status: ServiceStatus,
    openPermissions: () -> Unit,
    openPartition: (Edge, Int) -> Unit,
) {
    var showPresets by rememberSaveable { mutableStateOf(false) }
    var showIndex by rememberSaveable { mutableStateOf(false) }
    Form {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("屏幕地图", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            SettingHelp("屏幕地图", "点选分区进入编辑。侧边从上往下编号，底边从左往右编号；每条边独立等分。这里的色带用于定位，不会常驻在系统屏幕上。")
        }
        EdgeMap(config.edges, openPartition)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { showIndex = !showIndex }, modifier = Modifier.semantics {
                stateDescription = if (showIndex) "已展开" else "未展开"
            }) { Text(if (showIndex) "收起分区索引" else "分区索引") }
            TextButton(onClick = { showPresets = true }, enabled = !config.configReadError) { Text("预设") }
        }
        if (showIndex) EdgeIndex(config, openPartition)
        ServiceStrip(app, config, status, openPermissions)
    }
    if (showPresets) PresetDialog(app, config.edges, onDismiss = { showPresets = false })
}

@Composable
private fun EdgeIndex(config: GestureConfig, openPartition: (Edge, Int) -> Unit) {
    Edge.entries.forEach { edge ->
        val group = config.edges.getValue(edge)
        Text(if (group.enabled) edgeLabel(edge) else "${edgeLabel(edge)} · 已停用",
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            group.partitions.forEachIndexed { index, part ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { openPartition(edge, index) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("${index + 1} 区", style = MaterialTheme.typography.labelLarge)
                    Text(partitionActions(part) + if (part.enabled) "" else " · 已停用", Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
