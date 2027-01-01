package me.skepr.masrofy.engine

import me.skepr.masrofy.data.*
import me.skepr.masrofy.money.money
import me.skepr.masrofy.money.ratio
import me.skepr.masrofy.money.round2
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

enum class AllowanceState { safe, warning, over }

class Allowance(
    val limit: Double,
    val remaining: Double,
    val spentToday: Double,
    val pool: Double,
    val expectedIncome: Double,
    val reservedUpcoming: Double,
    val pendingToday: Double,
    val tomorrowLimit: Double,
    val daysLeft: Int,
    val day: Int,
    val monthDays: Int,
    val hasIncome: Boolean,
    val buffer: Double = 0.0
) {
    val state: AllowanceState
        get() {
            if (remaining <= 0.0001) return AllowanceState.over
            if (limit <= 0) return AllowanceState.over
            if (remaining <= limit * 0.2) return AllowanceState.warning
            return AllowanceState.safe
        }

    val usedRatio: Double get() = if (limit <= 0) 1.0 else ratio(limit - remaining, limit)
}

/** محرك الحساب — منفصل عن الواجهة ومختبَر */
object Engine {

    fun incomeBase(d: AppData): Double = when (d.income.freq) {
        IncomeFreq.monthly -> d.income.amount
        IncomeFreq.weekly -> d.income.amount * 52.0 / 12.0
        IncomeFreq.daily -> d.income.amount * 365.0 / 12.0
    }

    fun spendable(d: AppData): Double = d.wallets.filter { !it.ignore }.sumOf { it.balance }

    fun isIgnored(d: AppData, walletId: String?): Boolean = d.walletById(walletId)?.ignore ?: false

    /** اللي خرج من محافظ غير متجاهلة في يوم (مصروف + تحويل خارج) */
    fun outOn(d: AppData, day: LocalDate): Double {
        var sum = 0.0
        for (t in d.txns) {
            if (t.date != day) continue
            if (isIgnored(d, t.walletId)) continue
            if (t.type == TxType.expense || t.type == TxType.transfer) sum += t.amount
        }
        return sum
    }

    /** اللي اتصرف النهاردة ومحسوب على الحد */
    fun countedSpendOn(d: AppData, day: LocalDate): Double {
        var sum = 0.0
        for (t in d.txns) {
            if (t.date != day) continue
            if (t.type != TxType.expense) continue
            if (!t.counted) continue
            if (isIgnored(d, t.walletId)) continue
            sum += t.amount
        }
        return sum
    }

    fun monthEnd(d: LocalDate): LocalDate = d.withDayOfMonth(d.lengthOfMonth())

    /** دخل متوقع لسه ما اتأكدش من تاريخ لحد آخر الشهر */
    fun expectedIncome(d: AppData, from: LocalDate): Double {
        val plan = d.income
        if (!plan.configured) return 0.0
        val end = monthEnd(from)
        var sum = 0.0
        when (plan.freq) {
            IncomeFreq.monthly -> if (!plan.confirmed.contains(monthKey(from))) sum += plan.amount
            IncomeFreq.weekly -> {
                var day = from
                while (!day.isAfter(end)) {
                    if (day.dayOfWeek.value == plan.weekday && !plan.confirmed.contains(weekKey(day))) sum += plan.amount
                    day = day.plusDays(1)
                }
            }
            IncomeFreq.daily -> {
                var day = from
                while (!day.isAfter(end)) {
                    if (!plan.confirmed.contains(dateKey(day))) sum += plan.amount
                    day = day.plusDays(1)
                }
            }
        }
        return sum
    }

    /** البنود المحجوزة والتحويش من تاريخ لآخر الشهر */
    fun reservedUpcoming(d: AppData, from: LocalDate): Double {
        val end = monthEnd(from)
        val base = incomeBase(d)
        var sum = 0.0
        val monthPaused = d.pausedSavingsMonths.contains(monthKey(from))
        for (item in d.items) {
            if (item.paused) continue
            if (item.cls == ItemClass.daily) continue
            if (isIgnored(d, item.walletId)) continue
            if (item.cls == ItemClass.savings && monthPaused) continue
            sum += occurrencesBetween(item, from, end).size * item.resolve(base)
        }
        return sum
    }

    /** تكرارات البند بين تاريخين شامل الطرفين */
    fun occurrencesBetween(item: RecurringItem, from: LocalDate, to: LocalDate): List<LocalDate> {
        val out = ArrayList<LocalDate>()
        if (item.paused) return out
        val startLimit = item.startDate
        val endLimit = item.endDate
        val anchor = item.anchor
        var day = from
        while (!day.isAfter(to)) {
            var skip = false
            if (startLimit != null && day.isBefore(startLimit)) skip = true
            if (endLimit != null && day.isAfter(endLimit)) skip = true
            var hit = false
            if (!skip) {
                when (item.freq) {
                    RecurFreq.daily -> hit = true
                    RecurFreq.weekdays -> hit = item.weekdays.contains(day.dayOfWeek.value)
                    RecurFreq.monthly -> {
                        val target = min(item.dayOfMonth, day.lengthOfMonth())
                        hit = day.dayOfMonth == target
                    }
                    RecurFreq.everyTwoWeeks, RecurFreq.everyNWeeks -> {
                        val step = if (item.freq == RecurFreq.everyTwoWeeks) 14L else max(7, item.everyNWeeks * 7).toLong()
                        val diff = day.toEpochDay() - anchor.toEpochDay()
                        hit = diff >= 0 && diff % step == 0L
                    }
                    RecurFreq.everyN -> {
                        val n = item.intervalN.coerceAtLeast(1)
                        when (item.intervalUnit) {
                            IntervalUnit.days -> {
                                val diff = day.toEpochDay() - anchor.toEpochDay()
                                hit = diff >= 0 && diff % n == 0L
                            }
                            IntervalUnit.weeks -> {
                                val diff = day.toEpochDay() - anchor.toEpochDay()
                                hit = diff >= 0 && diff % (n * 7L) == 0L
                            }
                            IntervalUnit.months -> {
                                val months = (day.year * 12 + day.monthValue) - (anchor.year * 12 + anchor.monthValue)
                                val target = min(anchor.dayOfMonth, day.lengthOfMonth())
                                hit = months >= 0 && months % n == 0 && day.dayOfMonth == target
                            }
                        }
                    }
                }
            }
            if (hit) out.add(day)
            day = day.plusDays(1)
        }
        return out
    }

    /** بنود «ضمن اليومي» المستحقة في يوم ولم تُسجَّل بعد */
    fun pendingDailyItems(d: AppData, day: LocalDate): List<RecurringItem> =
        pendingItems(d, day).filter { it.cls == ItemClass.daily }

    /** كل بند مستحق في يوم ولم يُسجَّل بعد (اختياري أو محجوز أو تحويش) */
    fun pendingItems(d: AppData, day: LocalDate): List<RecurringItem> =
        d.items.filter { item ->
            if (item.paused) false
            else if (occurrencesBetween(item, day, day).isEmpty()) false
            else !d.txns.any { it.recurringId == item.id && it.date == day }
        }

    /** هل فيه مرتب مستحق لسه ما اتأكدش */
    fun incomeDue(d: AppData, now: LocalDate): Boolean {
        val plan = d.income
        if (!plan.configured) return false
        return when (plan.freq) {
            IncomeFreq.monthly -> {
                val target = min(plan.payDay, now.lengthOfMonth())
                now.dayOfMonth >= target && !plan.confirmed.contains(monthKey(now))
            }
            IncomeFreq.weekly -> now.dayOfWeek.value == plan.weekday && !plan.confirmed.contains(weekKey(now))
            IncomeFreq.daily -> !plan.confirmed.contains(dateKey(now))
        }
    }

    fun limitFor(d: AppData, day: LocalDate): Double {
        val dim = day.lengthOfMonth()
        val daysLeft = dim - day.dayOfMonth + 1
        if (daysLeft <= 0) return 0.0
        val p0 = spendable(d) + outOn(d, day)
        val expected = expectedIncome(d, day)
        val reserved = reservedUpcoming(d, day)
        val bufferAmount = if (d.settings.bufferEnabled) (p0 + expected) * (d.settings.bufferPercent / 100.0) else 0.0
        val raw = (p0 + expected - reserved - bufferAmount) / daysLeft
        return if (raw <= 0) 0.0 else round2(raw)
    }

    fun compute(d: AppData, now: LocalDate): Allowance {
        val today = now
        val dim = today.lengthOfMonth()
        val daysLeft = dim - today.dayOfMonth + 1
        val pool = spendable(d)
        val expected = expectedIncome(d, today)
        val reserved = reservedUpcoming(d, today)
        val limit = limitFor(d, today)
        val spent = countedSpendOn(d, today)
        val base = incomeBase(d)
        val pending = pendingDailyItems(d, today).sumOf { it.resolve(base) }
        val tomorrow = today.plusDays(1)
        return Allowance(
            limit = limit,
            remaining = round2(limit - spent),
            spentToday = round2(spent),
            pool = round2(pool),
            expectedIncome = round2(expected),
            reservedUpcoming = round2(reserved),
            pendingToday = round2(pending),
            tomorrowLimit = limitFor(d, tomorrow),
            daysLeft = daysLeft,
            day = today.dayOfMonth,
            monthDays = dim,
            hasIncome = d.income.configured,
            buffer = if (d.settings.bufferEnabled) round2((pool + expected) * (d.settings.bufferPercent / 100.0)) else 0.0
        )
    }

    /** أول ميعاد جاي للبند بعد تاريخ معين */
    fun nextOccurrence(item: RecurringItem, from: LocalDate): LocalDate? {
        if (item.paused) return null
        val horizon = from.plusDays(400)
        return occurrencesBetween(item, from, horizon).firstOrNull()
    }

    fun monthOccurrences(item: RecurringItem, now: LocalDate): Int {
        val start = now.withDayOfMonth(1)
        return occurrencesBetween(item, start, monthEnd(now)).size
    }

    fun monthTotal(item: RecurringItem, now: LocalDate, base: Double): Double =
        monthOccurrences(item, now) * item.resolve(base)

    // ---------- إحصاءات الشهر ----------

    class MonthStats(
        val spent: Double,
        val income: Double,
        val saved: Double,
        val byCategory: List<Pair<Category?, Double>>,
        val last7: List<Pair<LocalDate, Double>>
    )

    fun monthStats(d: AppData, now: LocalDate): MonthStats {
        val start = now.withDayOfMonth(1)
        val end = monthEnd(now)
        var spent = 0.0
        var income = 0.0
        var saved = 0.0
        val perCat = HashMap<String?, Double>()
        for (t in d.txns) {
            if (t.date.isBefore(start) || t.date.isAfter(end)) continue
            when (t.type) {
                TxType.expense -> {
                    if (!isIgnored(d, t.walletId)) {
                        spent += t.amount
                        perCat[t.categoryId] = (perCat[t.categoryId] ?: 0.0) + t.amount
                    }
                }
                TxType.income -> income += t.amount
                TxType.transfer -> if (t.source == TxSource.savings) saved += t.amount
            }
        }
        val cats = perCat.entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value }
            .map { it.key to it.value }
            .map { (id, v) -> d.categoryById(id) to v }
        val days = ArrayList<Pair<LocalDate, Double>>()
        for (k in 6 downTo 0) {
            val day = now.minusDays(k.toLong())
            var sum = 0.0
            for (t in d.txns) {
                if (t.date == day && t.type == TxType.expense && t.counted && !isIgnored(d, t.walletId)) sum += t.amount
            }
            days.add(day to round2(sum))
        }
        return MonthStats(round2(spent), round2(income), round2(saved), cats, days)
    }

    fun dayLabel(d: LocalDate): String {
        val today = LocalDate.now()
        return when (d) {
            today -> "النهاردة"
            today.minusDays(1) -> "امبارح"
            else -> arabicWeekdays[d.dayOfWeek.value - 1]
        }
    }

    fun monthLabel(d: LocalDate): String = "${arabicMonths[d.monthValue - 1]} ${d.year}"

    fun amountLabel(v: Double): String = money(v)
}
