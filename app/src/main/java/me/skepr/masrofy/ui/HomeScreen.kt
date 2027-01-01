package me.skepr.masrofy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.skepr.masrofy.data.*
import me.skepr.masrofy.engine.Allowance
import me.skepr.masrofy.engine.AllowanceState
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.money
import java.time.LocalDate

@Composable
fun HomeScreen(
    allowance: Allowance,
    onAdd: (AddKind) -> Unit,
    onEdit: (Txn) -> Unit,
    onOpenWallet: (Wallet) -> Unit,
    onOpenSettings: () -> Unit,
    onConfirmIncome: () -> Unit,
    onSeeAll: () -> Unit
) {
    val p = LocalPalette.current
    val data = Store.data
    val cashOnly = data.wallets
        .filter { it.kind == me.skepr.masrofy.data.WalletKind.cash && !it.ignore }
        .sumOf { it.balance }
    val today = LocalDate.now()
    val pendingItems = Engine.pendingItems(data, today).filter { !Store.isSkipped(it, today) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 28.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Text("مصروفي", color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Muted("${today.dayOfMonth} ${arabicMonths[today.monthValue - 1]} ${today.year}", 12)
                }
                Box(
                    Modifier
                        .size(40.dp)
                        .background(p.card, RoundedCornerShape(14.dp))
                        .clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) { Text("⚙", color = p.muted, fontSize = 18.sp) }

            }
        }

        item { HeroCard(allowance, pendingItems, cashOnly) }

        if (data.items.any { it.cls == ItemClass.savings && !it.paused }) {
            val monthK = monthKey(today)
            val pausedNow = data.pausedSavingsMonths.contains(monthK)
            item {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(p.card, RoundedCornerShape(16.dp))
                        .clickable { Store.toggleSavingsMonth(monthK) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏺", fontSize = 15.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("التحويش الشهر ده", color = p.text, fontSize = 13.sp)
                        Text(
                            if (pausedNow) "متوقف — مش هيتخصم من الشهر" else "شغال — بيتخصم من الشهر",
                            color = p.muted,
                            fontSize = 11.sp
                        )
                    }
                    Box(
                        Modifier
                            .background(
                                if (pausedNow) p.line else p.mint.copy(alpha = 0.2f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (pausedNow) "شغّله" else "مش هحوش",
                            color = if (pausedNow) p.muted else p.mint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (Engine.incomeDue(data, today)) {
            item {
                Spacer(Modifier.height(12.dp))
                PromptCard(
                    text = "هل قبضت مرتب الشهر ده؟",
                    sub = "${money(data.income.amount)} جنيه — بيتضاف للمحفظة",
                    action = "أيوه قبضت",
                    onAction = onConfirmIncome
                )
            }
        }

        val pending = Engine.pendingItems(data, today).filter { !Store.isSkipped(it, today) }
        if (pending.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                val base = Engine.incomeBase(data)
                val total = pending.sumOf { it.resolve(base) }
                CardBox(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "مستحق النهاردة: ${pending.joinToString(" و") { "${it.name} ${money(it.resolve(Engine.incomeBase(data)))}" }}",
                            color = p.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .background(p.mint.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        pending.forEach { Store.confirmItem(it, today) }
                                    },
                                contentAlignment = Alignment.Center
                            ) { Text("أيوه، اتصرفت", color = p.mint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .background(p.card2, RoundedCornerShape(12.dp))
                                    .clickable {
                                        pending.forEach { Store.skipDailyItem(it, today) }
                                    },
                                contentAlignment = Alignment.Center
                            ) { Text("لأ، مش النهاردة", color = p.muted, fontSize = 13.sp) }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val handWallets = data.wallets.filter { it.kind.group() == 0 && !it.ignore }
                val bankWallets = data.wallets.filter { it.kind.group() == 1 && !it.ignore }
                SplitCard(
                    walletsLabel(handWallets, "كاش + محفظة إلكترونية"),
                    money(handWallets.sumOf { it.balance }),
                    p.mint,
                    Modifier.weight(1f)
                )
                SplitCard(
                    walletsLabel(bankWallets, "بنك + كارت"),
                    money(bankWallets.sumOf { it.balance }),
                    p.cyan,
                    Modifier.weight(1f)
                )
            }
        }

        item {
            SectionHeader("محافظك") {
                Text(
                    "＋ محفظة",
                    color = p.mint,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable { onOpenSettings() }
                        .padding(4.dp)
                )
            }
        }

        item {
            CardBox(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    data.wallets.forEach { w ->
                        WalletCard(w) { onOpenWallet(w) }
                    }
                }
            }
        }

        item {
            SectionHeader("آخر الحركات") {
                Text(
                    "الكل",
                    color = p.mint,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable { onSeeAll() }
                        .padding(4.dp)
                )
            }
        }

        val recent = data.txns.sortedWith(compareByDescending<Txn> { it.date }.thenByDescending { it.id }).take(8)
        if (recent.isEmpty()) {
            item {
                CardBox(Modifier.fillMaxWidth()) {
                    Text(
                        "لسه مفيش حركات. دوس الدائرة وسجّل أول مصروف.",
                        color = p.muted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    )
                }
            }
        } else {
            item {
                CardBox(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        recent.forEachIndexed { index, t ->
                            TxnRowInline(t) { onEdit(t) }
                            if (index != recent.lastIndex) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 64.dp, end = 14.dp)
                                        .height(1.dp)
                                        .background(LocalPalette.current.line.copy(alpha = 0.5f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeroCard(
    a: Allowance,
    pendingItems: List<me.skepr.masrofy.data.RecurringItem> = emptyList(),
    cashOnly: Double = 0.0
) {
    val p = LocalPalette.current
    val color = when (a.state) {
        AllowanceState.safe -> p.mint
        AllowanceState.warning -> p.amber
        AllowanceState.over -> p.red
    }
    val label = when (a.state) {
        AllowanceState.safe -> "الوضع تمام"
        AllowanceState.warning -> "قربت من الحد"
        AllowanceState.over -> "عدّيت الحد"
    }
    val radius by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (a.state == AllowanceState.over) 38.dp else 30.dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 300f),
        label = "heroShape"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    listOf(
                        color.copy(alpha = 0.22f),
                        color.copy(alpha = 0.06f),
                        p.card
                    )
                ),
                RoundedCornerShape(radius)
            )
            .padding(22.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("مسموح لك تصرف النهاردة", color = p.muted, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            money(a.limit),
                            color = p.text,
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "ج.م",
                            color = p.muted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Pill(label, color)
                }
                RingProgress(
                    progress = if (a.limit > 0) (a.remaining / a.limit).toFloat() else 0f,
                    color = color,
                    size = 96.dp
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            money(a.remaining),
                            color = color,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("متبقي", color = p.muted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                // رقم الكاش بس — مش مجموع المحافظ
                Stat("${money(cashOnly)}", "كاش", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(34.dp).background(p.line))
                Stat("${a.daysLeft}", "فاضل أيام", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(34.dp).background(p.line))
                Stat("${money(a.spentToday)}", "اتصرفت النهاردة", Modifier.weight(1f))
            }
            if (a.remaining < 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "عدّيت النهاردة. حد بكرة: ${money(a.tomorrowLimit)} جنيه",
                    color = p.red,
                    fontSize = 12.sp
                )
            }
            if (a.pendingToday > 0) {
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("مفروض النهاردة", color = p.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(
                        money(a.limit - a.pendingToday),
                        color = p.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                pendingItems.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${item.name}", color = p.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        Text(money(item.resolve(Engine.incomeBase(Store.data))), color = p.muted, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (a.remaining - a.pendingToday >= 0)
                        "بعدهم هيفضل ${money(a.remaining - a.pendingToday)} جنيه — لو مصرفتهاش، الفلوس تفضل معاك"
                    else
                        "بعدهم هتعدّي بـ ${money(a.pendingToday - a.remaining)} جنيه",
                    color = p.mint,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(label, color = p.muted, fontSize = 11.sp)
    }
}

@Composable
private fun SplitCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(
        modifier
            .background(p.card, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(accent, CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, color = p.muted, fontSize = 11.sp)
            Text(value, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun WalletCard(w: Wallet, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier
            .width(104.dp)
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Text(
            w.name,
            color = if (w.ignore) p.muted else p.muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            money(w.balance),
            color = if (w.balance < 0) p.red else p.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        if (w.ignore) {
            Text("متجاهلة من الحسبة", color = p.muted, fontSize = 9.sp)
        }
    }
}

@Composable
fun TxnRowInline(t: Txn, onClick: () -> Unit) {
    val p = LocalPalette.current
    val data = Store.data
    val cat = data.categoryById(t.categoryId)
    val wallet = data.walletById(t.walletId)
    val accent = when (t.type) {
        TxType.expense -> cat?.let { Color(it.color) } ?: p.muted
        TxType.income -> p.mint
        TxType.transfer -> p.cyan
    }
    val title = when (t.type) {
        TxType.expense -> cat?.name ?: t.note.ifBlank { "مصروف" }
        TxType.income -> t.note.ifBlank { "دخل" }
        TxType.transfer -> "تحويل"
    }
    val emoji = when (t.type) {
        TxType.expense -> cat?.emoji ?: "✨"
        TxType.income -> "⬇"
        TxType.transfer -> "⇄"
    }
    val sign = when (t.type) {
        TxType.expense -> "-"
        TxType.income -> "+"
        else -> ""
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(accent.copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = 16.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("${wallet?.name ?: ""} · ${Engine.dayLabel(t.date)}", color = p.muted, fontSize = 11.sp)
        }
        Text(
            "$sign${money(t.amount)}",
            color = if (t.type == TxType.expense) p.text else if (t.type == TxType.income) p.mint else p.cyan,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun TxnRow(t: Txn, onClick: () -> Unit) {
    val p = LocalPalette.current
    val data = Store.data
    val cat = data.categoryById(t.categoryId)
    val wallet = data.walletById(t.walletId)
    val accent = when (t.type) {
        TxType.expense -> cat?.let { Color(it.color) } ?: p.muted
        TxType.income -> p.mint
        TxType.transfer -> p.cyan
    }
    val title = when (t.type) {
        TxType.expense -> cat?.name ?: t.note.ifBlank { "مصروف" }
        TxType.income -> t.note.ifBlank { "دخل" }
        TxType.transfer -> "تحويل"
    }
    val emoji = when (t.type) {
        TxType.expense -> cat?.emoji ?: "✨"
        TxType.income -> "⬇"
        TxType.transfer -> "⇄"
    }
    val sign = when (t.type) {
        TxType.expense -> "-"
        TxType.income -> "+"
        else -> ""
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(p.card, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "$sign${money(t.amount)}",
            color = if (t.type == TxType.expense) p.text else if (t.type == TxType.income) p.mint else p.cyan,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(title, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "${wallet?.name ?: ""} · ${Engine.dayLabel(t.date)}",
                color = p.muted,
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(42.dp)
                .background(accent.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = 17.sp) }
    }
}

@Composable
private fun PromptCard(text: String, sub: String, action: String, onAction: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                p.mint.copy(alpha = 0.14f),
                RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
            )
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(text, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Muted(sub, 11)
        }
        Box(
            Modifier
                .background(p.mint, RoundedCornerShape(12.dp))
                .clickable { onAction() }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) { Text(action, color = Color(0xFF04120D), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}
