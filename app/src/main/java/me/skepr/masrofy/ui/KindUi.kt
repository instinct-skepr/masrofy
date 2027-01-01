package me.skepr.masrofy.ui

import me.skepr.masrofy.data.Wallet
import me.skepr.masrofy.data.WalletKind

fun WalletKind.label(): String = when (this) {
    WalletKind.cash -> "كاش"
    WalletKind.mobile -> "محفظة إلكترونية"
    WalletKind.card -> "كارت بنكي"
    WalletKind.bank -> "حساب بنكي"
    WalletKind.savings -> "تحويش"
    WalletKind.custom -> "مخصصة"
}

fun WalletKind.emoji(): String = when (this) {
    WalletKind.cash -> "💵"
    WalletKind.mobile -> "📱"
    WalletKind.card -> "💳"
    WalletKind.bank -> "🏦"
    WalletKind.savings -> "🏺"
    WalletKind.custom -> "⭐"
}

/** 0 = كاش/إلكترونية (في إيدك)، 1 = بنك/كارت، 2 = تحويش */
fun WalletKind.group(): Int = when (this) {
    WalletKind.cash, WalletKind.mobile -> 0
    WalletKind.card, WalletKind.bank -> 1
    WalletKind.savings -> 2
    WalletKind.custom -> 0
}

fun categoryEmoji(id: String?): String =
    me.skepr.masrofy.data.Store.data.categoryById(id)?.emoji ?: "✨"

/** اسم قصير للمحفظة، مستخدم في تسمية الأرقام المجمّعة */
fun WalletKind.shortLabel(): String = when (this) {
    WalletKind.cash -> "كاش"
    WalletKind.mobile -> "محفظة إلكترونية"
    WalletKind.card -> "كارت"
    WalletKind.bank -> "بنك"
    WalletKind.savings -> "تحويش"
    WalletKind.custom -> "مخصصة"
}

/** تسمية صريحة لأي مجموع: بتقول بالظبط إيه المحافظ اللي داخلة فيه */
fun walletsLabel(wallets: List<Wallet>, fallback: String): String {
    val kinds = wallets.map { it.kind }.distinct()
    if (kinds.isEmpty()) return fallback
    return kinds.joinToString(" + ") { it.shortLabel() }
}
