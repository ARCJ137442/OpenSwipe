package com.openswipe.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.openswipe.util.PermissionHelper

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        // On 34+ the system rebinds accessibility; its connection owns the keep-alive service.
        if (Build.VERSION.SDK_INT < 34 && PermissionHelper.isAccessibilityServiceEnabled(context)) {
            runCatching { context.startForegroundService(Intent(context, KeepAliveService::class.java)) }
        }
    }
}
