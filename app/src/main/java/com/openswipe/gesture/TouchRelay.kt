package com.openswipe.gesture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.View
import android.view.ViewConfiguration
import com.openswipe.diag.Diag
import com.openswipe.model.GestureDefaults

/** Injects one non-gesture touch after the sensor windows have yielded to the windows below. */
internal class TouchRelay(private val service: AccessibilityService, setSensorsTouchable: (Boolean) -> Boolean) {
    private val queue = TouchReplayQueue(setSensorsTouchable)
    private val handler = Handler(Looper.getMainLooper())

    val isBusy: Boolean get() = queue.isBusy

    fun replay(source: View, touch: TouchReplay) {
        val id = queue.offer(afterLayoutFrame = { task ->
            if (!source.isAttachedToWindow) {
                Diag.w("Replay", "source detached; not injecting")
                false
            } else {
                // Do not tie the queued task to a View that may be removed before the frame.
                // Two frames: updateViewLayout is a server-side transaction; one client
                // frame can still leave the sensor touchable and swallow our injected
                // DOWN (observed as IGNORED replayBusy on MIUI).
                Choreographer.getInstance().postFrameCallback {
                    Choreographer.getInstance().postFrameCallback { handler.post(task) }
                }
                true
            }
        }, dispatch = { onResult -> inject(touch, onResult) })
        if (id == 0L) {
            Diag.i("Replay", "skipped: another replay is busy or stopped")
        } else {
            handler.postDelayed({
                if (queue.abortIfCurrent(id)) Diag.w("Replay", "watchdog released id=$id")
            }, 5000L)
        }
    }

    fun cancelPending() = queue.cancelPending()
    fun forceReset() = queue.forceFinishActive()
    fun stop() = queue.stop()

    private fun inject(touch: TouchReplay, onResult: () -> Unit): Boolean = try {
        val duration = when (touch) {
            is TouchReplay.Tap -> GestureDefaults.REPLAY_TAP_DURATION_MS
            is TouchReplay.Trail -> touch.durationMs
        }.coerceIn(1L, GestureDescription.getMaxGestureDuration())
        val what = when (touch) {
            is TouchReplay.Tap -> "tap (${touch.point.x.toInt()},${touch.point.y.toInt()})"
            is TouchReplay.Trail -> "trail ${touch.points.size}pt"
        }
        Diag.i("Replay", "inject $what duration=${duration}ms")
        val path = Path().apply {
            // StrokeDescription rejects negative coordinates; an outward drag can leave the display.
            when (touch) {
                is TouchReplay.Tap -> moveTo(touch.point.x.coerceAtLeast(0f), touch.point.y.coerceAtLeast(0f))
                is TouchReplay.Trail -> {
                    val start = touch.points.first()
                    moveTo(start.x.coerceAtLeast(0f), start.y.coerceAtLeast(0f))
                    for (point in touch.points.drop(1)) lineTo(point.x.coerceAtLeast(0f), point.y.coerceAtLeast(0f))
                }
            }
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, duration))
            .build()
        service.dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription) {
                Diag.i("Replay", "completed")
                onResult()
            }
            override fun onCancelled(gestureDescription: GestureDescription) {
                Diag.w("Replay", "cancelled by Android")
                onResult()
            }
        }, handler).also { accepted ->
            if (accepted) Diag.i("Replay", "dispatch accepted") else Diag.w("Replay", "dispatch rejected")
        }
    } catch (e: RuntimeException) {
        Diag.e("Replay", "could not dispatch", e)
        false
    }
}
