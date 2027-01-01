package me.skepr.masrofy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.skepr.masrofy.data.*
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.money
import me.skepr.masrofy.money.parseMoney
import java.time.LocalDate

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val p = LocalPalette.current
    var step by remember { mutableStateOf(0) }

    // خطوة ١: المحافظ — بننشئها مرة واحدة
    LaunchedEffect(Unit) {
        if (Store.data.wallets.isEmpty()) {
            Store.addWallet("كاش", 0.0, false, WalletKind.cash, "💵")
            Store.addWallet("فودافون كاش", 0.0, false, WalletKind.mobile, "📱")
            Store.addWallet("حساب بنكي", 0.0, false, WalletKind.bank, "🏦")
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(28.dp))

        // نقاط التقدم
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(6) { i ->
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .height(5.dp)
                        .width(if (i == step) 26.dp else 14.dp)
                        .background(
                            if (i <= step) p.mint else p.line,
                            RoundedCornerShape(50)
                        )
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        when (step) {
            0 -> WelcomeStep()
            1 -> WalletsStep()
            2 -> SalaryStep()
            3 -> FixedStep()
            4 -> DailyStep()
            5 -> SavingsStep()
            6 -> PreviewStep()
        }

        Spacer(Modifier.height(20.dp))
        PrimaryButton(if (step == 6) "ابدأ" else "التالي") {
            if (step == 6) {
                Store.finishOnboarding()
                onDone()
            } else {
                step += 1
            }
        }
        if (step > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                "رجوع",
                color = p.muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable { step -= 1 }.padding(8.dp)
            )
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun StepTitle(title: String, sub: String) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(sub, color = p.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun WelcomeStep() {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Text("أهلًا بيك في مصروفي", color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            "هنسألك ٦ أسئلة سريعة وبعدها هتعرف تصرف كام النهاردة بالظبط.",
            color = p.muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(40.dp))
        Box(
            Modifier
                .size(120.dp)
                .background(Brush.verticalGradient(listOf(p.mint, Color(0xFF12A87B))), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text("👛", fontSize = 46.sp) }
        Spacer(Modifier.height(20.dp))
        Text("فلوسك تحت السيطرة", color = p.mint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun WalletsStep() {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        StepTitle("فلوسك فين؟", "اكتب اللي في كل محفظة دلوقتي")
        Spacer(Modifier.height(20.dp))
        Store.data.wallets.forEach { w ->
            CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(w.emoji, fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(w.name, color = p.text, fontSize = 14.sp)
                        Text(w.kind.label(), color = p.muted, fontSize = 10.sp)
                    }
                }
                var value by remember(w.id) { mutableStateOf(if (w.balance > 0) money(w.balance, group = false) else "") }
                Box(Modifier.padding(horizontal = 14.dp).padding(bottom = 12.dp)) {
                    NumField(value, {
                        value = it
                        parseMoney(it)?.let { v -> w.balance = v; Store.updateWallet(w) }
                    }, "الرصيد", autoFocus = false)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Muted("ممكن تعدل المحافظ وتضيف غيرها من الإعدادات في أي وقت.", 11)
    }
}

@Composable
private fun SalaryStep() {
    val p = LocalPalette.current
    var amount by remember { mutableStateOf(if (Store.data.income.amount > 0) money(Store.data.income.amount, group = false) else "") }
    var payDay by remember { mutableStateOf(Store.data.income.payDay.toString()) }
    Column(Modifier.fillMaxWidth()) {
        StepTitle("مرتبك كام؟", "وبتقبض يوم كام في الشهر")
        Spacer(Modifier.height(20.dp))
        NumField(amount, {
            amount = it
            parseMoney(it)?.let { v -> Store.data.income.amount = v; Store.bump() }
        }, "مبلغ المرتب")
        Spacer(Modifier.height(10.dp))
        NumField(payDay, {
            payDay = it
            (it.toIntOrNull())?.let { v -> Store.data.income.payDay = v.coerceIn(1, 31); Store.bump() }
        }, "يوم القبض (١-٣١)", decimal = false)
        Spacer(Modifier.height(10.dp))
        Muted("المرتب بيتحسب دخل متوقع لحد ما تأكد إنه وصل، وساعتها بيتضاف للمحفظة.", 11)
    }
}

@Composable
private fun FixedStep() {
    val p = LocalPalette.current
    val presets = remember { listOf("جيم" to 300.0, "نت البيت" to 150.0, "الباقة" to 100.0) }
    Column(Modifier.fillMaxWidth()) {
        StepTitle("المصاريف الثابتة", "جيم، نت، باقة… بتتحجز من الشهر الأول")
        Spacer(Modifier.height(20.dp))
        presets.forEach { (name, def) ->
            var value by remember {
                mutableStateOf(
                    Store.data.items.firstOrNull { it.name == name && it.cls == ItemClass.reserved }
                        ?.amount?.let { money(it, group = false) } ?: ""
                )
            }
            CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, color = p.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("محجوز", color = p.cyan, fontSize = 10.sp)
                }
                Box(Modifier.padding(horizontal = 14.dp).padding(bottom = 12.dp)) {
                    NumField(value, {
                        value = it
                        val v = parseMoney(it) ?: 0.0
                        val existing = Store.data.items.firstOrNull { it.name == name && it.cls == ItemClass.reserved }
                        if (existing == null) {
                            if (v > 0) Store.addItem(
                                RecurringItem(
                                    id = newId("r"), name = name, amount = v,
                                    walletId = Store.data.mainWallet.id,
                                    cls = ItemClass.reserved, freq = RecurFreq.monthly,
                                    dayOfMonth = 5, anchor = LocalDate.now(), startDate = LocalDate.now()
                                )
                            )
                        } else {
                            existing.amount = v
                            Store.updateItem(existing)
                        }
                    }, "المبلغ شهريًا", autoFocus = false)
                }
            }
        }
        Muted("سيبها فاضية لو مش عندك البند.", 11)
    }
}

@Composable
private fun DailyStep() {
    val p = LocalPalette.current
    var value by remember {
        mutableStateOf(
            Store.data.items.firstOrNull { it.cls == ItemClass.daily }?.amount?.let { money(it, group = false) } ?: ""
        )
    }
    Column(Modifier.fillMaxWidth()) {
        StepTitle("مصاريفك اليومية", "زي المواصلات — بتتحسب جوه الحد اليومي")
        Spacer(Modifier.height(20.dp))
        NumField(value, {
            value = it
            val v = parseMoney(it) ?: 0.0
            val existing = Store.data.items.firstOrNull { it.cls == ItemClass.daily }
            if (existing == null) {
                if (v > 0) Store.addItem(
                    RecurringItem(
                        id = newId("r"), name = "مواصلات", amount = v,
                        walletId = Store.data.mainWallet.id,
                        cls = ItemClass.daily, freq = RecurFreq.weekdays,
                        weekdays = mutableListOf(7, 1, 2, 3, 4),
                        anchor = LocalDate.now(), startDate = LocalDate.now()
                    )
                )
            } else {
                existing.amount = v
                Store.updateItem(existing)
            }
        }, "مواصلات في اليوم")
        Spacer(Modifier.height(10.dp))
        Muted("بيظهر لك سؤال كل يوم: صرفت المواصلات؟ لو أيوه بتنزل مصروف عادي وتنقص من المتبقي.", 11)
    }
}

@Composable
private fun SavingsStep() {
    val p = LocalPalette.current
    var value by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("25") }
    Column(Modifier.fillMaxWidth()) {
        StepTitle("التحويش", "مبلغ بيتحول لوحده لمحفظة التحويش")
        Spacer(Modifier.height(20.dp))
        NumField(value, { value = it }, "مبلغ التحويش الشهري")
        Spacer(Modifier.height(10.dp))
        NumField(day, { day = it }, "يوم التحويل", decimal = false)
        Spacer(Modifier.height(10.dp))
        Muted("هنعمل لك محفظة «تحويش» متجاهلة من الحسبة، فلوسها مش بتتحسب معاك في اليومي.", 11)
        Spacer(Modifier.height(14.dp))
        GhostButton("احفظ التحويش") {
            val v = parseMoney(value) ?: 0.0
            if (v > 0) {
                val sav = Store.data.wallets.firstOrNull { it.kind == WalletKind.savings }
                    ?: Store.addWallet("تحويش", 0.0, true, WalletKind.savings, "🏺")
                Store.addItem(
                    RecurringItem(
                        id = newId("r"), name = "تحويش", amount = v,
                        walletId = Store.data.mainWallet.id, toWalletId = sav.id,
                        cls = ItemClass.savings, freq = RecurFreq.monthly,
                        dayOfMonth = (day.toIntOrNull() ?: 25).coerceIn(1, 31),
                        anchor = LocalDate.now(), startDate = LocalDate.now()
                    )
                )
            }
        }
    }
}

@Composable
private fun PreviewStep() {
    val p = LocalPalette.current
    val a = Engine.compute(Store.data, LocalDate.now())
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        StepTitle("خلاص", "ده اللي تقدر تصرفه النهاردة")
        Spacer(Modifier.height(24.dp))
        CardBox(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(money(a.limit), color = p.mint, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                Text("جنيه في اليوم", color = p.muted, fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(money(a.pool), color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("إجمالي المحافظ", color = p.muted, fontSize = 10.sp)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(money(a.reservedUpcoming), color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("محجوز للشهر", color = p.muted, fontSize = 10.sp)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${a.daysLeft}", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("فاضل أيام", color = p.muted, fontSize = 10.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Muted("بعد ما تبدأ، هتلاقي دائرة عائمة فوق كل التطبيقات — دوسة واحدة وتسجّل المصروف.", 11)
    }
}
