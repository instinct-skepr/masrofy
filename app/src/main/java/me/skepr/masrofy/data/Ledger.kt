package me.skepr.masrofy.data

/**
 * أثر الحركة على أرصدة المحافظ — مكان واحد بس، عشان التعديل والحذف
 * يرجعوا الأرصدة زي ما كانت بالظبط.
 */
object Ledger {

    fun apply(d: AppData, t: Txn) {
        val w = d.walletById(t.walletId) ?: return
        when (t.type) {
            TxType.expense -> w.balance -= t.amount
            TxType.income -> w.balance += t.amount
            TxType.transfer -> {
                w.balance -= t.amount
                d.walletById(t.toWalletId)?.let { it.balance += t.amount }
            }
        }
    }

    fun revert(d: AppData, t: Txn) {
        val w = d.walletById(t.walletId) ?: return
        when (t.type) {
            TxType.expense -> w.balance += t.amount
            TxType.income -> w.balance -= t.amount
            TxType.transfer -> {
                w.balance += t.amount
                d.walletById(t.toWalletId)?.let { it.balance -= t.amount }
            }
        }
    }

    /** مفتاح منع تكرار التحويش لبند معين في يوم */
    fun appliedKey(itemId: String, date: java.time.LocalDate): String = "$itemId|${dateKey(date)}"

    /** حذف حركة: يرجع الرصيد ويشيل مفتاح التحويش لو كانت تحويل تحويش */
    fun delete(d: AppData, t: Txn) {
        revert(d, t)
        d.txns.removeAll { it.id == t.id }
        val rid = t.recurringId
        if (t.type == TxType.transfer && rid != null) {
            d.applied.remove(appliedKey(rid, t.date))
        }
    }

    /** تعديل حركة: يرجع القديم ويطبّق الجديد */
    fun update(d: AppData, old: Txn, updated: Txn) {
        val idx = d.txns.indexOfFirst { it.id == old.id }
        if (idx < 0) return
        revert(d, old)
        d.txns[idx] = updated
        apply(d, updated)
    }
}
