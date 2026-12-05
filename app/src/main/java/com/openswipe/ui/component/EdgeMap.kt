package com.openswipe.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.openswipe.R
import com.openswipe.model.EdgeConfig
import com.openswipe.overlay.Edge
import com.openswipe.ui.util.edgeLabel
import com.openswipe.ui.util.partitionActions
import com.openswipe.ui.util.partitionNumber

@Composable
internal fun EdgeMap(edges: Map<Edge, EdgeConfig>, onPartition: (Edge, Int) -> Unit) {
    val left = edges.getValue(Edge.LEFT)
    val right = edges.getValue(Edge.RIGHT)
    val bottom = edges.getValue(Edge.BOTTOM)
    val layoutDirection = LocalLayoutDirection.current
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Compact tiles keep their touch size; exact action names stay available in the list and semantics.
        val compact = maxWidth < 304.dp || LocalDensity.current.fontScale >= 1.4f
        val rows = maxOf(left.partitions.size, right.partitions.size)
        val sideHeight = maxOf(170.dp, (rows * if (compact) 52 else 58).dp)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EdgeCaption(left, Modifier.weight(1f))
                    Spacer(Modifier.weight(0.86f))
                    EdgeCaption(right, Modifier.weight(1f))
                }
                Row(Modifier.height(sideHeight), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        left.partitions.indices.forEach { index ->
                            MapTile(left, index, compact, layoutDirection, Modifier.fillMaxWidth().weight(1f), onPartition)
                        }
                    }
                    Column(
                        Modifier.weight(0.86f).fillMaxHeight().clip(MaterialTheme.shapes.medium)
                            .background(colors.surfaceContainerLow).border(1.dp, colors.outlineVariant, MaterialTheme.shapes.medium),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(painterResource(R.drawable.ic_gesture_24), null, Modifier.size(32.dp), tint = colors.primary)
                        Text("屏幕", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center, modifier = Modifier.padding(4.dp))
                    }
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        right.partitions.indices.forEach { index ->
                            MapTile(right, index, compact, layoutDirection, Modifier.fillMaxWidth().weight(1f), onPartition)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().height(if (compact) 52.dp else 60.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    bottom.partitions.indices.forEach { index ->
                        MapTile(bottom, index, compact, layoutDirection, Modifier.fillMaxHeight().weight(1f), onPartition)
                    }
                }
                EdgeCaption(bottom, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun EdgeCaption(group: EdgeConfig, modifier: Modifier) {
    val state = if (group.enabled) "" else " · 已停用"
    Text(edgeLabel(group.edge) + state, modifier, style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MapTile(
    group: EdgeConfig,
    index: Int,
    compact: Boolean,
    textDirection: LayoutDirection,
    modifier: Modifier,
    onPartition: (Edge, Int) -> Unit,
) {
    val part = group.partitions[index]
    val active = group.enabled && part.enabled
    val number = partitionNumber(index)
    val actions = partitionActions(part)
    val label = if (active) actions else "已停用"
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    val description = "${edgeLabel(group.edge)}第 ${index + 1} 区，$label"
    Box(
        modifier.clip(shape).background(if (active) colors.surfaceContainerHigh else colors.surface)
            .border(1.dp, colors.outlineVariant, shape)
            .clickable(role = Role.Button, onClickLabel = "编辑分区") { onPartition(group.edge, index) },
    ) {
        val accent = if (active) Color(part.color) else colors.outlineVariant
        when (group.edge) {
            Edge.LEFT -> Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().width(4.dp).background(accent))
            Edge.RIGHT -> Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(4.dp).background(accent))
            Edge.BOTTOM -> Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp).background(accent))
        }
        CompositionLocalProvider(LocalLayoutDirection provides textDirection) {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 10.dp)
                    .clearAndSetSemantics { contentDescription = description },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!active) Icon(Icons.Outlined.Close, contentDescription = null, Modifier.size(12.dp), tint = colors.onSurfaceVariant)
                    Text(number, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace,
                        color = colors.onSurfaceVariant)
                }
                if (!compact) Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
