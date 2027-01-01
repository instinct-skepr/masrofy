package me.skepr.masrofy.money

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/** يحول الأرقام العربية والفارسية والرموز العربية لصيغة موحدة */
fun normalizeDigits(input: String): String {
    val sb = StringBuilder()
    for (ch in input) {
        val c = ch.code
        when {
            c in 0x0660..0x0669 -> sb.append(('0' + (c - 0x0660)))
            c in 0x06F0..0x06F9 -> sb.append(('0' + (c - 0x06F0)))
            c == 0x066B -> sb.append('.')
            c == 0x060C || c == 0x066C -> sb.append(',')
            c == 0x00D7 || ch == 'x' || ch == 'X' -> sb.append('*')
            c == 0x00F7 -> sb.append('/')
            c == 0x2212 || c == 0x2013 || c == 0x2014 -> sb.append('-')
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

fun round2(v: Double): Double = round(v * 100.0) / 100.0

/** تقييم آمن لتعبير حسابي: + - * / وأقواس. يرجع null لو التعبير غلط */
fun parseMoney(input: String?): Double? {
    if (input == null) return null
    val raw = normalizeDigits(input).replace(" ", "").replace(",", "")
    if (raw.isEmpty()) return null
    val p = ExprParser(raw)
    val v = p.parseExpr()
    if (v == null || !p.atEnd()) return null
    if (v.isNaN() || v.isInfinite()) return null
    return round2(v)
}

private class ExprParser(private val s: String) {
    private var i = 0

    fun atEnd(): Boolean = i >= s.length

    private fun cur(): Char? = if (i < s.length) s[i] else null

    fun parseExpr(): Double? {
        var left = parseTerm() ?: return null
        while (true) {
            when (cur()) {
                '+' -> { i++; left = left + (parseTerm() ?: return null) }
                '-' -> { i++; left = left - (parseTerm() ?: return null) }
                else -> return left
            }
        }
    }

    private fun parseTerm(): Double? {
        var left = parseUnary() ?: return null
        while (true) {
            val c = cur()
            if (c == '*' || c == '/') {
                i++
                val r = parseUnary() ?: return null
                if (c == '/' && r == 0.0) return null
                left = if (c == '*') left * r else left / r
            } else return left
        }
    }

    private fun parseUnary(): Double? {
        when (cur()) {
            '-' -> { i++; val v = parseUnary() ?: return null; return -v }
            '+' -> { i++; return parseUnary() }
        }
        return parseAtom()
    }

    private fun parseAtom(): Double? {
        if (cur() == '(') {
            i++
            val v = parseExpr() ?: return null
            if (cur() != ')') return null
            i++
            return v
        }
        val start = i
        while (i < s.length && (s[i] in '0'..'9' || s[i] == '.')) i++
        if (i == start) return null
        return s.substring(start, i).toDoubleOrNull()
    }
}

/** 1234.5 -> "1,234.5" و 1234.0 -> "1,234" */
fun money(v: Double, group: Boolean = true): String {
    val neg = v < 0
    var s = String.format(java.util.Locale.US, "%.2f", abs(v))
    if (s.endsWith(".00")) s = s.substring(0, s.length - 3)
    else if (s.endsWith("0")) s = s.substring(0, s.length - 1)
    var intPart = s
    var dec = ""
    val dot = s.indexOf('.')
    if (dot >= 0) {
        intPart = s.substring(0, dot)
        dec = s.substring(dot)
    }
    if (group && intPart.length > 3) {
        val sb = StringBuilder()
        for (k in intPart.indices) {
            if (k > 0 && (intPart.length - k) % 3 == 0) sb.append(',')
            sb.append(intPart[k])
        }
        intPart = sb.toString()
    }
    return (if (neg) "-" else "") + intPart + dec
}

/** يعرض 2.5 كـ "2.5" و 3.0 كـ "3" */
fun plainNumber(v: Double): String = money(v, group = false)

fun toArabicDigits(s: String): String {
    val a = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    val sb = StringBuilder()
    for (ch in s) {
        sb.append(if (ch in '0'..'9') a[ch - '0'] else ch)
    }
    return sb.toString()
}

fun ratio(part: Double, whole: Double): Double {
    if (whole <= 0) return 0.0
    val r = part / whole
    if (r.isNaN() || r.isInfinite()) return 0.0
    return min(1.0, max(0.0, r))
}
