package com.example.kanjiunlock

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.core.content.ContextCompat

/**
 * Keeps a receiver registered for ACTION_USER_PRESENT (fired when the user unlocks the phone).
 * That broadcast can't be declared in the manifest on modern Android, so a foreground service
 * holds the registration for as long as the feature is enabled.
 */
class UnlockService : Service() {

    private var overlayAnchor: View? = null
    private var lastTrigger = 0L

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_USER_PRESENT -> trigger(context, "Unlock")
                Intent.ACTION_SCREEN_ON -> {
                    // Phones with no lock screen at all may never send USER_PRESENT.
                    val km = context.getSystemService(KeyguardManager::class.java)
                    if (!km.isKeyguardLocked && !km.isDeviceSecure) {
                        trigger(context, "Screen on (no lock screen)")
                    }
                }
                Intent.ACTION_SCREEN_OFF -> OverlayPrompt.dismiss()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        running = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureOverlayAnchor()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        runCatching { unregisterReceiver(receiver) }
        removeOverlayAnchor()
        OverlayPrompt.dismiss()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun trigger(context: Context, why: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTrigger < 5_000) return // unlock + screen-on often arrive together
        lastTrigger = now

        val shown = runCatching { OverlayPrompt.show(context) }.getOrDefault(false)
        if (shown) {
            Prefs.setLastEvent(context, "$why: prompt shown")
            return
        }
        // Fallback: try opening the prompt as a normal screen (may be blocked in the background).
        runCatching { PromptActivity.launch(context) }
        Prefs.setLastEvent(context, "$why: overlay could not be shown, tried opening the prompt screen instead")
    }

    /**
     * Fallback only: newer Android versions let a background app open an activity if it holds the
     * overlay permission AND has a visible overlay window. A 1x1 px transparent, untouchable
     * window satisfies that without showing anything.
     */
    private fun ensureOverlayAnchor() {
        if (overlayAnchor != null || !Settings.canDrawOverlays(this)) return
        val view = View(this)
        val params = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        runCatching {
            getSystemService(WindowManager::class.java).addView(view, params)
            overlayAnchor = view
        }
    }

    private fun removeOverlayAnchor() {
        overlayAnchor?.let { v ->
            runCatching { getSystemService(WindowManager::class.java).removeView(v) }
        }
        overlayAnchor = null
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Kanji prompt", NotificationManager.IMPORTANCE_MIN)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle("Kanji Unlock is on")
            .setContentText("A quiz appears when you unlock your phone")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "kanji_prompt"
        private const val NOTIFICATION_ID = 1

        /** True while the listener service is alive (shown in the app's Status card). */
        @Volatile
        var running = false

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, UnlockService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, UnlockService::class.java))
        }
    }
}
