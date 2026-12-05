package com.openswipe.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.openswipe.OpenSwipeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GestureNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val enabled = when (intent.action) {
            KeepAliveService.ENABLE -> true
            KeepAliveService.PAUSE -> false
            else -> return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                (context.applicationContext as OpenSwipeApp).updateServiceEnabled(enabled)
            } catch (_: java.io.IOException) {
                // Persistence failed. Keep the notification in its last committed state.
            } finally {
                pending.finish()
            }
        }
    }
}
