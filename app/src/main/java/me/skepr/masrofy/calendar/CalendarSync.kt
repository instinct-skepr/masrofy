package me.skepr.masrofy.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import me.skepr.masrofy.data.AppData
import me.skepr.masrofy.data.Store
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.money
import org.json.JSONArray
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone

/**
 * مزامنة المواعيد مع تقويم الجهاز عبر CalendarContract.
 * الأحداث بتتكتب في تقويم الجهاز اللي عليه حساب جوجل، والنظام هو اللي بيعمل الـsync.
 */
object CalendarSync {

    private const val PREFS = "masrofy"
    private const val KEY_IDS = "calendar_event_ids"

    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private fun dayMillis(d: LocalDate): Long =
        d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** بترجع اسم التقويم اللي اكتبنا فيه + عدد المواعيد */
    fun sync(ctx: Context, data: AppData, horizonDays: Long = 90): String {
        if (!hasPermission(ctx)) return "محتاج إذن التقويم"
        val resolver = ctx.contentResolver
        val cal = pickCalendar(ctx) ?: return "مفيش تقويم قابل للكتابة على الجهاز"
        val calId = cal.first
        val calName = cal.second

        clearPrevious(ctx)

        val today = LocalDate.now()
        val end = today.plusDays(horizonDays)
        val base = Engine.incomeBase(data)
        val ids = JSONArray()
        var count = 0

        for (item in data.items) {
            if (item.paused) continue
            val amount = item.resolve(base)
            for (day in Engine.occurrencesBetween(item, today, end)) {
                val values = ContentValues().apply {
                    put(CalendarContract.Events.CALENDAR_ID, calId)
                    put(CalendarContract.Events.TITLE, "مصروفي · ${item.name} (${money(amount)} ج.م)")
                    put(CalendarContract.Events.DESCRIPTION, "بند متكرر من مصروفي — ${item.classLabel()}")
                    put(CalendarContract.Events.ALL_DAY, 1)
                    put(CalendarContract.Events.DTSTART, dayMillis(day))
                    put(CalendarContract.Events.DTEND, dayMillis(day.plusDays(1)))
                    put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
                    put(CalendarContract.Events.HAS_ALARM, 1)
                }
                val uri = try {
                    resolver.insert(CalendarContract.Events.CONTENT_URI, values)
                } catch (e: Exception) {
                    null
                }
                if (uri != null) {
                    ids.put(ContentUris.parseId(uri))
                    count++
                }
            }
        }

        // تذكير قبل الموعد بـ٩ صباحًا
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_IDS, ids.toString())
            .apply()

        return if (count == 0) "التقويم: $calName — مفيش مواعيد جديدة"
        else "اتكتبت $count موعد في تقويم: $calName"
    }

    private fun pickCalendar(ctx: Context): Pair<Long, String>? {
        val proj = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.VISIBLE,
            CalendarContract.Calendars.ACCOUNT_NAME
        )
        var best: Pair<Long, String>? = null
        var primary: Pair<Long, String>? = null
        try {
            ctx.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI, proj, null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: "تقويم"
                    val account = c.getString(4) ?: ""
                    val label = if (account.isNotBlank()) "$name ($account)" else name
                    val isPrimary = c.getInt(2) == 1
                    if (isPrimary) primary = primary ?: (id to label)
                    best = best ?: (id to label)
                }
            }
        } catch (_: Exception) {
            return null
        }
        return primary ?: best
    }

    private fun clearPrevious(ctx: Context) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_IDS, null) ?: return
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val id = arr.optLong(i, -1)
                if (id <= 0) continue
                try {
                    ctx.contentResolver.delete(
                        ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id),
                        null, null
                    )
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        prefs.edit().remove(KEY_IDS).apply()
    }

    fun lastSynced(ctx: Context): Int {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_IDS, null) ?: return 0
        return try {
            JSONArray(raw).length()
        } catch (e: Exception) {
            0
        }
    }
}
