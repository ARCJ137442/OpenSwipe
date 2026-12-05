package com.openswipe.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.openswipe.OpenSwipeApp
import com.openswipe.R
import com.openswipe.ui.MainActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class KeepAliveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val binder = Binder()

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        val app = application as OpenSwipeApp
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "手势服务", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
        })
        val initial = notification(this, app.gestureConfigFlow.value.serviceEnabled)
        if (Build.VERSION.SDK_INT < 34) startForeground(ID, initial)
        scope.launch {
            app.gestureConfigFlow.map { it.serviceEnabled }.distinctUntilChanged().collect {
                manager.notify(ID, notification(this@KeepAliveService, it))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(ID)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "openswipe_keepalive"
        private const val ID = 1001
        internal const val ENABLE = "com.openswipe.ENABLE_GESTURES"
        internal const val PAUSE = "com.openswipe.PAUSE_GESTURES"

        fun refreshNotification(context: Context) {
            if (GestureAccessibilityService.getInstance() == null) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL) == null) return
            val app = context.applicationContext as OpenSwipeApp
            manager.notify(ID, notification(context, app.gestureConfigFlow.value.serviceEnabled))
        }

        private fun notification(context: Context, enabled: Boolean): Notification {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            // Only opening the notification by hand starts settings; service recovery never sends this intent.
            val open = PendingIntent.getActivity(context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP), flags)
            val change = PendingIntent.getBroadcast(context, 1,
                Intent(context, GestureNotificationReceiver::class.java).setAction(if (enabled) PAUSE else ENABLE), flags)
            return NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_gesture_24)
                .setContentTitle("OpenSwipe 手势服务")
                .setContentText(if (enabled) "手势已开启" else "手势已暂停")
                .setContentIntent(open)
                .addAction(R.drawable.ic_gesture_24, if (enabled) "暂停手势" else "开启手势", change)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .build()
        }
    }
}

/** Android 14 requires a separate permission for a specialUse foreground service.
 * Bind to the system-managed accessibility service on these devices instead. */
class KeepAliveConnection : ServiceConnection {
    private var bound = false
    fun connect(context: Context) {
        if (bound) return
        val intent = Intent(context, KeepAliveService::class.java)
        if (Build.VERSION.SDK_INT >= 34) {
            bound = context.bindService(intent, this, Context.BIND_AUTO_CREATE)
        } else {
            runCatching { context.startForegroundService(intent) }
        }
    }
    fun disconnect(context: Context) {
        if (bound) {
            context.unbindService(this)
            bound = false
        }
    }
    override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
    override fun onServiceDisconnected(name: ComponentName?) = Unit
}
