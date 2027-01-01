package me.skepr.masrofy.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.skepr.masrofy.Export
import me.skepr.masrofy.data.*
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.money
import me.skepr.masrofy.money.parseMoney
import me.skepr.masrofy.notify.Reminders
import me.skepr.masrofy.overlay.FloatingService
import java.time.LocalDate

private enum class SettingsOverlay { none, wallets, categories, items, income }

@Composable
fun SettingsScreen(onToast: (String) -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val data = Store.data
    var overlay by remember { mutableStateOf(SettingsOverlay.none) }
    var themeDialog by remember { mutableStateOf(false) }
    var reminderDialog by remember { mutableStateOf(false) }
    var importDialog by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    val calPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) {
            onToast(me.skepr.masrofy.calendar.CalendarSync.sync(ctx, Store.data))
        } else {
            onToast("من غير إذن التقويم مش هينفع نزامن")
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (text != null) {
                    pendingImport = text
                    importDialog = true
                } else onToast("مقدرناش نقرا الملف")
            } catch (e: Exception) {
                onToast("مقدرناش نقرا الملف")
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 12.dp)
    ) {
        Text("الإعدادات", color = p.text, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))

        SettingsGroup("الدخل") {
            SettingsRow("💰", "المرتب", "${money(data.income.amount)} ج.م · يوم ${data.income.payDay}") {
                overlay = SettingsOverlay.income
            }
        }

        SettingsGroup("الفلوس") {
            SettingsRow("👛", "المحافظ", "${data.wallets.size} محفظة") { overlay = SettingsOverlay.wallets }
            SettingsRow("🏷", "الفئات", "${data.categories.size} فئة") { overlay = SettingsOverlay.categories }
            SettingsRow(
                "📅", "المصاريف المتكررة",
                "${data.items.size} بند · ${money(monthlyItemsTotal())} في الشهر"
            ) { overlay = SettingsOverlay.items }
        }

        SettingsGroup("التطبيق") {
            SettingsRow("🌙", "المظهر", when (data.settings.theme) {
                ThemeMode2.dark -> "ليلي"
                ThemeMode2.light -> "نهاري"
                ThemeMode2.system -> "زي النظام"
            }) { themeDialog = true }
            SettingsRow(
                "🔔", "التذكيرات",
                if (data.settings.reminders) "كل ${data.settings.reminderMinutes} دقيقة" else "مقفولة"
            ) { reminderDialog = true }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .background(p.card2, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("🚫", fontSize = 15.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("إخفاء الدائرة", color = p.text, fontSize = 14.sp)
                    Text("تقفل الخدمة والدائرة خالص لحد ما ترجعها", color = p.muted, fontSize = 11.sp)
                }
                M3Switch(
                    checked = data.settings.hideBubble,
                    onCheckedChange = { on ->
                        data.settings.hideBubble = on
                        Store.bump()
                        if (on) FloatingService.stop(ctx) else {
                            if (FloatingService.hasPermission(ctx)) FloatingService.start(ctx)
                        }
                        onToast(if (on) "اتخفت الدائرة" else "رجعت الدائرة")
                    }
                )
            }
            SettingsRow(
                "⚪", "الدائرة العائمة",
                if (FloatingService.hasPermission(ctx)) "شغالة فوق كل التطبيقات" else "محتاجة إذن العرض فوق التطبيقات"
            ) {
                if (FloatingService.hasPermission(ctx)) {
                    if (FloatingService.running) FloatingService.stop(ctx) else FloatingService.start(ctx)
                    onToast(if (FloatingService.running) "تم تشغيل الدائرة" else "تم إيقاف الدائرة")
                } else {
                    try {
                        ctx.startActivity(
                            Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + ctx.packageName)
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                    }
                }
            }
        }

        SettingsGroup("البيانات") {
            SettingsRow(
                "📆", "مزامنة مع تقويم الجهاز",
                if (me.skepr.masrofy.calendar.CalendarSync.lastSynced(ctx) > 0)
                    "${me.skepr.masrofy.calendar.CalendarSync.lastSynced(ctx)} موعد متزامن"
                else "تكتب المواعيد الجاية في تقويم جوجل"
            ) {
                if (me.skepr.masrofy.calendar.CalendarSync.hasPermission(ctx)) {
                    onToast(me.skepr.masrofy.calendar.CalendarSync.sync(ctx, Store.data))
                } else {
                    calPerm.launch(
                        arrayOf(
                            android.Manifest.permission.READ_CALENDAR,
                            android.Manifest.permission.WRITE_CALENDAR
                        )
                    )
                }
            }
            SettingsRow("⬇", "استخراج البيانات (JSON)", "ملف كامل على الجهاز + نسخة للحافظة") {
                val json = Store.exportJson()
                clipboard.setText(AnnotatedString(json))
                val path = Export.save(ctx, "masrofy-backup.json", json, "application/json")
                onToast(if (path != null) "اتحفظ: $path واتنسخ للحافظة" else "اتنسخ للحافظة")
            }
            SettingsRow("📊", "تصدير CSV", "كل البيانات في ملف واحد") {
                val csv = "\uFEFF" + Store.exportCsv()
                val path = Export.save(ctx, "masrofy-all.csv", csv, "text/csv")
                onToast(if (path != null) "اتحفظ: $path" else "فشل التصدير")
            }
            SettingsRow("⬆", "استيراد نسخة (JSON)", "استرجاع أو نقل البيانات") {
                picker.launch(arrayOf("application/json", "*/*"))
            }
            SettingsRow("🔒", "الإعدادات محفوظة", "كل حاجة بتتحفظ تلقائيًا") { onToast("كل التعديلات محفوظة") }
        }

        Spacer(Modifier.height(120.dp))
    }

    LaunchedEffect(overlay) {
        Ui.markSheet(overlay != SettingsOverlay.none)
    }

    // الرجوع يقفل الشيت المفتوح الأول، وبعدين يخرج من الشاشة
    androidx.activity.compose.BackHandler(enabled = overlay != SettingsOverlay.none) {
        overlay = SettingsOverlay.none
    }

    when (overlay) {
        SettingsOverlay.wallets -> WalletsEditor(onClose = { overlay = SettingsOverlay.none }, onToast = onToast)
        SettingsOverlay.categories -> CategoriesEditor(onClose = { overlay = SettingsOverlay.none }, onToast = onToast)
        SettingsOverlay.items -> ItemsEditor(onClose = { overlay = SettingsOverlay.none }, onToast = onToast)
        SettingsOverlay.income -> IncomeEditor(onClose = { overlay = SettingsOverlay.none }, onToast = onToast)
        SettingsOverlay.none -> {}
    }

    if (themeDialog) {
        AlertDialog(
            onDismissRequest = { themeDialog = false },
            containerColor = p.card,
            title = { Text("المظهر", color = p.text, fontSize = 16.sp) },
            text = {
                Column {
                    listOf(
                        ThemeMode2.dark to "ليلي",
                        ThemeMode2.light to "نهاري",
                        ThemeMode2.system to "زي النظام"
                    ).forEach { (mode, label) ->
                        Text(
                            label,
                            color = if (Store.data.settings.theme == mode) p.mint else p.text,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Store.data.settings.theme = mode
                                    Store.bump()
                                    themeDialog = false
                                }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { themeDialog = false }) { Text("تم", color = p.mint) } }
        )
    }

    if (reminderDialog) {
        AlertDialog(
            onDismissRequest = { reminderDialog = false },
            containerColor = p.card,
            title = { Text("التذكيرات", color = p.text, fontSize = 16.sp) },
            text = {
                Column {
                    listOf(0 to "مقفولة", 30 to "كل 30 دقيقة", 60 to "كل ساعة", 120 to "كل ساعتين").forEach { (m, label) ->
                        val selected = if (m == 0) !Store.data.settings.reminders else
                            (Store.data.settings.reminders && Store.data.settings.reminderMinutes == m)
                        Text(
                            label,
                            color = if (selected) p.mint else p.text,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Store.data.settings.reminders = m > 0
                                    if (m > 0) Store.data.settings.reminderMinutes = m
                                    Store.bump()
                                    Reminders.reschedule(ctx)
                                    reminderDialog = false
                                }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { reminderDialog = false }) { Text("تم", color = p.mint) } }
        )
    }

    if (importDialog) {
        AlertDialog(
            onDismissRequest = { importDialog = false },
            containerColor = p.card,
            title = { Text("استيراد نسخة", color = p.text, fontSize = 16.sp) },
            text = {
                Text(
                    "النسخة الجديدة هتستبدل كل البيانات الحالية. متأكد؟",
                    color = p.muted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val raw = pendingImport
                    importDialog = false
                    if (raw != null) {
                        val err = Store.importJson(raw)
                        onToast(err ?: "تم استيراد النسخة")
                    }
                }) { Text("استورد", color = p.mint) }
            },
            dismissButton = { TextButton(onClick = { importDialog = false }) { Text("إلغاء", color = p.muted) } }
        )
    }
}

private fun monthlyItemsTotal(): Double {
    val d = Store.data
    val base = Engine.incomeBase(d)
    val now = LocalDate.now()
    return d.items.filter { !it.paused }.sumOf { Engine.monthTotal(it, now, base) }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.padding(top = 16.dp)) {
        Text(title, color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .background(p.card, RoundedCornerShape(20.dp))
                .padding(vertical = 4.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsRow(icon: String, title: String, sub: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(p.card2, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 15.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontSize = 14.sp)
            Text(sub, color = p.muted, fontSize = 11.sp)
        }
        Text("›", color = p.muted, fontSize = 18.sp)
    }
}

@Composable
private fun EditorOverlay(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        // السكريم طبقة لوحدها، مش أب للشيت
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClose() }
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .background(LocalPalette.current.bg2, RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                // بيمسك اللمس جوه الشيت، فمش بيوصل للسكريم
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = LocalPalette.current.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    Modifier
                        .size(40.dp)
                        .background(LocalPalette.current.card2, RoundedCornerShape(50))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) { Text("✕", color = LocalPalette.current.muted, fontSize = 14.sp) }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp),
                content = content
            )
        }
    }
}

// ---------------- المحافظ ----------------

@Composable
private fun WalletsEditor(onClose: () -> Unit, onToast: (String) -> Unit) {
    val p = LocalPalette.current
    var editing by remember { mutableStateOf<Wallet?>(null) }
    var creating by remember { mutableStateOf(false) }
    var transferOpen by remember { mutableStateOf(false) }

    EditorOverlay(if (editing != null || creating) "محفظة" else "المحافظ", onClose = onClose) {
        if (editing != null || creating) {
            WalletForm(
                wallet = editing,
                onDone = { editing = null; creating = false; onToast("تم الحفظ") },
                onCancel = { editing = null; creating = false },
                onDelete = {
                    editing?.let { Store.deleteWallet(it.id) }
                    editing = null
                    onToast("تم حذف المحفظة")
                }
            )
        } else {
            Store.data.wallets.forEach { w ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(p.card, RoundedCornerShape(14.dp))
                        .clickable { editing = w }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(w.emoji, fontSize = 16.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(w.name, color = p.text, fontSize = 14.sp)
                        Text(
                            "${w.kind.label()} · ${money(w.balance)} ج.م" + if (w.ignore) " · متجاهلة" else "",
                            color = p.muted,
                            fontSize = 11.sp
                        )
                    }
                    Text("›", color = p.muted)
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(10.dp))
            GhostButton("＋ محفظة جديدة") { creating = true }
            Spacer(Modifier.height(8.dp))
            GhostButton("⇄ تحويل بين محفظتين") { transferOpen = true }
        }
    }

    if (transferOpen) {
        AddSheet(initialKind = AddKind.transfer, onClose = { transferOpen = false }, onSaved = {
            transferOpen = false
            onToast(it)
        })
    }
}

@Composable
private fun WalletForm(
    wallet: Wallet?,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val p = LocalPalette.current
    var name by remember { mutableStateOf(wallet?.name ?: "") }
    var balance by remember { mutableStateOf(wallet?.balance?.let { money(it, group = false) } ?: "") }
    var kind by remember { mutableStateOf(wallet?.kind ?: WalletKind.cash) }
    var emoji by remember { mutableStateOf(wallet?.emoji ?: "💵") }
    var ignore by remember { mutableStateOf(wallet?.ignore ?: false) }
    val emojis = listOf("💵", "💳", "🏦", "📱", "🏺", "⭐", "👛", "🧾")

    Column {
        AppField(name, { name = it }, "اسم المحفظة", autoFocus = true)
        Spacer(Modifier.height(10.dp))
        NumField(balance, { balance = it }, "الرصيد الحالي")
        Spacer(Modifier.height(12.dp))
        Muted("النوع", 12)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WalletKind.values().forEach { k ->
                SelectChip(k.label(), k.emoji(), kind == k, p.mint) {
                    kind = k
                    emoji = k.emoji()
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Muted("الأيقونة", 12)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            emojis.forEach { e ->
                Box(
                    Modifier
                        .background(if (emoji == e) p.mint.copy(alpha = 0.2f) else p.card2, RoundedCornerShape(12.dp))
                        .clickable { emoji = e }
                        .padding(10.dp)
                ) { Text(e, fontSize = 16.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("تجاهل من الحسبة", color = p.text, fontSize = 14.sp)
                Muted("زي محفظة التحويش: رصيدها مش بيتحسب في اليومي", 11)
            }
            M3Switch(checked = ignore, onCheckedChange = { ignore = it })
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton(if (wallet == null) "أضف المحفظة" else "حفظ") {
            val value = parseMoney(balance) ?: 0.0
            if (name.isBlank()) return@PrimaryButton
            if (wallet == null) {
                Store.addWallet(name.trim(), value, ignore, kind, emoji)
            } else {
                wallet.name = name.trim()
                wallet.balance = value
                wallet.ignore = ignore
                wallet.kind = kind
                wallet.emoji = emoji
                Store.updateWallet(wallet)
            }
            onDone()
        }
        if (wallet != null && Store.data.wallets.size > 1) {
            Spacer(Modifier.height(8.dp))
            Text(
                "حذف المحفظة",
                color = p.red,
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clickable { onDelete() }.padding(vertical = 10.dp)
            )
        }
    }
}

// ---------------- الفئات ----------------

@Composable
private fun CategoriesEditor(onClose: () -> Unit, onToast: (String) -> Unit) {
    val p = LocalPalette.current
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("✨") }
    val emojis = listOf("🍔", "☕", "🚌", "🛒", "🎬", "👕", "💊", "🎁", "📚", "🏠", "✨")

    EditorOverlay("الفئات", onClose = onClose) {
        Store.data.categories.forEach { c ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(p.card, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(c.emoji, fontSize = 15.sp)
                Spacer(Modifier.width(10.dp))
                Text(c.name, color = p.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(
                    "حذف",
                    color = p.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        Store.deleteCategory(c.id)
                        onToast("تم حذف الفئة")
                    }
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(12.dp))
        AppField(name, { name = it }, "اسم فئة جديدة", autoFocus = false)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            emojis.forEach { e ->
                Box(
                    Modifier
                        .background(if (emoji == e) p.mint.copy(alpha = 0.2f) else p.card2, RoundedCornerShape(12.dp))
                        .clickable { emoji = e }
                        .padding(10.dp)
                ) { Text(e, fontSize = 16.sp) }
            }
        }
        Spacer(Modifier.height(10.dp))
        PrimaryButton("أضف الفئة") {
            if (name.isNotBlank()) {
                Store.addCategory(name.trim(), emoji, 0xFF2DE1A0.toInt())
                name = ""
                onToast("تمت إضافة الفئة")
            }
        }
    }
}

// ---------------- المصاريف المتكررة ----------------

@Composable
private fun ItemsEditor(onClose: () -> Unit, onToast: (String) -> Unit) {
    val p = LocalPalette.current
    var editing by remember { mutableStateOf<RecurringItem?>(null) }
    var creating by remember { mutableStateOf(false) }
    val base = Engine.incomeBase(Store.data)
    val now = LocalDate.now()

    EditorOverlay(if (editing != null || creating) "بند متكرر" else "المصاريف المتكررة", onClose = onClose) {
        if (editing != null || creating) {
            ItemForm(
                item = editing,
                onDone = { editing = null; creating = false; onToast("تم الحفظ") },
                onDelete = {
                    editing?.let { Store.deleteItem(it.id) }
                    editing = null
                    onToast("تم حذف البند")
                }
            )
        } else {
            Store.data.items.forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(p.card, RoundedCornerShape(14.dp))
                        .clickable { editing = item }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, color = p.text, fontSize = 14.sp)
                        Text(
                            "${item.classLabel()} · ${item.freqLabel()}" + if (item.paused) " · موقوف" else "",
                            color = p.muted,
                            fontSize = 11.sp
                        )
                        val next = Engine.nextOccurrence(item, LocalDate.now())
                        if (next != null) {
                            Text(
                                "الجاي: ${next.dayOfMonth}/${next.monthValue}",
                                color = p.cyan,
                                fontSize = 10.sp
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            if (item.percent) "${money(item.amount)}٪" else money(item.amount),
                            color = p.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("${money(Engine.monthTotal(item, now, base))} / شهر", color = p.muted, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(10.dp))
            GhostButton("＋ بند جديد") { creating = true }
        }
    }
}

@Composable
internal fun ItemForm(item: RecurringItem?, onDone: () -> Unit, onDelete: () -> Unit) {
    val p = LocalPalette.current
    var name by remember { mutableStateOf(item?.name ?: "") }
    var amount by remember { mutableStateOf(item?.amount?.let { money(it, group = false) } ?: "") }
    var percent by remember { mutableStateOf(item?.percent ?: false) }
    var cls by remember { mutableStateOf(item?.cls ?: ItemClass.daily) }
    var freq by remember { mutableStateOf(item?.freq ?: RecurFreq.daily) }
    var dayOfMonth by remember { mutableStateOf(item?.dayOfMonth?.toString() ?: "1") }
    var intervalN by remember { mutableStateOf(item?.intervalN?.toString() ?: "3") }
    var intervalUnit by remember { mutableStateOf(item?.intervalUnit ?: IntervalUnit.weeks) }
    var weekdays by remember { mutableStateOf(item?.weekdays?.toMutableList() ?: mutableListOf(1, 2, 3, 4, 7)) }
    var walletId by remember { mutableStateOf(item?.walletId ?: Store.data.mainWallet.id) }
    var toWalletId by remember { mutableStateOf(item?.toWalletId) }
    var paused by remember { mutableStateOf(item?.paused ?: false) }
    val base = Engine.incomeBase(Store.data)
    val parsed = parseMoney(amount)
    val resolved = if (percent) (base * (parsed ?: 0.0) / 100.0) else (parsed ?: 0.0)

    Column {
        AppField(name, { name = it }, "اسم البند", autoFocus = true)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("مبلغ ثابت", "💵", !percent, p.mint) { percent = false }
            SelectChip("نسبة من المرتب", "٪", percent, p.mint) { percent = true }
        }
        Spacer(Modifier.height(10.dp))
        // التركيز يبدأ على اسم البند مش على المبلغ
        NumField(amount, { amount = it }, if (percent) "النسبة ٪" else "المبلغ", autoFocus = false)
        if (percent) {
            Spacer(Modifier.height(6.dp))
            Text(
                "= ${money(resolved)} ج.م من مرتب ${money(base)}",
                color = p.mint,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        Muted("التصنيف", 12)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ItemClass.values().forEach { c ->
                SelectChip(c.label2(), null, cls == c, p.mint) { cls = c }
            }
        }
        Spacer(Modifier.height(12.dp))
        Muted("التكرار", 12)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                RecurFreq.daily to "كل يوم",
                RecurFreq.weekdays to "أيام محددة",
                RecurFreq.monthly to "شهري",
                RecurFreq.everyTwoWeeks to "كل أسبوعين",
                RecurFreq.everyN to "كل N"
            ).forEach { (f, label) ->
                SelectChip(label, null, freq == f, p.cyan) { freq = f }
            }
        }
        if (freq == RecurFreq.weekdays) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..7).forEach { d ->
                    SelectChip(arabicWeekdays[d - 1], null, weekdays.contains(d), p.cyan) {
                        weekdays = (if (weekdays.contains(d)) weekdays - d else (weekdays + d).sorted()).toMutableList()
                    }
                }
            }
        }
        if (freq == RecurFreq.monthly) {
            Spacer(Modifier.height(8.dp))
            NumField(dayOfMonth, { dayOfMonth = it }, "يوم الشهر", decimal = false, autoFocus = false)
        }
        if (freq == RecurFreq.everyN) {
            Spacer(Modifier.height(8.dp))
            NumField(intervalN, { intervalN = it }, "كل كام مرة", decimal = false, autoFocus = false)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    IntervalUnit.days to "يوم",
                    IntervalUnit.weeks to "أسبوع",
                    IntervalUnit.months to "شهر"
                ).forEach { (u, label) ->
                    SelectChip(label, null, intervalUnit == u, p.cyan) { intervalUnit = u }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Muted("المحفظة", 12)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Store.data.wallets.forEach { w ->
                SelectChip("${w.emoji} ${w.name}", null, walletId == w.id, p.mint) { walletId = w.id }
            }
        }
        if (cls == ItemClass.savings) {
            Spacer(Modifier.height(12.dp))
            Muted("تتحول لمحفظة", 12)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Store.data.wallets.forEach { w ->
                    SelectChip("${w.emoji} ${w.name}", null, toWalletId == w.id, p.cyan) { toWalletId = w.id }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("موقوف", color = p.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
            M3Switch(checked = paused, onCheckedChange = { paused = it })
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(if (item == null) "أضف البند" else "حفظ") {
            val value = parseMoney(amount) ?: 0.0
            if (name.isBlank() || value <= 0) return@PrimaryButton
            val target = if (cls == ItemClass.savings) (toWalletId ?: Store.data.wallets.firstOrNull { it.id != walletId }?.id) else null
            if (item == null) {
                Store.addItem(
                    RecurringItem(
                        id = newId("r"),
                        name = name.trim(),
                        amount = value,
                        walletId = walletId,
                        toWalletId = target,
                        categoryId = Store.data.categories.firstOrNull { it.name.contains("مواصلات") }?.id,
                        cls = cls,
                        freq = freq,
                        weekdays = weekdays,
                        dayOfMonth = dayOfMonth.toIntOrNull() ?: 1,
                        intervalN = intervalN.toIntOrNull() ?: 1,
                        intervalUnit = intervalUnit,
                        anchor = LocalDate.now(),
                        startDate = LocalDate.now(),
                        percent = percent,
                        paused = paused
                    )
                )
            } else {
                item.name = name.trim()
                item.amount = value
                item.percent = percent
                item.cls = cls
                item.freq = freq
                item.weekdays = weekdays
                item.dayOfMonth = dayOfMonth.toIntOrNull() ?: 1
                item.intervalN = intervalN.toIntOrNull() ?: 1
                item.intervalUnit = intervalUnit
                item.walletId = walletId
                item.toWalletId = target
                item.paused = paused
                Store.updateItem(item)
            }
            onDone()
        }
        if (item != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "حذف البند",
                color = p.red,
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clickable { onDelete() }.padding(vertical = 10.dp)
            )
        }
    }
}

private fun ItemClass.label2(): String = when (this) {
    ItemClass.daily -> "اختياري (لما تأكده)"
    ItemClass.reserved -> "محجوز (بيتخصم)"
    ItemClass.savings -> "تحويش"
}

// ---------------- المرتب ----------------

@Composable
private fun IncomeEditor(onClose: () -> Unit, onToast: (String) -> Unit) {
    val p = LocalPalette.current
    val income = Store.data.income
    var amount by remember { mutableStateOf(income.amount.let { money(it, group = false) }) }
    var payDay by remember { mutableStateOf(income.payDay.toString()) }
    var freq by remember { mutableStateOf(income.freq) }
    var walletId by remember { mutableStateOf(income.walletId ?: Store.data.mainWallet.id) }

    EditorOverlay("المرتب", onClose = onClose) {
        NumField(amount, { amount = it }, "مبلغ المرتب")
        Spacer(Modifier.height(10.dp))
        Muted("التكرار", 12)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                IncomeFreq.monthly to "شهري",
                IncomeFreq.weekly to "أسبوعي",
                IncomeFreq.daily to "يومي"
            ).forEach { (f, label) -> SelectChip(label, null, freq == f, p.mint) { freq = f } }
        }
        if (freq == IncomeFreq.monthly) {
            Spacer(Modifier.height(10.dp))
            NumField(payDay, { payDay = it }, "يوم القبض", decimal = false, autoFocus = false)
        }
        Spacer(Modifier.height(12.dp))
        Muted("بتنزل في محفظة", 12)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Store.data.wallets.forEach { w ->
                SelectChip("${w.emoji} ${w.name}", null, walletId == w.id, p.mint) { walletId = w.id }
            }
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton("حفظ") {
            income.amount = parseMoney(amount) ?: 0.0
            income.payDay = (payDay.toIntOrNull() ?: 1).coerceIn(1, 31)
            income.freq = freq
            income.walletId = walletId
            Store.bump()
            onToast("تم حفظ المرتب")
            onClose()
        }
    }
}
