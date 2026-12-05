package com.openswipe.action

import android.content.ActivityNotFoundException
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.provider.Settings
import android.speech.RecognizerIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent
import android.view.ViewConfiguration
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.openswipe.ui.MainActivity
import com.openswipe.R
import com.openswipe.diag.Diag
import com.openswipe.model.ActionNode
import com.openswipe.model.ActionDefaults
import com.openswipe.model.NotificationImportance
import com.openswipe.model.normalized
import com.openswipe.model.validationError
import com.openswipe.service.GestureAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

interface ActionDispatcher {
    @Deprecated("Use dispatch(ActionNode) instead", replaceWith = ReplaceWith("dispatch(actionNode)"))
    suspend fun dispatch(action: ActionType): ActionResult
    suspend fun dispatch(action: ActionNode): ActionResult
}

sealed class ActionResult {
    data object Success : ActionResult()
    data class Failed(val reason: String) : ActionResult()
    data class RequiresMinApi(val api: Int) : ActionResult()
}

class ActionDispatcherImpl(
    private val service: GestureAccessibilityService,
) : ActionDispatcher {

    private val audioManager by lazy {
        service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    override suspend fun dispatch(action: ActionNode): ActionResult = when (action) {
        is ActionNode.NoAction -> ActionResult.Success
        is ActionNode.Back -> globalAction(GLOBAL_ACTION_BACK)
        is ActionNode.Home -> globalAction(GLOBAL_ACTION_HOME)
        is ActionNode.Recents -> globalAction(GLOBAL_ACTION_RECENTS)
        is ActionNode.SwitchLastApp -> switchLastApp()
        is ActionNode.SplitScreen -> requireApi(24) { globalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN) }
        is ActionNode.PowerMenu -> globalAction(GLOBAL_ACTION_POWER_DIALOG)
        is ActionNode.LockScreen -> requireApi(28) { globalAction(GLOBAL_ACTION_LOCK_SCREEN) }
        is ActionNode.Screenshot -> requireApi(28) { globalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) }
        is ActionNode.NotificationPanel -> globalAction(4)
        is ActionNode.QuickSettings -> globalAction(5)
        is ActionNode.MediaPlayPause -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        is ActionNode.MediaPrevious -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        is ActionNode.MediaNext -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        is ActionNode.VolumeUp -> {
            audioManager.adjustVolume(AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            ActionResult.Success
        }
        is ActionNode.VolumeDown -> {
            audioManager.adjustVolume(AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            ActionResult.Success
        }
        is ActionNode.ToggleFlashlight -> ActionResult.Failed("Not implemented yet")
        is ActionNode.Setting -> start { Intent(Settings.ACTION_SETTINGS) }
        is ActionNode.DateTimeSettings -> start { Intent(Settings.ACTION_DATE_SETTINGS) }
        is ActionNode.PowerSummary -> start { Intent("android.intent.action.POWER_USAGE_SUMMARY") }
        is ActionNode.Browser -> start {
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
        }
        is ActionNode.Dialer -> start { Intent(Intent.ACTION_DIAL) }
        is ActionNode.VoiceCommand -> voiceCommand()
        is ActionNode.LaunchApp -> launchApp(action.packageName)
        is ActionNode.HttpAction -> http(action)
        is ActionNode.Notify -> notify(action)
    }

    @Deprecated("Use dispatch(ActionNode) instead")
    override suspend fun dispatch(action: ActionType): ActionResult = when (action) {
        is ActionType.None -> ActionResult.Success

        is ActionType.Navigation.Back -> globalAction(GLOBAL_ACTION_BACK)
        is ActionType.Navigation.Home -> globalAction(GLOBAL_ACTION_HOME)
        is ActionType.Navigation.Recents -> globalAction(GLOBAL_ACTION_RECENTS)
        is ActionType.Navigation.SwitchLastApp -> switchLastApp()
        is ActionType.Navigation.SplitScreen -> requireApi(24) {
            globalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
        }
        is ActionType.Navigation.PowerDialog -> globalAction(GLOBAL_ACTION_POWER_DIALOG)
        is ActionType.Navigation.LockScreen -> requireApi(28) {
            globalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
        is ActionType.Navigation.TakeScreenshot -> requireApi(28) {
            globalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        }
        is ActionType.Navigation.Notifications -> globalAction(4)
        is ActionType.Navigation.QuickSettings -> globalAction(5)

        is ActionType.Media.PlayPause -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        is ActionType.Media.Previous -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        is ActionType.Media.Next -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        is ActionType.Media.VolumeUp -> {
            audioManager.adjustVolume(AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            ActionResult.Success
        }
        is ActionType.Media.VolumeDown -> {
            audioManager.adjustVolume(AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            ActionResult.Success
        }
        is ActionType.Media.ToggleMute -> {
            audioManager.adjustVolume(AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
            ActionResult.Success
        }

        is ActionType.LaunchApp -> launchApp(action.packageName)

        is ActionType.ToggleFlashlight -> ActionResult.Failed("Not implemented yet")
        is ActionType.SwitchInputMethod -> ActionResult.Failed("Not implemented yet")
    }

    private fun globalAction(id: Int): ActionResult {
        return if (service.doPerformGlobalAction(id)) ActionResult.Success
        else ActionResult.Failed("performGlobalAction($id) returned false")
    }

    private inline fun requireApi(api: Int, block: () -> ActionResult): ActionResult {
        return if (Build.VERSION.SDK_INT >= api) block()
        else ActionResult.RequiresMinApi(api)
    }

    private fun mediaKey(keyCode: Int): ActionResult {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return ActionResult.Success
    }

    private suspend fun switchLastApp(): ActionResult {
        return requireApi(24) {
            service.doPerformGlobalAction(GLOBAL_ACTION_RECENTS)
            delay(ViewConfiguration.getDoubleTapTimeout().toLong())
            globalAction(GLOBAL_ACTION_RECENTS)
        }
    }

    private fun launchApp(pkg: String): ActionResult = start {
        service.packageManager.getLaunchIntentForPackage(pkg)
    }

    private fun voiceCommand(): ActionResult {
        for (action in listOf(Intent.ACTION_ASSIST, RecognizerIntent.ACTION_WEB_SEARCH, Settings.ACTION_VOICE_INPUT_SETTINGS)) {
            val result = start { Intent(action) }
            if (result == ActionResult.Success) return result
        }
        return ActionResult.Failed("没有可用的语音指令或语音输入设置")
    }

    private suspend fun http(action: ActionNode.HttpAction): ActionResult {
        action.validationError()?.let { return ActionResult.Failed(it) }
        val normalized = action.normalized()
        val uri = URI(normalized.url)
        return withContext(Dispatchers.IO) {
            val connection = try {
                (uri.toURL().openConnection() as HttpURLConnection).apply { useCaches = false }
            } catch (error: Exception) {
                Diag.w("Action", "HTTP URL could not be opened: ${error.javaClass.simpleName}")
                return@withContext ActionResult.Failed("URL 无法打开")
            }
            try {
                connection.requestMethod = normalized.method.name
                connection.connectTimeout = normalized.timeoutMs
                connection.readTimeout = normalized.timeoutMs
                connection.instanceFollowRedirects = normalized.followRedirects
                normalized.headers.forEach { connection.setRequestProperty(it.name, it.value) }
                if (normalized.method.supportsBody && normalized.body.isNotEmpty()) {
                    connection.doOutput = true
                    if (connection.getRequestProperty("Content-Type") == null) {
                        connection.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                    }
                    connection.outputStream.use { it.write(normalized.body.toByteArray(Charsets.UTF_8)) }
                }
                val code = connection.responseCode
                // Drain a bounded amount so the socket can be reused; response content is never stored or logged.
                runCatching {
                    (if (code >= 400) connection.errorStream else connection.inputStream)?.use { input ->
                        val buffer = ByteArray(ActionDefaults.HTTP_RESPONSE_DRAIN_BYTES)
                        var total = 0
                        while (total < buffer.size) {
                            val read = input.read(buffer, total, buffer.size - total)
                            if (read <= 0) break
                            total += read
                        }
                    }
                }
                Diag.i("Action", "HTTP ${normalized.method.name} ${uri.host ?: "?"} -> $code")
                if (code in 200..399) ActionResult.Success else ActionResult.Failed("HTTP $code")
            } catch (error: IOException) {
                Diag.w("Action", "HTTP ${normalized.method.name} ${uri.host ?: "?"} failed: ${error.javaClass.simpleName}")
                ActionResult.Failed("网络错误：${error.javaClass.simpleName}")
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun notify(action: ActionNode.Notify): ActionResult {
        action.validationError()?.let { return ActionResult.Failed(it) }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(service, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return ActionResult.Failed("通知权限未开启")
        }
        val normalized = action.normalized()
        val manager = service.getSystemService(NotificationManager::class.java)
        val channelId = ActionDefaults.NOTIFY_CHANNEL_PREFIX + normalized.importance.name.lowercase()
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "OpenSwipe 自定义动作", importance(normalized.importance)).apply {
                description = "由手势触发的用户自定义通知"
            }
            manager.createNotificationChannel(channel)
        }
        val open = PendingIntent.getActivity(
            service,
            ActionDefaults.NOTIFY_REQUEST_CODE,
            Intent(service, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(service, channelId)
            .setSmallIcon(R.drawable.ic_gesture_24)
            .setContentTitle(normalized.title)
            .setContentText(normalized.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(normalized.text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setSilent(normalized.silent)
            .build()
        manager.notify(("${normalized.title}\n${normalized.text}").hashCode(), notification)
        Diag.i("Action", "notification posted (${normalized.importance.name}, silent=${normalized.silent})")
        return ActionResult.Success
    }

    private fun importance(value: NotificationImportance): Int = when (value) {
        NotificationImportance.LOW -> NotificationManager.IMPORTANCE_LOW
        NotificationImportance.DEFAULT -> NotificationManager.IMPORTANCE_DEFAULT
        NotificationImportance.HIGH -> NotificationManager.IMPORTANCE_HIGH
    }

    private inline fun start(intent: () -> Intent?): ActionResult {
        return try {
            val target = intent() ?: return ActionResult.Failed("找不到应用启动入口")
            service.startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ActionResult.Success
        } catch (e: ActivityNotFoundException) {
            ActionResult.Failed(e.message ?: "找不到可用应用")
        } catch (e: SecurityException) {
            ActionResult.Failed(e.message ?: "系统限制了此动作")
        } catch (e: RuntimeException) {
            ActionResult.Failed(e.message ?: "启动失败")
        }
    }

    companion object {
        const val GLOBAL_ACTION_BACK = 1
        const val GLOBAL_ACTION_HOME = 2
        const val GLOBAL_ACTION_RECENTS = 3
        const val GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN = 7
        const val GLOBAL_ACTION_POWER_DIALOG = 6
        const val GLOBAL_ACTION_LOCK_SCREEN = 8
        const val GLOBAL_ACTION_TAKE_SCREENSHOT = 9
    }
}
