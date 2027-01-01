package me.skepr.masrofy

import me.skepr.masrofy.data.*
import me.skepr.masrofy.engine.AllowanceState
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.money
import me.skepr.masrofy.money.parseMoney
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

/** نفس الاختبارات الـ١٤ اللي في نسخة Flutter، بنفس الأرقام */
class EngineTest {

    private val april20 = LocalDate.of(2026, 4, 20)

    private fun scenarioA(): AppData {
        val cash = Wallet("cash", "كاش", 1200.0)
        val mobile = Wallet("mobile", "فودافون كاش", 800.0)
        val card = Wallet("card", "فيزا", 1000.0)
        val savings = Wallet("sav", "تحويش", 5000.0, ignore = true)
        val transport = RecurringItem(
            id = "tr", name = "مواصلات", amount = 30.0, walletId = "cash",
            cls = ItemClass.daily, freq = RecurFreq.weekdays,
            weekdays = mutableListOf(1, 2, 3, 4, 7)
        )
        val gym = RecurringItem(
            id = "gym", name = "جيم", amount = 300.0, walletId = "cash",
            cls = ItemClass.reserved, freq = RecurFreq.monthly, dayOfMonth = 25
        )
        val net = RecurringItem(
            id = "net", name = "نت", amount = 150.0, walletId = "card",
            cls = ItemClass.reserved, freq = RecurFreq.monthly, dayOfMonth = 28
        )
        return AppData(
            wallets = mutableListOf(cash, mobile, card, savings),
            items = mutableListOf(transport, gym, net),
            txns = mutableListOf()
        )
    }

    private fun close(expected: Double, actual: Double, eps: Double = 0.01) {
        assertTrue("expected $expected but was $actual", abs(expected - actual) <= eps)
    }

    @Test
    fun exampleA_dailyLimitFromWalletBalances() {
        val d = scenarioA()
        val a = Engine.compute(d, april20)
        close(3000.0, a.pool)
        close(450.0, a.reservedUpcoming)
        assertEquals(11, a.daysLeft)
        close(231.82, a.limit)
        close(0.0, a.spentToday)
        close(231.82, a.remaining)
    }

    @Test
    fun exampleB_transport30ThenExtra250() {
        val d = scenarioA()
        d.txns.add(
            Txn(
                id = "t1", type = TxType.expense, amount = 30.0, walletId = "cash",
                date = april20, source = TxSource.scheduled, recurringId = "tr"
            )
        )
        d.walletById("cash")!!.balance -= 30.0
        var a = Engine.compute(d, april20)
        close(201.82, a.remaining)
        close(30.0, a.spentToday)

        d.txns.add(Txn(id = "t2", type = TxType.expense, amount = 250.0, walletId = "cash", date = april20))
        d.walletById("cash")!!.balance -= 250.0
        a = Engine.compute(d, april20)
        close(-48.18, a.remaining)
        assertEquals(AllowanceState.over, a.state)
        close(227.0, a.tomorrowLimit)
    }

    @Test
    fun exampleC_savingsTransferDoesNotChangeLimit() {
        val d = scenarioA()
        val saving = RecurringItem(
            id = "save", name = "تحويش", amount = 500.0, walletId = "cash", toWalletId = "sav",
            cls = ItemClass.savings, freq = RecurFreq.monthly, dayOfMonth = 25,
            anchor = LocalDate.of(2026, 1, 25), startDate = LocalDate.of(2026, 1, 1)
        )
        d.items.add(saving)
        val before = Engine.compute(d, april20)
        close((3000.0 - 950.0) / 11.0, before.limit)

        val on25 = LocalDate.of(2026, 4, 25)
        d.txns.add(
            Txn(
                id = "tr2", type = TxType.transfer, amount = 500.0, walletId = "cash",
                toWalletId = "sav", date = on25, counted = false, source = TxSource.savings
            )
        )
        d.walletById("cash")!!.balance -= 500.0
        d.walletById("sav")!!.balance += 500.0
        val applied = Engine.compute(d, on25)

        val fresh = scenarioA()
        fresh.items.add(
            RecurringItem(
                id = "save", name = "تحويش", amount = 500.0, walletId = "cash", toWalletId = "sav",
                cls = ItemClass.savings, freq = RecurFreq.monthly, dayOfMonth = 25,
                anchor = LocalDate.of(2026, 1, 25), startDate = LocalDate.of(2026, 1, 1)
            )
        )
        val noTransfer = Engine.compute(fresh, on25)
        close(noTransfer.limit, applied.limit)
    }

    @Test
    fun ignoredWalletDoesNotAffectPool() {
        val d = scenarioA()
        close(3000.0, Engine.compute(d, april20).pool)
        d.walletById("sav")!!.ignore = false
        close(8000.0, Engine.compute(d, april20).pool)
    }

    @Test
    fun day31InA30DayMonthClamps() {
        val item = RecurringItem(
            id = "x", name = "باقة", amount = 100.0, walletId = "cash",
            cls = ItemClass.reserved, freq = RecurFreq.monthly, dayOfMonth = 31
        )
        val occ = Engine.occurrencesBetween(item, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30))
        assertEquals(1, occ.size)
        assertEquals(30, occ.first().dayOfMonth)
    }

    @Test
    fun leapYearFebruary() {
        assertEquals(29, LocalDate.of(2028, 2, 1).lengthOfMonth())
        assertEquals(28, LocalDate.of(2027, 2, 1).lengthOfMonth())
    }

    @Test
    fun biweeklyCrossesMonthBorder() {
        val item = RecurringItem(
            id = "b", name = "كل أسبوعين", amount = 100.0, walletId = "cash",
            cls = ItemClass.reserved, freq = RecurFreq.everyTwoWeeks,
            anchor = LocalDate.of(2026, 3, 26)
        )
        val occ = Engine.occurrencesBetween(item, LocalDate.of(2026, 3, 26), LocalDate.of(2026, 4, 30))
        assertEquals(listOf("2026-03-26", "2026-04-09", "2026-04-23"), occ.map { it.toString() })
    }

    @Test
    fun expectedIncomeMovesToBalanceWhenConfirmed() {
        val d = scenarioA()
        d.income = IncomePlan(amount = 5000.0, payDay = 1, walletId = "cash")
        close(5000.0, Engine.compute(d, april20).expectedIncome)
        d.income.confirmed.add(monthKey(april20))
        close(0.0, Engine.compute(d, april20).expectedIncome)
    }

    @Test
    fun negativeOrZeroBudget() {
        val d = scenarioA()
        d.walletById("cash")!!.balance = 0.0
        d.walletById("mobile")!!.balance = 0.0
        d.walletById("card")!!.balance = 0.0
        val a = Engine.compute(d, april20)
        close(0.0, a.limit)
        assertEquals(AllowanceState.over, a.state)
    }

    @Test
    fun warningAtTwentyPercentLeft() {
        val d = scenarioA()
        val a = Engine.compute(d, april20)
        val almost = a.limit * 0.85
        d.txns.add(Txn(id = "t3", type = TxType.expense, amount = almost, walletId = "cash", date = april20))
        d.walletById("cash")!!.balance -= almost
        assertEquals(AllowanceState.warning, Engine.compute(d, april20).state)
    }

    @Test
    fun moneyParserHandlesOperatorsAndArabicDigits() {
        close(75.0, parseMoney("50+25")!!)
        close(150.0, parseMoney("(50+25)*2")!!)
        close(75.0, parseMoney("١٠٠-٢٥")!!)
        close(25.0, parseMoney("100 ÷ 4")!!)
        close(60.0, parseMoney("30 x 2")!!)
        close(13.0, parseMoney("12.5 + 0.5")!!)
        close(1500.0, parseMoney("1,200 + 300")!!)
        assertNull(parseMoney(""))
        assertNull(parseMoney("5+"))
        assertNull(parseMoney("(5+2"))
        assertNull(parseMoney("5/0"))
        assertNull(parseMoney("abc"))
    }

    @Test
    fun moneyFormatting() {
        assertEquals("1,200", money(1200.0))
        assertEquals("1,234.5", money(1234.5))
        assertEquals("-48.18", money(-48.18))
        assertEquals("0", money(0.0))
        assertEquals("1,234,567.89", money(1234567.89))
    }

    @Test
    fun percentageItemFollowsSalary() {
        val d = scenarioA()
        d.income = IncomePlan(amount = 5000.0, payDay = 1, walletId = "cash")
        val charity = RecurringItem(
            id = "charity", name = "صدقة", amount = 5.0, walletId = "cash",
            cls = ItemClass.reserved, freq = RecurFreq.monthly, dayOfMonth = 10, percent = true
        )
        d.items.add(charity)
        close(250.0, charity.resolve(Engine.incomeBase(d)))
        d.income.amount = 8000.0
        close(400.0, charity.resolve(Engine.incomeBase(d)))
    }

    @Test
    fun deletingAnExpenseRestoresWalletBalance() {
        val d = scenarioA()
        val before = d.walletById("cash")!!.balance
        val t = Txn(id = "t", type = TxType.expense, amount = 100.0, walletId = "cash", date = april20)
        d.txns.add(t)
        d.walletById("cash")!!.balance -= 100.0
        close(before - 100.0, d.walletById("cash")!!.balance)
        d.txns.remove(t)
        d.walletById("cash")!!.balance += 100.0
        close(before, d.walletById("cash")!!.balance)
    }
}
