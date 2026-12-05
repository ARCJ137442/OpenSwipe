package com.openswipe.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.openswipe.model.ActionDefaults
import com.openswipe.model.ActionNode
import com.openswipe.model.HttpHeader
import com.openswipe.model.HttpMethod
import com.openswipe.model.NotificationImportance
import com.openswipe.model.normalized
import com.openswipe.model.validationError

internal enum class CustomActionKind { HTTP, NOTIFY }

private data class HeaderParse(val headers: List<HttpHeader>, val error: String?)

private fun parseHeaders(raw: String): HeaderParse {
    val headers = mutableListOf<HttpHeader>()
    raw.lineSequence().forEachIndexed { index, line ->
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return@forEachIndexed
        val colon = trimmed.indexOf(':')
        if (colon <= 0) return HeaderParse(emptyList(), "第 ${index + 1} 行需要 Name: Value")
        val name = trimmed.substring(0, colon).trim()
        val value = trimmed.substring(colon + 1).trim()
        headers += HttpHeader(name, value)
    }
    return HeaderParse(headers, null)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun CustomActionDialog(
    start: CustomActionKind,
    initial: ActionNode?,
    onDismiss: () -> Unit,
    onSave: (ActionNode) -> Unit,
) {
    var kind by remember { mutableStateOf(start) }
    val initialHttp = initial as? ActionNode.HttpAction
    val initialNotify = initial as? ActionNode.Notify

    var method by remember { mutableStateOf(initialHttp?.method ?: HttpMethod.GET) }
    var url by remember { mutableStateOf(initialHttp?.url ?: "") }
    var headersText by remember {
        mutableStateOf(initialHttp?.headers?.joinToString("\n") { "${it.name}: ${it.value}" } ?: "")
    }
    var body by remember { mutableStateOf(initialHttp?.body ?: "") }
    var timeoutText by remember { mutableStateOf((initialHttp?.timeoutMs ?: ActionDefaults.HTTP_TIMEOUT_MS).toString()) }
    var followRedirects by remember { mutableStateOf(initialHttp?.followRedirects ?: true) }

    var title by remember { mutableStateOf(initialNotify?.title ?: ActionDefaults.NOTIFY_TITLE) }
    var text by remember { mutableStateOf(initialNotify?.text ?: ActionDefaults.NOTIFY_TEXT) }
    var importance by remember { mutableStateOf(initialNotify?.importance ?: NotificationImportance.DEFAULT) }
    var silent by remember { mutableStateOf(initialNotify?.silent ?: false) }

    val headerParse = remember(headersText) { parseHeaders(headersText) }
    val timeout = timeoutText.toIntOrNull()
    val httpCandidate = ActionNode.HttpAction(
        method = method,
        url = url,
        headers = headerParse.headers,
        body = body,
        timeoutMs = timeout ?: -1,
        followRedirects = followRedirects,
    )
    val notifyCandidate = ActionNode.Notify(title, text, importance, silent)
    val httpError = headerParse.error
        ?: if (timeout == null) "超时必须是整数毫秒" else null
        ?: httpCandidate.validationError()
    val notifyError = notifyCandidate.validationError()
    val error = if (kind == CustomActionKind.HTTP) httpError else notifyError

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义动作") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = kind == CustomActionKind.HTTP,
                        onClick = { kind = CustomActionKind.HTTP },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) { Text("HTTP 请求") }
                    SegmentedButton(
                        selected = kind == CustomActionKind.NOTIFY,
                        onClick = { kind = CustomActionKind.NOTIFY },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) { Text("发送通知") }
                }

                if (kind == CustomActionKind.HTTP) {
                    Text("只支持 http/https；请求由本机直接发出，只有这个 URL 会收到数据。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = url, onValueChange = { url = it },
                            label = { Text("URL") }, singleLine = true,
                            placeholder = { Text("https://example.com/hook") },
                            modifier = Modifier.weight(1f),
                        )
                        SettingHelp("URL", "目标地址。支持 http 与 https；不会自动附加任何路径、参数或遥测数据。")
                    }
                    Text("方法", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HttpMethod.entries.forEach { option ->
                            FilterChip(selected = method == option, onClick = { method = option }, label = { Text(option.name) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = headersText, onValueChange = { headersText = it },
                            label = { Text("请求头（每行 Name: Value）") },
                            placeholder = { Text("Authorization: Bearer …") },
                            minLines = 2, modifier = Modifier.weight(1f),
                        )
                        SettingHelp("请求头", "可选的 HTTP 头，一行一个。内容保存在应用私有配置中；请勿在共享设备上存放长期密钥。")
                    }
                    OutlinedTextField(
                        value = body, onValueChange = { body = it },
                        label = { Text("请求体") }, enabled = method.supportsBody,
                        placeholder = { Text(if (method.supportsBody) "{\"event\":\"swipe\"}" else "此方法不带请求体") },
                        minLines = 3, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = timeoutText, onValueChange = { timeoutText = it.filter(Char::isDigit) },
                            label = { Text("超时（ms）") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        SettingHelp("超时", "连接与读取各自的上限，默认 ${ActionDefaults.HTTP_TIMEOUT_MS} ms，允许 ${ActionDefaults.HTTP_TIMEOUT_MIN_MS}–${ActionDefaults.HTTP_TIMEOUT_MAX_MS} ms。不做自动重试。")
                    }
                    SettingToggle("跟随重定向", followRedirects,
                        help = "开启时最多按系统默认跟随重定向；关闭时 3xx 也按响应码返回。") {
                        followRedirects = it
                    }
                } else {
                    OutlinedTextField(
                        value = title, onValueChange = { title = it },
                        label = { Text("通知标题") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = text, onValueChange = { text = it },
                        label = { Text("通知正文") }, minLines = 3, modifier = Modifier.fillMaxWidth(),
                    )
                    Text("重要性", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NotificationImportance.entries.forEach { option ->
                            FilterChip(selected = importance == option, onClick = { importance = option },
                                label = { Text(option.name) })
                        }
                    }
                    SettingToggle("静音", silent, help = "只关闭该通知的声音与振动；重要性仍由系统通知渠道决定。") {
                        silent = it
                    }
                    Text("通知权限在系统设置中控制；Android 13+ 未授权时动作会返回失败并写入日志。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (error != null) Text(error, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(enabled = error == null, onClick = {
                onSave(if (kind == CustomActionKind.HTTP) httpCandidate.normalized() else notifyCandidate.normalized())
            }) { Text("保存动作") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
