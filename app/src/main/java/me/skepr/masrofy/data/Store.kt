package me.skepr.masrofy.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import me.skepr.masrofy.engine.Allowance
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.round2
import org.json.JSONObject
import java.time.LocalDate

/**
 * المخزن: JSON واحد في SharedPreferences، وكل تعديل بيحفظ نفسه فورًا.
 * ملاحظة مهمة: أي تعديل لازم يمر من هنا عشان أرصدة المحافظ تتظبط صح.
 */
object Store {

    private const val PREFS = "masrofy"
    private const val KEY = "data"

    private lateinit var prefs: SharedPreferences
    private var appCtx: android.content.Context? = null

    var data: AppData = AppData()
        private set

    private val _rev = MutableStateFlow(0L)
    val rev: StateFlow<Long> = _rev

    var lastDeleted: Txn? = null
        private set

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null)
        data = if (raw.isNullOrBlank()) AppData() else {
            try {
                AppData.fromJson(JSONObject(raw))
            } catch (e: Exception) {
                try {
                    prefs.edit().putString(KEY + ".broken", raw).apply()
                } catch (_: Exception) {
                }
                AppData()
            }
        }
        catchUpSavings()
        persist()
    }

    fun bump() {
        _rev.value = _rev.value + 1
        persist()
        appCtx?.let { me.skepr.masrofy.notify.DueScheduler.reschedule(it) }
    }

    private fun persist() {
        try {
            prefs.edit().putString(KEY, data.toJson().toString()).apply()
        } catch (_: Exception) {
        }
    }

    /** يتنادى لما التطبيق يرجع للمقدمة: يوم جديد أو تحويش مستحق */
    fun refresh() {
        catchUpSavings()
        bump()
    }

    // ---------- محافظ ----------

    fun addWallet(
        name: String,
        balance: Double = 0.0,
        ignore: Boolean = false,
        kind: WalletKind = WalletKind.cash,
        emoji: String = "💵"
    ): Wallet {
        val w = Wallet(newId("w"), name, round2(balance), ignore, kind, emoji)
        data.wallets.add(w)
        if (data.income.walletId == null && !ignore) data.income.walletId = w.id
        bump()
        return w
    }

    fun updateWallet(w: Wallet) = bump()

    fun deleteWallet(id: String) {
        if (data.wallets.size <= 1) return
        data.wallets.removeAll { it.id == id }
        bump()
    }

    // ---------- فئات ----------

    fun addCategory(name: String, emoji: String, color: Int): Category {
        val c = Category(newId("c"), name, emoji, color)
        data.categories.add(c)
        bump()
        return c
    }

    fun deleteCategory(id: String) {
        data.categories.removeAll { it.id == id }
        for (t in data.txns) if (t.categoryId == id) t.categoryId = null
        bump()
    }

    // ---------- حركات ----------

    fun addTxn(t: Txn): Txn {
        data.txns.add(t)
        Ledger.apply(data, t)
        bump()
        return t
    }

    fun addExpense(
        amount: Double,
        walletId: String,
        categoryId: String? = null,
        note: String = "",
        date: LocalDate = LocalDate.now(),
        counted: Boolean = true,
        source: TxSource = TxSource.manual,
        recurringId: String? = null
    ): Txn = addTxn(
        Txn(
            id = newId("t"),
            type = TxType.expense,
            amount = round2(amount),
            walletId = walletId,
            categoryId = categoryId,
            note = note,
            date = date,
            counted = counted,
            source = source,
            recurringId = recurringId
        )
    )

    fun addIncome(
        amount: Double,
        walletId: String,
        note: String = "مرتب",
        date: LocalDate = LocalDate.now(),
        categoryId: String? = null
    ): Txn = addTxn(
        Txn(
            id = newId("t"),
            type = TxType.income,
            amount = round2(amount),
            walletId = walletId,
            categoryId = categoryId,
            note = note,
            date = date
        )
    )

    fun addTransfer(
        amount: Double,
        fromWalletId: String,
        toWalletId: String,
        note: String = "تحويل",
        date: LocalDate = LocalDate.now(),
        source: TxSource = TxSource.manual,
        recurringId: String? = null
    ): Txn = addTxn(
        Txn(
            id = newId("t"),
            type = TxType.transfer,
            amount = round2(amount),
            walletId = fromWalletId,
            toWalletId = toWalletId,
            note = note,
            date = date,
            counted = false,
            source = source,
            recurringId = recurringId
        )
    )

    fun updateTxn(old: Txn, updated: Txn) {
        Ledger.update(data, old, updated)
        bump()
    }

    fun deleteTxn(id: String) {
        val t = data.txns.firstOrNull { it.id == id } ?: return
        Ledger.delete(data, t)
        lastDeleted = t
        bump()
    }

    fun restoreLastDeleted() {
        val t = lastDeleted ?: return
        if (data.txns.any { it.id == t.id }) return
        data.txns.add(t)
        Ledger.apply(data, t)
        lastDeleted = null
        bump()
    }

    // ---------- بنود متكررة ----------

    fun addItem(item: RecurringItem): RecurringItem {
        data.items.add(item)
        catchUpSavings()
        bump()
        return item
    }

    fun updateItem(item: RecurringItem) {
        catchUpSavings()
        bump()
    }

    fun deleteItem(id: String) {
        data.items.removeAll { it.id == id }
        bump()
    }

    /** مفيش تحويش تلقائي: التحويش بيتنفذ بس لما تأكده بنفسك */
    fun catchUpSavings() {
        // مقصود إنها فاضية — مفيش تحويل بيحصل من غير تأكيد
    }

    /** تأكيد أي بند: اختياري = مصروف محسوب، محجوز = مصروف مش محسوب، تحويش = تحويل للمحفظة */
    fun confirmItem(item: RecurringItem, day: LocalDate = LocalDate.now()) {
        val amount = item.resolve(Engine.incomeBase(data))
        val target = item.toWalletId
        when {
            item.cls == ItemClass.savings && target != null && target != item.walletId -> addTransfer(
                amount = amount,
                fromWalletId = item.walletId,
                toWalletId = target,
                note = item.name,
                date = day,
                source = TxSource.scheduled,
                recurringId = item.id
            )
            item.cls == ItemClass.daily -> addExpense(
                amount = amount,
                walletId = item.walletId,
                categoryId = item.categoryId,
                note = item.name,
                date = day,
                counted = true,
                source = TxSource.scheduled,
                recurringId = item.id
            )
            else -> addExpense(
                amount = amount,
                walletId = item.walletId,
                categoryId = item.categoryId,
                note = item.name,
                date = day,
                counted = false,
                source = TxSource.scheduled,
                recurringId = item.id
            )
        }
    }

    /** تأكيد بند «ضمن اليومي» في يوم */
    fun confirmDailyItem(item: RecurringItem, day: LocalDate = LocalDate.now()) = confirmItem(item, day)

    fun skipDailyItem(item: RecurringItem, day: LocalDate = LocalDate.now()) {
        data.applied.add("skip:${item.id}|${dateKey(day)}")
        bump()
    }

    fun isSkipped(item: RecurringItem, day: LocalDate): Boolean =
        data.applied.contains("skip:${item.id}|${dateKey(day)}")

    /** تأكيد بند محجوز (جيم/نت/باقة): مصروف مش بيتحسب على الحد اليومي */
    fun confirmReservedItem(item: RecurringItem, day: LocalDate = LocalDate.now()) = confirmItem(item, day)

    /** تأكيد المرتب المستحق */
    fun confirmIncome(amount: Double? = null, walletId: String? = null, date: LocalDate = LocalDate.now()) {
        val plan = data.income
        val value = amount ?: plan.amount
        val wallet = walletId ?: plan.walletId ?: data.mainWallet.id
        when (plan.freq) {
            IncomeFreq.monthly -> plan.confirmed.add(monthKey(date))
            IncomeFreq.weekly -> plan.confirmed.add(weekKey(date))
            IncomeFreq.daily -> plan.confirmed.add(dateKey(date))
        }
        if (value > 0 && data.walletById(wallet) != null) {
            addIncome(amount = value, walletId = wallet, date = date, note = "مرتب")
        } else {
            bump()
        }
    }

    /** قفل/فتح التحويش للشهر الحالي */
    fun toggleSavingsMonth(month: String = monthKey(LocalDate.now())): Boolean {
        val paused = if (data.pausedSavingsMonths.contains(month)) {
            data.pausedSavingsMonths.remove(month); false
        } else {
            data.pausedSavingsMonths.add(month); true
        }
        bump()
        return paused
    }

    fun allowance(): Allowance = Engine.compute(data, LocalDate.now())

    fun finishOnboarding() {
        data.onboarded = true
        catchUpSavings()
        bump()
    }

    // ---------- نسخ واستيراد ----------

    fun exportJson(): String = data.toJson().toString(2)

    fun exportCsv(): String {
        val sb = StringBuilder()
        fun cell(v: Any?): String {
            var s = v?.toString() ?: ""
            s = s.replace("\"", "\"\"")
            if (s.startsWith("=") || s.startsWith("+") || s.startsWith("-") || s.startsWith("@")) {
                s = "'$s"
            }
            return "\"$s\""
        }

        sb.append("المعاملات\r\n")
        sb.append("التاريخ,النوع,المبلغ,الفئة,المحفظة,ملاحظة\r\n")
        for (t in data.txns.sortedBy { it.date }) {
            val cat = data.categoryById(t.categoryId)?.name ?: ""
            val wal = data.walletById(t.walletId)?.name ?: ""
            val typeLabel = when (t.type) {
                TxType.expense -> "صرف"
                TxType.income -> "دخل"
                TxType.transfer -> "تحويل"
            }
            sb.append(
                listOf(cell(dateKey(t.date)), cell(typeLabel), cell(t.amount), cell(cat), cell(wal), cell(t.note))
                    .joinToString(",")
            ).append("\r\n")
        }
        sb.append("\r\nالمحافظ\r\n")
        sb.append("الاسم,الرصيد,متجاهلة من الحسبة\r\n")
        for (w in data.wallets) {
            sb.append(listOf(cell(w.name), cell(w.balance), cell(if (w.ignore) "نعم" else "لا")).joinToString(","))
                .append("\r\n")
        }
        sb.append("\r\nالمصاريف المتكررة\r\n")
        sb.append("الاسم,المبلغ,نسبة من المرتب,النوع,التكرار,المحفظة\r\n")
        for (i in data.items) {
            sb.append(
                listOf(
                    cell(i.name), cell(i.amount), cell(if (i.percent) "نعم" else "لا"),
                    cell(i.classLabel()), cell(i.freqLabel()), cell(data.walletById(i.walletId)?.name ?: "")
                ).joinToString(",")
            ).append("\r\n")
        }
        sb.append("\r\nالإعدادات\r\n")
        sb.append("نوع الدخل,المبلغ,يوم القبض\r\n")
        sb.append(
            listOf(cell(data.income.freq.name), cell(data.income.amount), cell(data.income.payDay)).joinToString(",")
        ).append("\r\n")
        return sb.toString()
    }

    /** استيراد نسخة JSON — يرجع رسالة خطأ أو null لو نجح */
    fun importJson(raw: String): String? {
        return try {
            val map = JSONObject(raw)
            if (!map.has("wallets") || !map.has("txns")) {
                "الملف مش نسخة مصروفي صحيحة"
            } else {
                data = AppData.fromJson(map)
                catchUpSavings()
                bump()
                null
            }
        } catch (e: Exception) {
            "الملف فيه مشكلة ومقدرناش نقراه"
        }
    }

    fun resetAll() {
        data = AppData()
        bump()
    }
}
