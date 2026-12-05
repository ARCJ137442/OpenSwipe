package com.openswipe.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openswipe.diag.Diag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun DiagDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(Diag.report(context)) }
    var autoRefresh by rememberSaveable { mutableStateOf(true) }
    var fileLines by remember { mutableIntStateOf(0) }
    var fileBytes by remember { mutableLongStateOf(0L) }
    val scroll = rememberScrollState()

    LaunchedEffect(autoRefresh) {
        while (true) {
            text = Diag.report(context)
            fileBytes = Diag.fileBytes()
            fileLines = withContext(Dispatchers.IO) { Diag.fileLineCount() }
            if (!autoRefresh) break
            delay(1000)
        }
    }
    LaunchedEffect(text, autoRefresh) {
        if (autoRefresh) {
            // Let the new text be measured before scrolling to the end.
            kotlinx.coroutines.yield()
            scroll.scrollTo(scroll.maxValue)
        }
    }

    fun copy(payload: String, label: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, payload))
        Toast.makeText(context, "已复制${label}", Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("运行日志") },
        text = {
            Column {
                Text("内存 ${Diag.memoryLineCount()} 行 · 文件 ${fileLines} 行 / ${fileBytes / 1024} KB",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("只含诊断信息，不含输入内容。自动刷新每秒一次；关闭后可自由滚动阅读。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row {
                    Text("自动刷新", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = autoRefresh, onCheckedChange = { autoRefresh = it },
                        modifier = Modifier.height(28.dp))
                }
                SelectionContainer {
                    Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(scroll)) {
                        Text(text, fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { copy(text, "运行日志") }) { Text("复制界面") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    val tail = Diag.fileTail(2000)
                    copy(tail.ifBlank { "（日志文件为空）" }, "最近 2000 行")
                }) { Text("复制文件尾") }
                TextButton(onClick = {
                    Diag.clear()
                    text = Diag.report(context)
                    fileBytes = 0
                    fileLines = 0
                }) { Text("清空") }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        },
    )
}
