package com.openswipe.model

import java.net.URI

enum class HttpMethod {
    GET, POST, PUT, PATCH, DELETE, HEAD;

    val supportsBody: Boolean get() = this == POST || this == PUT || this == PATCH
}

data class HttpHeader(val name: String, val value: String)

enum class NotificationImportance { LOW, DEFAULT, HIGH }

sealed interface ActionNode {
    val id: String
    val label: String
    val minApi: Int

    // ═══ 系统导航 ═══
    data object Back : ActionNode {
        override val id = "back"
        override val label = "返回"
        override val minApi = 16
    }
    data object Home : ActionNode {
        override val id = "home"
        override val label = "主页"
        override val minApi = 16
    }
    data object Recents : ActionNode {
        override val id = "recents"
        override val label = "最近任务"
        override val minApi = 16
    }
    data object SwitchLastApp : ActionNode {
        override val id = "switch_last_app"
        override val label = "切换上个应用"
        override val minApi = 24
    }

    // ═══ 系统控制 ═══
    data object LockScreen : ActionNode {
        override val id = "lock_screen"
        override val label = "锁屏"
        override val minApi = 28
    }
    data object Screenshot : ActionNode {
        override val id = "screenshot"
        override val label = "截屏"
        override val minApi = 28
    }
    data object SplitScreen : ActionNode {
        override val id = "split_screen"
        override val label = "分屏"
        override val minApi = 24
    }
    data object PowerMenu : ActionNode {
        override val id = "power_menu"
        override val label = "电源菜单"
        override val minApi = 21
    }

    data object Setting : ActionNode {
        override val id = "settings"
        override val label = "系统设置"
        override val minApi = 16
    }
    data object Browser : ActionNode {
        override val id = "browser"
        override val label = "浏览器"
        override val minApi = 16
    }
    data object PowerSummary : ActionNode {
        override val id = "power_summary"
        override val label = "电量使用"
        override val minApi = 16
    }
    data object VoiceCommand : ActionNode {
        override val id = "voice_command"
        override val label = "语音指令"
        override val minApi = 16
    }
    data object Dialer : ActionNode {
        override val id = "dialer"
        override val label = "拨号"
        override val minApi = 16
    }
    data object DateTimeSettings : ActionNode {
        override val id = "date_time_settings"
        override val label = "日期与时间设置"
        override val minApi = 16
    }

    // ═══ 面板 ═══
    data object NotificationPanel : ActionNode {
        override val id = "notification_panel"
        override val label = "通知栏"
        override val minApi = 16
    }
    data object QuickSettings : ActionNode {
        override val id = "quick_settings"
        override val label = "快速设置"
        override val minApi = 17
    }

    // ═══ 媒体控制 ═══
    data object MediaPlayPause : ActionNode {
        override val id = "media_play_pause"
        override val label = "播放/暂停"
        override val minApi = 16
    }
    data object MediaNext : ActionNode {
        override val id = "media_next"
        override val label = "下一曲"
        override val minApi = 16
    }
    data object MediaPrevious : ActionNode {
        override val id = "media_previous"
        override val label = "上一曲"
        override val minApi = 16
    }
    data object VolumeUp : ActionNode {
        override val id = "volume_up"
        override val label = "音量+"
        override val minApi = 16
    }
    data object VolumeDown : ActionNode {
        override val id = "volume_down"
        override val label = "音量-"
        override val minApi = 16
    }

    // ═══ 硬件 ═══
    data object ToggleFlashlight : ActionNode {
        override val id = "toggle_flashlight"
        override val label = "开关闪光灯"
        override val minApi = 23
    }

    // ═══ 应用启动 ═══
    data class LaunchApp(
        val packageName: String,
        val appName: String
    ) : ActionNode {
        override val id = "launch_app:$packageName"
        override val label = appName
        override val minApi = 16
    }

    /** A user-defined HTTP request. The URL is the only endpoint ever contacted. */
    data class HttpAction(
        val method: HttpMethod = HttpMethod.GET,
        val url: String,
        val headers: List<HttpHeader> = emptyList(),
        val body: String = "",
        val timeoutMs: Int = ActionDefaults.HTTP_TIMEOUT_MS,
        val followRedirects: Boolean = true,
    ) : ActionNode {
        override val id get() = "custom_http"
        override val label: String get() {
            val host = runCatching { URI(url.trim()).host }.getOrNull()
            return "HTTP ${method.name} ${host ?: url.trim().take(32).ifBlank { "（未配置）" }}"
        }
        override val minApi = 16
    }

    /** A user-defined local notification. */
    data class Notify(
        val title: String = ActionDefaults.NOTIFY_TITLE,
        val text: String = ActionDefaults.NOTIFY_TEXT,
        val importance: NotificationImportance = NotificationImportance.DEFAULT,
        val silent: Boolean = false,
    ) : ActionNode {
        override val id get() = "custom_notify"
        override val label: String get() = "通知：${title.trim().ifBlank { "未命名" }}"
        override val minApi = 16
    }

    // ═══ 空操作 ═══
    data object NoAction : ActionNode {
        override val id = "no_action"
        override val label = "无操作"
        override val minApi = 16
    }

    fun unavailableReason(api: Int): String? = when {
        api < minApi -> "需要 Android API $minApi 或更高版本"
        this == ToggleFlashlight -> "当前版本不支持闪光灯"
        else -> null
    }

    companion object {
        val allFixed: List<ActionNode> by lazy {
            listOf(
                Back, Home, Recents, SwitchLastApp,
                LockScreen, Screenshot, SplitScreen, PowerMenu,
                Setting, Browser, PowerSummary, VoiceCommand, Dialer, DateTimeSettings,
                NotificationPanel, QuickSettings,
                MediaPlayPause, MediaNext, MediaPrevious, VolumeUp, VolumeDown,
                ToggleFlashlight,
                NoAction,
            )
        }

        /** Keep the function overload for source compatibility. */
        fun allFixed(): List<ActionNode> = allFixed

        private val fixedById: Map<String, ActionNode> by lazy {
            allFixed.associateBy { it.id }
        }

        fun fromId(id: String): ActionNode? {
            if (id.startsWith("launch_app:")) {
                val pkg = id.removePrefix("launch_app:")
                return LaunchApp(pkg, pkg)
            }
            return fixedById[id]
        }
    }
}

fun ActionNode.HttpAction.validationError(): String? {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return "请填写 URL"
    val uri = runCatching { URI(trimmed) }.getOrElse { return "URL 格式无效" }
    val scheme = uri.scheme?.lowercase() ?: return "URL 需要 http:// 或 https://"
    if (scheme != "http" && scheme != "https") return "仅支持 http 或 https"
    if (uri.host.isNullOrBlank()) return "URL 缺少主机名"
    if (timeoutMs !in ActionDefaults.HTTP_TIMEOUT_RANGE) return "超时需在 1000–30000 ms"
    if (body.length > ActionDefaults.HTTP_BODY_MAX_CHARS) return "请求体超过 64 KB 上限"
    for (header in headers) {
        if (header.name.isBlank()) return "请求头名称不能为空"
        if (header.name.any { it == '\r' || it == '\n' }) return "请求头名称不能换行"
        if (header.value.any { it == '\r' || it == '\n' }) return "请求头值不能换行"
    }
    return null
}

fun ActionNode.HttpAction.normalized(): ActionNode.HttpAction = copy(
    url = url.trim(),
    headers = headers.map { HttpHeader(it.name.trim(), it.value.trim()) }.filter { it.name.isNotEmpty() },
    body = body.take(ActionDefaults.HTTP_BODY_MAX_CHARS),
    timeoutMs = timeoutMs.coerceIn(ActionDefaults.HTTP_TIMEOUT_RANGE),
)

fun ActionNode.Notify.validationError(): String? = when {
    title.trim().isEmpty() -> "请填写通知标题"
    title.length > ActionDefaults.NOTIFY_TITLE_MAX -> "标题超过 ${ActionDefaults.NOTIFY_TITLE_MAX} 字"
    text.length > ActionDefaults.NOTIFY_TEXT_MAX -> "正文超过 ${ActionDefaults.NOTIFY_TEXT_MAX} 字"
    else -> null
}

fun ActionNode.Notify.normalized(): ActionNode.Notify = copy(
    title = title.trim().take(ActionDefaults.NOTIFY_TITLE_MAX),
    text = text.take(ActionDefaults.NOTIFY_TEXT_MAX),
)
