package me.skepr.masrofy

import me.skepr.masrofy.data.*
import me.skepr.masrofy.engine.Engine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

/** الحد اليومي لازم يتعاد حسابه بعد أي إضافة أو تعديل أو حذف */
class LedgerTest {

    private val today = LocalDate.of(2026, 4, 20)

    private fun data(): AppData {
        val cash = Wallet("cash", "كاش", 1200.0)
        val mobile = Wallet("mobile", "فودافون كاش", 800.0)
        val card = Wallet("card", "فيزا", 1000.0)
        val sav = Wallet("sav", "تحويش", 5000.0, ignore = true)
        return AppData(
            wallets = mutableListOf(cash, mobile, card, sav),
            items = mutableListOf(),
            txns = mutableListOf()
        )
    }

    private fun close(expected: Double, actual: Double) {
        assertTrue("expected $expected but was $actual", abs(expected - actual) <= 0.01)
    }

    @Test
    fun deleteAnExpenseRaisesTheLimitBack() {
        val d = data()
        val before = Engine.compute(d, today)
        val t = Txn(id = "t1", type = TxType.expense, amount = 100.0, walletId = "cash", date = today)
        d.txns.add(t)
        Ledger.apply(d, t)

        val spent = Engine.compute(d, today)
        close(before.remaining - 100.0, spent.remaining)
        close(1100.0, d.walletById("cash")!!.balance)

        Ledger.delete(d, t)
        val after = Engine.compute(d, today)
        close(before.remaining, after.remaining)
        close(before.limit, after.limit)
        close(1200.0, d.walletById("cash")!!.balance)
        assertTrue(d.txns.isEmpty())
    }

    @Test
    fun deleteASavingsTransferRaisesTheLimitBack() {
        val d = data()
        val before = Engine.compute(d, today)
        val t = Txn(
            id = "s1", type = TxType.transfer, amount = 500.0, walletId = "cash",
            toWalletId = "sav", date = today, counted = false,
            source = TxSource.savings, recurringId = "save"
        )
        d.txns.add(t)
        Ledger.apply(d, t)
        d.applied.add(Ledger.appliedKey("save", today))

        val afterTransfer = Engine.compute(d, today)
        close(before.limit, afterTransfer.limit) // التحويل ما بيغيّرش الحد
        close(700.0, d.walletById("cash")!!.balance)
        close(5500.0, d.walletById("sav")!!.balance)

        Ledger.delete(d, t)
        val afterDelete = Engine.compute(d, today)
        close(before.limit, afterDelete.limit)
        close(1200.0, d.walletById("cash")!!.balance)
        close(5000.0, d.walletById("sav")!!.balance)
        assertFalse("مفتاح التحويش لازم يتشال مع الحذف", d.applied.contains(Ledger.appliedKey("save", today)))
    }

    @Test
    fun editingAnAmountRecomputesTheLimit() {
        val d = data()
        val t = Txn(id = "t1", type = TxType.expense, amount = 100.0, walletId = "cash", date = today)
        d.txns.add(t)
        Ledger.apply(d, t)

        val edited = Txn(id = "t1", type = TxType.expense, amount = 40.0, walletId = "cash", date = today)
        Ledger.update(d, t, edited)

        val a = Engine.compute(d, today)
        close(40.0, a.spentToday)
        close(1160.0, d.walletById("cash")!!.balance)
        assertEquals(1, d.txns.size)
    }

    @Test
    fun editingTheWalletOfATransactionMovesTheMoneyCorrectly() {
        val d = data()
        val t = Txn(id = "t1", type = TxType.expense, amount = 50.0, walletId = "cash", date = today)
        d.txns.add(t)
        Ledger.apply(d, t)

        val edited = Txn(id = "t1", type = TxType.expense, amount = 50.0, walletId = "card", date = today)
        Ledger.update(d, t, edited)

        close(1200.0, d.walletById("cash")!!.balance)
        close(950.0, d.walletById("card")!!.balance)
        close(2950.0, Engine.compute(d, today).pool)
    }
}
