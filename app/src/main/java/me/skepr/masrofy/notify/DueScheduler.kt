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
import me.skepr.masrofy.data.*
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.money
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** تنبيه الميعاد الجاي: إشعار يوم الاستحقاق مع زرار «صرفتها» */
object DueScheduler {

    const val CHANNEL_DUE = "due"
    private const val REQ = 21

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_DUE) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_DUE, "مواعيد المصاريف", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        setSound(null, null)
                        enableVibration(true)
                        setShowBadge(true)
                    }
                )
            }
        }
    }

    /** أول بند مستحق لسه ما اتأكدش */
    fun nextDue(data: AppData, today: LocalDate): Pair<RecurringItem, LocalDate>? =
        data.items
            .asSequence()
            .filter { !it.paused && it.cls != ItemClass.savings }
            .mapNotNull { item -> Engine.nextOccurrence(item, today)?.let { item to it } }
            .filter { (item, day) ->
                !Store.isSkipped(item, day) &&
                    data.txns.none { it.recurringId == item.id && it.date == day }
            }
            .minByOrNull { it.second }

    fun reschedule(ctx: Context) {
        try {
            ensureChannel(ctx)
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = alarmIntent(ctx, null)
            am.cancel(pi)

            val data = Store.data
            if (!data.onboarded) return
            val today = LocalDate.now()
            val next = nextDue(data, today) ?: return
            val day = next.second
            var at = LocalDateTime.of(day, LocalTime.of(9, 0))
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (at < System.currentTimeMillis()) at = System.currentTimeMillis() + 20_000L
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(ctx, next.first.id))
        } catch (_: Exception) {
        }
    }

    private fun alarmIntent(ctx: Context, itemId: String?): PendingIntent {
        val i = Intent(ctx, DueReceiver::class.java).apply {
            action = DueReceiver.ACTION_DUE
            if (itemId != null) putExtra("itemId", itemId)
        }
        return PendingIntent.getBroadcast(
            ctx, REQ, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun show(ctx: Context, itemId: String) {
        val item = Store.data.items.firstOrNull { it.id == itemId } ?: return
        ensureChannel(ctx)
        val amount = item.resolve(Engine.incomeBase(Store.data))
        val text = "النهاردة: ${item.name} — ${money(amount)} ج.م"
        val open = PendingIntent.getActivity(
            ctx, 22, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val confirm = PendingIntent.getBroadcast(
            ctx, 23,
            Intent(ctx, DueReceiver::class.java).apply {
                action = DueReceiver.ACTION_CONFIRM
                putExtra("itemId", itemId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_DUE)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("مصروفي")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text — صرفتها؟"))
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "صرفتها", confirm)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(ctx).notify(31, n)
        } catch (_: SecurityException) {
        }
    }

    fun confirm(ctx: Context, itemId: String) {
        val item = Store.data.items.firstOrNull { it.id == itemId } ?: return
        val today = LocalDate.now()
        Store.confirmItem(item, today)
        try {
            androidx.core.app.NotificationManagerCompat.from(ctx).cancel(31)
        } catch (_: Exception) {
        }
        reschedule(ctx)
    }
}
