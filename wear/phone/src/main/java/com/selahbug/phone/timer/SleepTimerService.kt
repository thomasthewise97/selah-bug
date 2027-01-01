package com.selahbug.phone.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.selahbug.phone.MainActivity
import com.selahbug.phone.R
import com.selahbug.phone.SelahPhoneApp
import com.selahbug.phone.ThemePreference
import com.selahbug.shared.SleepActions
import com.selahbug.shared.SleepChronometer
import com.selahbug.shared.SleepType
import com.selahbug.shared.TimeFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SleepTimerService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val start = intent?.getLongExtra(EXTRA_START, 0L)?.takeIf { it > 0L }
            ?: SelahPhoneApp.instance.repository.state.currentSleepStart
        if (start == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        ensureChannel()
        val notification = buildNotification(start)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        return START_STICKY
    }

    private fun buildNotification(start: Long): Notification {
        val state = SelahPhoneApp.instance.repository.state
        val typeLabel = SleepType.label(state.currentSleepType.ifBlank { SleepType.infer(start) })
        val subtitle = "Started ${TimeFormat.timeOfDay(start)} · $typeLabel"
        val collapsed = bindTimerViews(R.layout.notification_sleep_collapsed, start, subtitle, includeActions = false)
        val expanded = bindTimerViews(R.layout.notification_sleep_expanded, start, subtitle, includeActions = true)

        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_selah_bug)
            .setContentTitle(getString(R.string.sleeping_title))
            .setContentText(subtitle)
            .setContentIntent(open)
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
            .setCustomHeadsUpContentView(expanded)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setColor(0xFF9B646D.toInt())
            .build()
    }

    private fun bindTimerViews(
        layoutId: Int,
        start: Long,
        subtitle: String,
        includeActions: Boolean
    ): RemoteViews {
        val views = RemoteViews(packageName, layoutId)
        val dark = ThemePreference.isDark(this)
        views.setTextViewText(R.id.notif_title, getString(R.string.sleeping_title))
        views.setTextViewText(R.id.notif_subtitle, subtitle)
        views.setTextColor(R.id.notif_title, if (dark) 0xFFF8F1F2.toInt() else 0xFF1C1B1F.toInt())
        views.setTextColor(R.id.notif_subtitle, if (dark) 0xFFC9B8BB.toInt() else 0xFF5F5A5C.toInt())
        views.setTextColor(R.id.notif_chrono, if (dark) 0xFFFFFFFF.toInt() else 0xFF1C1B1F.toInt())
        val base = SleepChronometer.baseElapsedRealtime(
            startMs = start,
            nowMs = System.currentTimeMillis(),
            elapsedRealtimeMs = SystemClock.elapsedRealtime()
        )
        views.setChronometer(R.id.notif_chrono, base, null, true)
        if (includeActions) {
            val end = PendingIntent.getBroadcast(
                this,
                1,
                Intent(this, SleepActionReceiver::class.java).setAction(ACTION_END),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val edit = PendingIntent.getActivity(
                this,
                2,
                Intent(this, MainActivity::class.java).apply {
                    action = ACTION_EDIT
                    putExtra(MainActivity.EXTRA_EDIT_ACTIVE_SLEEP, true)
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.notif_end, end)
            views.setOnClickPendingIntent(R.id.notif_edit, edit)
            val pill = if (dark) R.drawable.notif_pill_dark else R.drawable.notif_pill
            val pillText = if (dark) 0xFFF6E6E8.toInt() else 0xFF8D5760.toInt()
            views.setInt(R.id.notif_end, "setBackgroundResource", pill)
            views.setInt(R.id.notif_edit, "setBackgroundResource", pill)
            views.setTextColor(R.id.notif_end, pillText)
            views.setTextColor(R.id.notif_edit, pillText)
        }
        return views
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val mgr = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.sleep_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.sleep_channel_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "selah_sleep_timer_v2"
        const val NOTIF_ID = 42
        const val EXTRA_START = "start"
        const val ACTION_END = "com.selahbug.phone.END_SLEEP"
        const val ACTION_EDIT = "com.selahbug.phone.EDIT_SLEEP"

        fun syncFromState(context: Context, start: Long?) {
            if (start != null) start(context, start) else stop(context)
        }

        fun start(context: Context, start: Long) {
            val intent = Intent(context, SleepTimerService::class.java).putExtra(EXTRA_START, start)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SleepTimerService::class.java))
            NotificationManagerCompat.from(context).cancel(NOTIF_ID)
        }
    }
}

class SleepActionReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != SleepTimerService.ACTION_END) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = SelahPhoneApp.instance.repository
                repo.mutateAndSync { SleepActions.endSleep(it) }
                SleepTimerService.stop(context)
            } finally {
                pending.finish()
            }
        }
    }
}

class BootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? SelahPhoneApp ?: return
        SleepTimerService.syncFromState(app, app.repository.state.currentSleepStart)
    }
}
