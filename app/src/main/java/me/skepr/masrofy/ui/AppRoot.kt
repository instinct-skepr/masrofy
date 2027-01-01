package me.skepr.masrofy.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import me.skepr.masrofy.data.Store
import me.skepr.masrofy.data.Txn
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.overlay.FloatingService
import java.time.LocalDate

@Composable
fun AppRoot() {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val rev by Store.rev.collectAsState()
    var tab by remember { mutableStateOf(0) }
    var addKind by remember { mutableStateOf<AddKind?>(null) }
    var editing by remember { mutableStateOf<Txn?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var askOverlay by remember { mutableStateOf(false) }
    var askedOverlay by remember { mutableStateOf(false) }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2400)
            toast = null
        }
    }

    LaunchedEffect(rev) {
        if (Store.data.onboarded && !askedOverlay && !FloatingService.hasPermission(ctx)) {
            askedOverlay = true
            askOverlay = true
        }
    }

    // أي إعادة تركيب بتحسب الحد من جديد
    val allowance = remember(rev) { Engine.compute(Store.data, LocalDate.now()) }

    if (!Store.data.onboarded) {
        OnboardingScreen(onDone = {
            if (FloatingService.hasPermission(ctx)) FloatingService.start(ctx)
        })
        return
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
      Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
        when (tab) {
            0 -> HomeScreen(
                allowance = allowance,
                onAdd = { addKind = it },
                onEdit = { editing = it },
                onOpenWallet = { addKind = AddKind.transfer },
                onOpenSettings = { tab = 3 },
                onConfirmIncome = { Store.confirmIncome(); toast = "تم تسجيل المرتب" },
                onSeeAll = { tab = 1 }
            )
            1 -> TransactionsScreen(onEdit = { editing = it })
            2 -> ReportsScreen()
            else -> SettingsScreen(onToast = { toast = it })
        }

        }
        // شريط التنقّل في سْلوت لوحده تحت المحتوى، مش فوقه
        val covered = Ui.sheetOpen || addKind != null || editing != null
        if (!covered) {
            NavPill(
                tab,
                onSelect = { tab = it },
                onAdd = { addKind = AddKind.expense },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
      }

        toast?.let { msg ->
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
                    .background(p.card2, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(msg, color = p.text, fontSize = 13.sp)
            }
        }
    }

    val kind = addKind
    LaunchedEffect(kind != null || editing != null) {
        Ui.markSheet(kind != null || editing != null)
    }
    androidx.activity.compose.BackHandler(enabled = addKind != null || editing != null) {
        addKind = null
        editing = null
    }

    if (kind != null) {
        AddSheet(
            initialKind = kind,
            onClose = { addKind = null },
            onSaved = { toast = it; addKind = null }
        )
    }
    val edit = editing
    if (edit != null) {
        AddSheet(
            editing = edit,
            initialKind = when (edit.type) {
                me.skepr.masrofy.data.TxType.expense -> AddKind.expense
                me.skepr.masrofy.data.TxType.income -> AddKind.income
                me.skepr.masrofy.data.TxType.transfer -> AddKind.transfer
            },
            onClose = { editing = null },
            onSaved = { toast = it; editing = null }
        )
    }

    if (askOverlay) {
        AlertDialog(
            onDismissRequest = { askOverlay = false },
            containerColor = p.card,
            title = { Text("الدائرة العائمة", color = p.text, fontSize = 16.sp) },
            text = {
                Text(
                    "عشان الدائرة تفضل ظاهرة فوق كل التطبيقات وتسجّل مصروف في ثانية، مصروفي محتاج إذن «العرض فوق التطبيقات». الإذن ده بيستخدم للدائرة بس.",
                    color = p.muted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askOverlay = false
                    try {
                        ctx.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + ctx.packageName)
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                    }
                }) { Text("افتح الإعدادات", color = p.mint) }
            },
            dismissButton = {
                TextButton(onClick = { askOverlay = false }) { Text("بعدين", color = p.muted) }
            }
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NavPill(selected: Int, onSelect: (Int) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val items = listOf(
        Triple("⌂", "الرئيسية", 0),
        Triple("⇅", "الحركات", 1),
        Triple("◔", "التقارير", 2),
        Triple("⚙", "الإعدادات", 3)
    )
    androidx.compose.material3.ShortNavigationBar(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 12.dp, top = 6.dp, start = 22.dp, end = 22.dp)
            .clip(RoundedCornerShape(30.dp)),
        containerColor = p.card
    ) {
        items.forEach { (icon, label, index) ->
            androidx.compose.material3.ShortNavigationBarItem(
                selected = index == selected,
                onClick = { onSelect(index) },
                icon = { Text(icon, fontSize = 18.sp) },
                label = { Text(label, fontSize = 10.sp) }
            )
        }
        Box(
            Modifier
                .padding(start = 6.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                .size(44.dp)
                .background(LocalPalette.current.mint, CircleShape)
                .clickable { onAdd() },
            contentAlignment = Alignment.Center
        ) {
            Text("+", color = Color(0xFF04120D), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
