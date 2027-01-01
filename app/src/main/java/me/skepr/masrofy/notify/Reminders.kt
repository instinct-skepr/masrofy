package me.skepr.masrofy.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import me.skepr.masrofy.MainActivity
import me.skepr.masrofy.R
import me.skepr.masrofy.data.Store
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.money
import java.time.LocalDate

object Reminders {

    const val CHANNEL_REMIND = "reminders"
    const val CHANNEL_FLOAT = "floating"

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_REMIND) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_REMIND, "تذكير التسجيل", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            if (nm.getNotificationChannel(CHANNEL_FLOAT) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_FLOAT, "الدائرة العائمة", NotificationManager.IMPORTANCE_MIN).apply {
                        setSound(null, null)
                        enableVibration(false)
                        enableLights(false)
                        setShowBadge(false)
                        lockscreenVisibility = android.app.Notification.VISIBILITY_SECRET
                    }
                )
            }
        }
    }

    fun reschedule(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(ctx)
        am.cancel(pi)
        val s = Store.data.settings
        if (!s.reminders) return
        val minutes = s.reminderMinutes.coerceAtLeast(15)
        am.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            System.currentTimeMillis() + minutes * 60_000L,
            minutes * 60_000L,
            pi
        )
    }

    private fun pending(ctx: Context): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            ctx, 7, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notifyIfNeeded(ctx: Context) {
        val hour = java.time.LocalTime.now().hour
        if (hour < 8 || hour >= 23) return
        val today = LocalDate.now()
        val logged = Store.data.txns.any { it.date == today }
        if (logged) return
        ensureChannels(ctx)
        val a = Engine.compute(Store.data, today)
        val text = "لسه مسجلتش حاجة النهاردة. مسموح لك تصرف ${money(a.remaining)} جنيه."
        val open = PendingIntent.getActivity(
            ctx, 8, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_REMIND)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("مصروفي")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(ctx).notify(11, n)
        } catch (_: SecurityException) {
        }
    }
}
