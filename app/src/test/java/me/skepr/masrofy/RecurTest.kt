package me.skepr.masrofy

import me.skepr.masrofy.data.*
import me.skepr.masrofy.engine.Engine
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** فترات مخصصة: كل N يوم / أسبوع / شهر */
class RecurTest {

    private fun item(
        n: Int,
        unit: IntervalUnit,
        anchor: LocalDate = LocalDate.of(2026, 4, 2)
    ) = RecurringItem(
        id = "x", name = "حلاقة", amount = 60.0, walletId = "cash",
        cls = ItemClass.reserved, freq = RecurFreq.everyN,
        anchor = anchor, startDate = anchor,
        intervalN = n, intervalUnit = unit
    )

    private fun dates(i: RecurringItem, from: String, to: String): List<String> =
        Engine.occurrencesBetween(i, LocalDate.parse(from), LocalDate.parse(to)).map { it.toString() }

    @Test
    fun haircutEveryThreeWeeks() {
        val i = item(3, IntervalUnit.weeks)
        assertEquals(
            listOf("2026-04-02", "2026-04-23", "2026-05-14", "2026-06-04", "2026-06-25"),
            dates(i, "2026-04-01", "2026-06-30")
        )
    }

    @Test
    fun everyTenDays() {
        val i = item(10, IntervalUnit.days)
        assertEquals(
            listOf("2026-04-02", "2026-04-12", "2026-04-22", "2026-05-02"),
            dates(i, "2026-04-01", "2026-05-05")
        )
    }

    @Test
    fun everyThreeMonths() {
        val i = item(3, IntervalUnit.months, LocalDate.of(2026, 1, 15))
        assertEquals(
            listOf("2026-01-15", "2026-04-15", "2026-07-15"),
            dates(i, "2026-01-01", "2026-08-31")
        )
    }

    @Test
    fun everyThreeMonthsClampsToShortMonth() {
        val i = item(1, IntervalUnit.months, LocalDate.of(2026, 1, 31))
        assertEquals(
            listOf("2026-01-31", "2026-02-28", "2026-03-31"),
            dates(i, "2026-01-01", "2026-03-31")
        )
    }

    @Test
    fun nextOccurrenceLooksForward() {
        val i = item(3, IntervalUnit.weeks)
        assertEquals(LocalDate.of(2026, 4, 23), Engine.nextOccurrence(i, LocalDate.of(2026, 4, 3)))
        assertEquals(LocalDate.of(2026, 4, 2), Engine.nextOccurrence(i, LocalDate.of(2026, 4, 2)))
    }

    @Test
    fun pausedItemHasNoNextOccurrence() {
        val i = item(3, IntervalUnit.weeks)
        i.paused = true
        assertEquals(null, Engine.nextOccurrence(i, LocalDate.of(2026, 4, 3)))
    }
}
