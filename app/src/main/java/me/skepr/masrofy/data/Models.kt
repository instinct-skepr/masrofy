package me.skepr.masrofy.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

enum class TxType { expense, income, transfer }
enum class TxSource { manual, scheduled, savings, income, ai }
enum class WalletKind { cash, mobile, card, bank, savings, custom }
enum class ItemClass { daily, reserved, savings }
enum class RecurFreq { daily, weekdays, monthly, everyTwoWeeks, everyNWeeks, everyN }
enum class IntervalUnit { days, weeks, months }
enum class IncomeFreq { monthly, weekly, daily }
enum class ThemeMode2 { system, dark, light }

fun newId(prefix: String): String = prefix + UUID.randomUUID().toString().replace("-", "").take(10)

inline fun <reified T : Enum<T>> enumOf(name: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: fallback

fun parseDate(s: String?): LocalDate? {
    if (s.isNullOrBlank()) return null
    val t = s.trim()
    return try {
        if (t.length >= 19) LocalDate.parse(t.substring(0, 10)) else LocalDate.parse(t.take(10))
    } catch (e: Exception) {
        null
    }
}

fun dateKey(d: LocalDate): String = d.toString()
fun monthKey(d: LocalDate): String = String.format(java.util.Locale.US, "%04d-%02d", d.year, d.monthValue)
fun weekKey(d: LocalDate): String = "W" + dateKey(d.minusDays((d.dayOfWeek.value - 1).toLong()))

val arabicWeekdays = listOf("الاتنين", "التلات", "الأربع", "الخميس", "الجمعة", "السبت", "الأحد")
val arabicMonths = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
)

class Wallet(
    var id: String,
    var name: String,
    var balance: Double = 0.0,
    var ignore: Boolean = false,
    var kind: WalletKind = WalletKind.cash,
    var emoji: String = "💵"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("balance", balance)
        put("ignore", ignore)
        put("kind", kind.name)
        put("emoji", emoji)
    }

    companion object {
        fun fromJson(j: JSONObject): Wallet = Wallet(
            id = j.optString("id").ifBlank { newId("w") },
            name = j.optString("name").ifBlank { "محفظة" },
            balance = j.optDouble("balance", 0.0),
            ignore = j.optBoolean("ignore", false),
            kind = enumOf(j.optString("kind"), WalletKind.cash),
            emoji = j.optString("emoji").ifBlank { "💵" }
        )
    }
}

class Category(
    var id: String,
    var name: String,
    var emoji: String = "✨",
    var color: Int = 0xFF34D399.toInt()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("emoji", emoji)
        put("color", color)
    }

    companion object {
        fun fromJson(j: JSONObject): Category = Category(
            id = j.optString("id").ifBlank { newId("c") },
            name = j.optString("name").ifBlank { "تاني" },
            emoji = j.optString("emoji").ifBlank { "✨" },
            color = j.optInt("color", 0xFF34D399.toInt())
        )
    }
}

class Txn(
    var id: String,
    var type: TxType,
    var amount: Double,
    var walletId: String,
    var toWalletId: String? = null,
    var categoryId: String? = null,
    var note: String = "",
    var date: LocalDate,
    var source: TxSource = TxSource.manual,
    var counted: Boolean = true,
    var recurringId: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.name)
        put("amount", amount)
        put("walletId", walletId)
        put("toWalletId", toWalletId ?: JSONObject.NULL)
        put("categoryId", categoryId ?: JSONObject.NULL)
        put("note", note)
        put("date", date.toString())
        put("source", source.name)
        put("counted", counted)
        put("recurringId", recurringId ?: JSONObject.NULL)
    }

    companion object {
        fun fromJson(j: JSONObject): Txn = Txn(
            id = j.optString("id").ifBlank { newId("t") },
            type = enumOf(j.optString("type"), TxType.expense),
            amount = j.optDouble("amount", 0.0),
            walletId = j.optString("walletId"),
            toWalletId = if (j.isNull("toWalletId")) null else j.optString("toWalletId").ifBlank { null },
            categoryId = if (j.isNull("categoryId")) null else j.optString("categoryId").ifBlank { null },
            note = j.optString("note"),
            date = parseDate(j.optString("date")) ?: LocalDate.now(),
            source = enumOf(j.optString("source"), TxSource.manual),
            counted = j.optBoolean("counted", true),
            recurringId = if (j.isNull("recurringId")) null else j.optString("recurringId").ifBlank { null }
        )
    }
}

class RecurringItem(
    var id: String,
    var name: String,
    var amount: Double,
    var walletId: String,
    var toWalletId: String? = null,
    var categoryId: String? = null,
    var cls: ItemClass = ItemClass.daily,
    var freq: RecurFreq = RecurFreq.daily,
    var weekdays: MutableList<Int> = mutableListOf(1, 2, 3, 4, 7),
    var dayOfMonth: Int = 1,
    var anchor: LocalDate = LocalDate.now(),
    var everyNWeeks: Int = 1,
    /** للفترات المخصصة: كل N يوم/أسبوع/شهر */
    var intervalN: Int = 3,
    var intervalUnit: IntervalUnit = IntervalUnit.weeks,
    var paused: Boolean = false,
    var startDate: LocalDate? = null,
    var endDate: LocalDate? = null,
    /** لو true فالـamount نسبة مئوية من المرتب الشهري */
    var percent: Boolean = false
) {
    /** المبلغ الفعلي بالجنيه */
    fun resolve(monthlyIncome: Double): Double =
        if (percent) me.skepr.masrofy.money.round2(monthlyIncome * amount / 100.0) else amount

    fun freqLabel(): String = when (freq) {
        RecurFreq.daily -> "كل يوم"
        RecurFreq.weekdays -> "أيام محددة"
        RecurFreq.monthly -> "كل شهر يوم $dayOfMonth"
        RecurFreq.everyTwoWeeks -> "كل أسبوعين"
        RecurFreq.everyNWeeks -> "كل $everyNWeeks أسابيع"
        RecurFreq.everyN -> "كل $intervalN " + when (intervalUnit) {
            IntervalUnit.days -> if (intervalN == 1) "يوم" else "أيام"
            IntervalUnit.weeks -> if (intervalN == 1) "أسبوع" else "أسابيع"
            IntervalUnit.months -> if (intervalN == 1) "شهر" else "شهور"
        }
    }

    fun classLabel(): String = when (cls) {
        ItemClass.daily -> "ضمن اليومي"
        ItemClass.reserved -> "محجوز من الشهر"
        ItemClass.savings -> "تحويش"
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("amount", amount)
        put("walletId", walletId)
        put("toWalletId", toWalletId ?: JSONObject.NULL)
        put("categoryId", categoryId ?: JSONObject.NULL)
        put("cls", cls.name)
        put("freq", freq.name)
        put("weekdays", JSONArray(weekdays))
        put("dayOfMonth", dayOfMonth)
        put("anchor", anchor.toString())
        put("everyNWeeks", everyNWeeks)
        put("intervalN", intervalN)
        put("intervalUnit", intervalUnit.name)
        put("paused", paused)
        put("startDate", startDate?.toString() ?: JSONObject.NULL)
        put("endDate", endDate?.toString() ?: JSONObject.NULL)
        put("percent", percent)
    }

    companion object {
        fun fromJson(j: JSONObject): RecurringItem {
            val wd = mutableListOf<Int>()
            val arr = j.optJSONArray("weekdays")
            if (arr != null) for (k in 0 until arr.length()) wd.add(arr.optInt(k))
            return RecurringItem(
                id = j.optString("id").ifBlank { newId("r") },
                name = j.optString("name").ifBlank { "بند" },
                amount = j.optDouble("amount", 0.0),
                walletId = j.optString("walletId"),
                toWalletId = if (j.isNull("toWalletId")) null else j.optString("toWalletId").ifBlank { null },
                categoryId = if (j.isNull("categoryId")) null else j.optString("categoryId").ifBlank { null },
                cls = enumOf(j.optString("cls"), ItemClass.daily),
                freq = enumOf(j.optString("freq"), RecurFreq.daily),
                weekdays = if (wd.isEmpty()) mutableListOf(1, 2, 3, 4, 7) else wd,
                dayOfMonth = j.optInt("dayOfMonth", 1),
                anchor = parseDate(j.optString("anchor")) ?: LocalDate.now(),
                everyNWeeks = j.optInt("everyNWeeks", 1),
                intervalN = j.optInt("intervalN", 3),
                intervalUnit = enumOf(j.optString("intervalUnit"), IntervalUnit.weeks),
                paused = j.optBoolean("paused", false),
                startDate = parseDate(j.optString("startDate")),
                endDate = parseDate(j.optString("endDate")),
                percent = j.optBoolean("percent", false)
            )
        }
    }
}

class IncomePlan(
    var freq: IncomeFreq = IncomeFreq.monthly,
    var amount: Double = 0.0,
    var payDay: Int = 1,
    var weekday: Int = 4,
    var walletId: String? = null,
    var confirmed: MutableSet<String> = mutableSetOf()
) {
    val configured: Boolean get() = amount > 0

    fun toJson(): JSONObject = JSONObject().apply {
        put("freq", freq.name)
        put("amount", amount)
        put("payDay", payDay)
        put("weekday", weekday)
        put("walletId", walletId ?: JSONObject.NULL)
        put("confirmed", JSONArray(confirmed.toList()))
    }

    companion object {
        fun fromJson(j: JSONObject): IncomePlan {
            val conf = mutableSetOf<String>()
            val arr = j.optJSONArray("confirmed")
            if (arr != null) for (k in 0 until arr.length()) conf.add(arr.optString(k))
            return IncomePlan(
                freq = enumOf(j.optString("freq"), IncomeFreq.monthly),
                amount = j.optDouble("amount", 0.0),
                payDay = j.optInt("payDay", 1),
                weekday = j.optInt("weekday", 4),
                walletId = if (j.isNull("walletId")) null else j.optString("walletId").ifBlank { null },
                confirmed = conf
            )
        }
    }
}

class AppSettings(
    var theme: ThemeMode2 = ThemeMode2.dark,
    var reminders: Boolean = false,
    var reminderMinutes: Int = 120,
    var bufferEnabled: Boolean = false,
    var bufferPercent: Double = 0.0,
    var hideBubble: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("theme", theme.name)
        put("reminders", reminders)
        put("reminderMinutes", reminderMinutes)
        put("bufferEnabled", bufferEnabled)
        put("bufferPercent", bufferPercent)
        put("hideBubble", hideBubble)
    }

    companion object {
        fun fromJson(j: JSONObject): AppSettings = AppSettings(
            theme = enumOf(j.optString("theme"), ThemeMode2.dark),
            reminders = j.optBoolean("reminders", false),
            reminderMinutes = j.optInt("reminderMinutes", 120),
            bufferEnabled = j.optBoolean("bufferEnabled", false),
            bufferPercent = j.optDouble("bufferPercent", 0.0),
            hideBubble = j.optBoolean("hideBubble", false)
        )
    }
}

class AppData(
    var version: Int = 1,
    var onboarded: Boolean = false,
    var wallets: MutableList<Wallet> = mutableListOf(),
    var categories: MutableList<Category> = defaultCategories(),
    var txns: MutableList<Txn> = mutableListOf(),
    var items: MutableList<RecurringItem> = mutableListOf(),
    var income: IncomePlan = IncomePlan(),
    var settings: AppSettings = AppSettings(),
    var applied: MutableSet<String> = mutableSetOf(),
    /** شهور مقفول فيها التحويش (مفاتيح زي 2026-04) */
    var pausedSavingsMonths: MutableSet<String> = mutableSetOf()
) {
    fun walletById(id: String?): Wallet? = wallets.firstOrNull { it.id == id }
    fun categoryById(id: String?): Category? = categories.firstOrNull { it.id == id }

    val mainWallet: Wallet
        get() = wallets.firstOrNull { !it.ignore } ?: wallets.firstOrNull() ?: Wallet("none", "كاش")

    val monthlyIncome: Double get() = if (income.freq == IncomeFreq.monthly) income.amount else income.amount

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", version)
        put("onboarded", onboarded)
        put("wallets", JSONArray().apply { wallets.forEach { put(it.toJson()) } })
        put("categories", JSONArray().apply { categories.forEach { put(it.toJson()) } })
        put("txns", JSONArray().apply { txns.forEach { put(it.toJson()) } })
        put("items", JSONArray().apply { items.forEach { put(it.toJson()) } })
        put("income", income.toJson())
        put("settings", settings.toJson())
        put("applied", JSONArray(applied.toList()))
        put("pausedSavings", JSONArray(pausedSavingsMonths.toList()))
    }

    companion object {
        fun defaultCategories(): MutableList<Category> = mutableListOf(
            Category("cat-food", "أكل", "🍔", 0xFFF97316.toInt()),
            Category("cat-coffee", "قهوة", "☕", 0xFFB08968.toInt()),
            Category("cat-transport", "مواصلات", "🚌", 0xFF38BDF8.toInt()),
            Category("cat-grocery", "بقالة", "🛒", 0xFF34D399.toInt()),
            Category("cat-fun", "ترفيه", "🎬", 0xFFA78BFA.toInt()),
            Category("cat-clothes", "لبس", "👕", 0xFFF472B6.toInt()),
            Category("cat-health", "صحة", "💊", 0xFFFB7185.toInt()),
            Category("cat-other", "تاني", "✨", 0xFF94A3B8.toInt())
        )

        fun fromJson(j: JSONObject): AppData {
            fun <T> list(key: String, parse: (JSONObject) -> T): MutableList<T> {
                val out = mutableListOf<T>()
                val arr = j.optJSONArray(key) ?: return out
                for (k in 0 until arr.length()) {
                    val o = arr.optJSONObject(k) ?: continue
                    out.add(parse(o))
                }
                return out
            }
            val conf = mutableSetOf<String>()
            val appliedArr = j.optJSONArray("applied")
            if (appliedArr != null) for (k in 0 until appliedArr.length()) conf.add(appliedArr.optString(k))
            val pausedSav = mutableSetOf<String>()
            val psArr = j.optJSONArray("pausedSavings")
            if (psArr != null) for (k in 0 until psArr.length()) pausedSav.add(psArr.optString(k))
            val cats = list("categories") { Category.fromJson(it) }
            return AppData(
                version = j.optInt("version", 1),
                onboarded = j.optBoolean("onboarded", false),
                wallets = list("wallets") { Wallet.fromJson(it) },
                categories = if (cats.isEmpty()) defaultCategories() else cats,
                txns = list("txns") { Txn.fromJson(it) },
                items = list("items") { RecurringItem.fromJson(it) },
                income = j.optJSONObject("income")?.let { IncomePlan.fromJson(it) } ?: IncomePlan(),
                settings = j.optJSONObject("settings")?.let { AppSettings.fromJson(it) } ?: AppSettings(),
                applied = conf,
                pausedSavingsMonths = pausedSav
            )
        }
    }
}
