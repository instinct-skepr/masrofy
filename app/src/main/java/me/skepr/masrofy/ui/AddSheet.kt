package me.skepr.masrofy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.skepr.masrofy.data.*
import me.skepr.masrofy.money.money
import me.skepr.masrofy.money.parseMoney
import java.time.LocalDate

enum class AddKind { expense, income, transfer }

private val kindLabels = mapOf(
    AddKind.expense to "مصروف",
    AddKind.income to "دخل",
    AddKind.transfer to "تحويل"
)

/**
 * شيت الإضافة — نفس الشيت بيستخدم جوه التطبيق ومن الدائرة العائمة.
 * بيقبل تعديل حركة موجودة كمان.
 */
@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
@Composable
fun AddSheet(
    initialKind: AddKind = AddKind.expense,
    editing: Txn? = null,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val p = LocalPalette.current
    var kind by remember { mutableStateOf(initialKind) }
    var expr by remember { mutableStateOf(editing?.let { money(it.amount, group = false) } ?: "") }
    var categoryId by remember { mutableStateOf(editing?.categoryId ?: Store.data.categories.firstOrNull()?.id) }
    var walletId by remember {
        mutableStateOf(editing?.walletId ?: Store.data.mainWallet.id)
    }
    var toWalletId by remember {
        mutableStateOf(editing?.toWalletId ?: Store.data.wallets.firstOrNull { it.id != Store.data.mainWallet.id }?.id)
    }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var date by remember { mutableStateOf(editing?.date ?: LocalDate.now()) }
    var showNewCategory by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val parsed = parseMoney(expr)
    val wallets = Store.data.wallets
    val canSave = parsed != null && parsed > 0 && walletId.isNotBlank() &&
        (kind != AddKind.transfer || (toWalletId != null && toWalletId != walletId))

    fun press(k: String) {
        if (k == "DEL") {
            expr = if (expr.isEmpty()) "" else expr.dropLast(1)
        } else {
            expr += k
        }
        error = null
    }

    fun save() {
        val amount = parsed
        if (amount == null || amount <= 0) {
            error = "اكتب مبلغ صحيح"
            return
        }
        if (editing != null) {
            val updated = Txn(
                id = editing.id,
                type = when (kind) {
                    AddKind.expense -> TxType.expense
                    AddKind.income -> TxType.income
                    AddKind.transfer -> TxType.transfer
                },
                amount = amount,
                walletId = walletId,
                toWalletId = if (kind == AddKind.transfer) toWalletId else null,
                categoryId = if (kind == AddKind.expense) categoryId else null,
                note = note,
                date = date,
                source = editing.source,
                counted = kind == AddKind.expense,
                recurringId = editing.recurringId
            )
            Store.updateTxn(editing, updated)
            onSaved("تم التعديل")
        } else {
            when (kind) {
                AddKind.expense -> Store.addExpense(
                    amount = amount,
                    walletId = walletId,
                    categoryId = categoryId,
                    note = note,
                    date = date
                )
                AddKind.income -> Store.addIncome(
                    amount = amount,
                    walletId = walletId,
                    note = note.ifBlank { "دخل" },
                    date = date
                )
                AddKind.transfer -> Store.addTransfer(
                    amount = amount,
                    fromWalletId = walletId,
                    toWalletId = toWalletId!!,
                    note = note.ifBlank { "تحويل" },
                    date = date
                )
            }
            onSaved(if (kind == AddKind.expense) "تم تسجيل المصروف" else if (kind == AddKind.income) "تم تسجيل الدخل" else "تم التحويل")
        }
    }

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    Box(Modifier.fillMaxSize()) {
        androidx.compose.animation.AnimatedVisibility(
            visible = shown,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)),
            modifier = Modifier.matchParentSize()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.74f))
                    .clickable { onClose() }
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = shown,
            enter = androidx.compose.animation.slideInVertically(
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.86f,
                    stiffness = 380f
                )
            ) { full -> full },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            SheetScaffold(
                title = when {
                    editing != null -> "تعديل حركة"
                    kind == AddKind.expense -> "مصروف جديد"
                    kind == AddKind.income -> "دخل جديد"
                    else -> "تحويل بين محافظ"
                },
                onClose = onClose
            ) {
                Spacer(Modifier.height(6.dp))

                // نوع الحركة — ButtonGroup من Material 3 Expressive
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(p.card2, RoundedCornerShape(50))
                        .padding(5.dp)
                ) {
                    AddKind.values().forEach { k ->
                        val selected = k == kind
                        val w by androidx.compose.animation.core.animateDpAsState(
                            targetValue = if (selected) 110.dp else 88.dp,
                            animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 420f),
                            label = "seg"
                        )
                        Box(
                            Modifier
                                .width(w)
                                .height(40.dp)
                                .background(
                                    if (selected) p.mint.copy(alpha = 0.26f) else Color.Transparent,
                                    RoundedCornerShape(50)
                                )
                                .clickable { kind = k },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                kindLabels[k] ?: "",
                                color = if (selected) p.mint else p.muted,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // المبلغ
                Text(
                    text = if (expr.isEmpty()) "0" else expr,
                    color = if (expr.isEmpty()) p.muted else p.text,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                val hint = when {
                    expr.isEmpty() -> "اكتب المبلغ"
                    parsed == null -> "التعبير غلط"
                    expr.any { it in "+−×÷*/()" } -> "= ${money(parsed)} ج.م"
                    else -> "جنيه مصري"
                }
                Text(
                    hint,
                    color = if (parsed == null && expr.isNotEmpty()) p.red else p.mint,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                if (kind == AddKind.expense) {
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Store.data.categories.forEach { c ->
                            SelectChip(
                                label = c.name,
                                leading = c.emoji,
                                selected = categoryId == c.id,
                                accent = Color(c.color),
                                onClick = { categoryId = c.id }
                            )
                        }
                        SelectChip(
                            label = "فئة جديدة",
                            leading = "＋",
                            selected = false,
                            accent = p.mint,
                            onClick = { showNewCategory = true }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // المحافظ
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    wallets.forEach { w ->
                        SelectChip(
                            label = "${w.emoji} ${w.name} · ${money(w.balance)}",
                            leading = null,
                            selected = walletId == w.id,
                            accent = if (kind == AddKind.transfer) p.cyan else p.mint,
                            onClick = { walletId = w.id }
                        )
                    }
                }

                if (kind == AddKind.transfer) {
                    Spacer(Modifier.height(10.dp))
                    Muted("إلى محفظة", 12)
                    Spacer(Modifier.height(6.dp))
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        wallets.forEach { w ->
                            SelectChip(
                                label = "${w.emoji} ${w.name}",
                                leading = null,
                                selected = toWalletId == w.id,
                                accent = p.cyan,
                                onClick = { toWalletId = w.id }
                            )
                        }
                    }
                }

                if (kind == AddKind.expense) {
                    Spacer(Modifier.height(10.dp))
                    var showNote by remember { mutableStateOf(editing != null && editing.note.isNotBlank()) }
                    if (showNote) {
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("ملاحظة", fontSize = 12.sp) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = p.card2,
                                unfocusedContainerColor = p.card2,
                                focusedIndicatorColor = p.mint,
                                unfocusedIndicatorColor = p.line,
                                focusedTextColor = p.text,
                                unfocusedTextColor = p.text,
                                focusedLabelColor = p.mint,
                                unfocusedLabelColor = p.muted,
                                cursorColor = p.mint
                            ),
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            "＋ ملاحظة",
                            color = p.muted,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clickable { showNote = true }
                                .padding(vertical = 6.dp)
                        )
                    }
                }

                if (editing != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Muted("التاريخ", 12)
                        Spacer(Modifier.width(10.dp))
                        DateStepper(date = date, onChange = { date = it })
                    }
                }

                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error!!, color = p.red, fontSize = 12.sp)
                }

                Spacer(Modifier.height(10.dp))
                Keypad(onKey = { press(it) }, onSave = { save() }, canSave = canSave)

                if (editing != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "حذف الحركة",
                        color = p.red,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                Store.deleteTxn(editing.id)
                                onSaved("تم حذف الحركة")
                            }
                            .padding(vertical = 10.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
        }
        }
    }

    if (showNewCategory) {
        var name by remember { mutableStateOf("") }
        var emoji by remember { mutableStateOf("✨") }
        val emojis = listOf("🍔", "☕", "🚌", "🛒", "🎬", "👕", "💊", "🎁", "📚", "🏠", "✨")
        AlertDialog(
            onDismissRequest = { showNewCategory = false },
            containerColor = p.card,
            title = { Text("فئة جديدة", color = p.text, fontSize = 16.sp) },
            text = {
                Column {
                    NumField(
                        value = name,
                        onValueChange = { name = it },
                        label = "اسم الفئة",
                        autoFocus = true,
                        decimal = false
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(emojis) { e ->
                            Box(
                                Modifier
                                    .background(if (emoji == e) p.mint.copy(alpha = 0.2f) else p.card2, RoundedCornerShape(10.dp))
                                    .clickable { emoji = e }
                                    .padding(8.dp)
                            ) { Text(e, fontSize = 18.sp) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        val c = Store.addCategory(name.trim(), emoji, 0xFF2DE1A0.toInt())
                        categoryId = c.id
                        showNewCategory = false
                    }
                }) { Text("أضف", color = p.mint) }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategory = false }) { Text("إلغاء", color = p.muted) }
            }
        )
    }
}

@Composable
fun DateStepper(date: LocalDate, onChange: (LocalDate) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .background(p.card2, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .clickable { onChange(date.minusDays(1)) }
                .padding(8.dp)
        ) { Text("◀", color = p.muted, fontSize = 12.sp) }
        Text(
            "${date.dayOfMonth}/${date.monthValue}",
            color = p.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Box(
            Modifier
                .clickable { if (date.isBefore(LocalDate.now())) onChange(date.plusDays(1)) }
                .padding(8.dp)
        ) { Text("▶", color = if (date.isBefore(LocalDate.now())) p.muted else p.line, fontSize = 12.sp) }
    }
}
