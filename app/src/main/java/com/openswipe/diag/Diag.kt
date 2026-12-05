package com.openswipe.diag

import android.content.Context
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Small, in-app runtime log for field diagnosis. Entries stay on the device:
 * a bounded ring for copying from the UI, mirrored to filesDir/diag.log.
 * Never log user input, app content or window titles here.
 */
object Diag {
    private const val TAG = "OpenSwipe"
    private const val MAX_LINES = 2000
    private const val MAX_FILE_BYTES = 2 * 1024 * 1024L

    private val lock = Any()
    private val lines = ArrayDeque<String>()
    private val notes = LinkedHashMap<String, String>()
    private val stamp = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
    private val io = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "openswipe-diag").apply { isDaemon = true }
    }

    @Volatile private var file: File? = null
    @Volatile private var appVersion: String = "?"
    private var appends = 0

    fun init(context: Context) {
        appVersion = try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            "${info.versionName} (${info.versionCode})"
        } catch (_: PackageManager.NameNotFoundException) {
            "?"
        }
        val target = File(context.filesDir, "diag.log")
        if (target.length() > MAX_FILE_BYTES) target.delete()
        file = target
        i("App", "start v$appVersion android=${Build.VERSION.RELEASE} api=${Build.VERSION.SDK_INT}")
    }

    fun i(area: String, message: String) = log(area, message)

    fun w(area: String, message: String) = log(area, "WARN $message")

    fun e(area: String, message: String, error: Throwable? = null) {
        val detail = error?.let {
            ": ${it.javaClass.simpleName}: ${it.message}\n" + it.stackTraceToString()
        } ?: ""
        log(area, "ERROR $message$detail")
    }

    fun note(key: String, value: String) {
        synchronized(lock) { notes[key] = value }
    }

    fun log(area: String, message: String) {
        val line = "${now()} [${Thread.currentThread().name}] $area: $message"
        synchronized(lock) {
            if (lines.size >= MAX_LINES) lines.removeFirst()
            lines.addLast(line)
        }
        Log.println(Log.INFO, TAG, line)
        write(line)
    }

    private fun now(): String = synchronized(lock) { stamp.format(Date()) }

    private fun write(line: String) {
        val target = file ?: return
        io.execute {
            try {
                if (target.length() > MAX_FILE_BYTES) {
                    val previous = File(target.parentFile, "diag.log.1")
                    previous.delete()
                    target.renameTo(previous)
                    target.createNewFile()
                }
                target.appendText(line + "\n")
                if (++appends % 400 == 0 && target.length() > MAX_FILE_BYTES) {
                    val keep = synchronized(lock) { lines.joinToString("\n") }
                    target.writeText("=== trimmed ===\n$keep\n")
                }
            } catch (_: Exception) {
            }
        }
    }

    /** Synchronous append for crash reporting; the executor may never get to run. */
    fun flushBlocking() {
        val target = file ?: return
        val snapshot = synchronized(lock) { lines.joinToString("\n") }
        try {
            target.appendText(snapshot + "\n")
        } catch (_: Exception) {
        }
    }

    fun clear() {
        synchronized(lock) { lines.clear() }
        file?.let { target ->
            io.execute {
                try {
                    target.delete()
                    File(target.parentFile, "diag.log.1").delete()
                } catch (_: Exception) {
                }
            }
        }
        i("Diag", "log cleared")
    }

    fun dump(): String = synchronized(lock) { lines.joinToString("\n") }

    fun memoryLineCount(): Int = synchronized(lock) { lines.size }

    fun fileBytes(): Long = file?.length() ?: 0L

    fun filePath(): String? = file?.absolutePath

    /** Blocking; call from an IO dispatcher. */
    fun fileLineCount(): Int {
        val target = file ?: return 0
        return runCatching { target.useLines { it.count() } }.getOrDefault(0)
    }

    /** Blocking; call from an IO dispatcher. Returns the newest [maxLines] lines. */
    fun fileTail(maxLines: Int): String {
        val target = file ?: return ""
        return runCatching {
            val all = target.readLines()
            all.takeLast(maxLines.coerceAtLeast(1)).joinToString("\n")
        }.getOrDefault("")
    }

    fun report(context: Context): String {
        val metrics = context.resources.displayMetrics
        val config = synchronized(lock) { notes.toMap() }
        val logText = dump()
        return buildString {
            appendLine("=== OpenSwipe 诊断 ===")
            appendLine("生成时间: ${now()}")
            appendLine("应用: $appVersion  包名: ${context.packageName}")
            appendLine("系统: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("屏幕: ${metrics.widthPixels}x${metrics.heightPixels} @${metrics.densityDpi}dpi density=${String.format(Locale.US, "%.2f", metrics.density)}")
            appendLine("其他无障碍服务: ${otherAccessibility(context)}")
            appendLine("日志: 内存 ${memoryLineCount()} 行; 文件 ${fileBytes() / 1024} KB ${filePath() ?: ""}")
            config.forEach { (key, value) -> appendLine("$key: $value") }
            appendLine("--- 运行日志（最近 ${logText.lines().size} 行）---")
            appendLine(logText)
            appendLine("=== 结束 ===")
        }
    }

    private fun otherAccessibility(context: Context): String {
        val manager = context.getSystemService(AccessibilityManager::class.java) ?: return "unknown"
        val packages = manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
            .filter { it != context.packageName }
            .distinct()
            .sorted()
        return if (packages.isEmpty()) "none" else packages.joinToString()
    }
}
