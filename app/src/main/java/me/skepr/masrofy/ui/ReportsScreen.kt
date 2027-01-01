package me.skepr.masrofy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.skepr.masrofy.data.Store
import me.skepr.masrofy.data.arabicMonths
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.money
import java.time.LocalDate

@Composable
fun ReportsScreen() {
    val p = LocalPalette.current
    val today = LocalDate.now()
    val stats = Engine.monthStats(Store.data, today)
    val maxCat = stats.byCategory.maxOfOrNull { it.second } ?: 1.0

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 28.dp)
    ) {
        item {
            Text("التقارير", color = p.text, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Muted("شهر ${arabicMonths[today.monthValue - 1]} ${today.year}", 12)
            Spacer(Modifier.height(14.dp))
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryCard("اتصرف", money(stats.spent), p.red, Modifier.weight(1f))
                SummaryCard("دخل", money(stats.income), p.mint, Modifier.weight(1f))
                SummaryCard("تحويش", money(stats.saved), p.violet, Modifier.weight(1f))
            }
        }

        item {
            SectionHeader("آخر ٧ أيام")
            CardBox(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    BarsChart(
                        values = stats.last7.map { (d, v) -> "${d.dayOfMonth}" to v },
                        accent = p.mint
                    )
                }
            }
        }

        item {
            SectionHeader("المستحق الشهر ده")
            UpcomingCalendar()
        }

        item { SectionHeader("أكبر الفئات") }

        if (stats.byCategory.isEmpty()) {
            item {
                CardBox(Modifier.fillMaxWidth()) {
                    Text(
                        "مفيش مصاريف الشهر ده.",
                        color = p.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(stats.byCategory.size) { i ->
                val (cat, value) = stats.byCategory[i]
                val color = cat?.let { Color(it.color) } ?: p.muted
                Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(cat?.emoji ?: "✨", fontSize = 14.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(cat?.name ?: "تاني", color = p.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(money(value), color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    RatioBar((value / maxCat).toFloat(), color)
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(
        modifier
            .background(accent.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = accent, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = p.muted, fontSize = 11.sp)
    }
}


/** تقويم الشهر بالبنود المستحقة + أقرب الميعادات الجاية */
@Composable
fun UpcomingCalendar() {
    val p = LocalPalette.current
    val data = Store.data
    val base = Engine.incomeBase(data)
    val today = LocalDate.now()
    val monthStart = today.withDayOfMonth(1)
    val monthEnd = today.withDayOfMonth(today.lengthOfMonth())

    val perDay = HashMap<Int, Double>()
    for (item in data.items) {
        if (item.paused) continue
        for (day in Engine.occurrencesBetween(item, monthStart, monthEnd)) {
            perDay[day.dayOfMonth] = (perDay[day.dayOfMonth] ?: 0.0) + item.resolve(base)
        }
    }

    val cells = ArrayList<Int?>()
    val lead = monthStart.dayOfWeek.value % 7 // الأحد = ٠
    repeat(lead) { cells.add(null) }
    for (d in 1..today.lengthOfMonth()) cells.add(d)
    while (cells.size % 7 != 0) cells.add(null)

    CardBox(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth()) {
                listOf("أحد", "اتنين", "تلات", "أربع", "خميس", "جمعة", "سبت").forEach { d ->
                    Text(d, color = p.muted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    week.forEach { day ->
                        Box(
                            Modifier
                                .weight(1f)
                                .height(36.dp)
                                .background(
                                    when {
                                        day == null -> Color.Transparent
                                        day == today.dayOfMonth -> p.mint.copy(alpha = 0.18f)
                                        perDay.containsKey(day) -> p.card2
                                        else -> Color.Transparent
                                    },
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day != null) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "$day",
                                        color = if (day == today.dayOfMonth) p.mint else p.text,
                                        fontSize = 12.sp,
                                        fontWeight = if (day == today.dayOfMonth) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (perDay.containsKey(day)) {
                                        Box(Modifier.size(4.dp).background(p.cyan, RoundedCornerShape(50)))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val upcoming = data.items
                .filter { !it.paused }
                .mapNotNull { item ->
                    val next = Engine.nextOccurrence(item, today) ?: return@mapNotNull null
                    Triple(item, next, item.resolve(base))
                }
                .sortedBy { it.second }
                .take(5)
            if (upcoming.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                Spacer(Modifier.height(8.dp))
                upcoming.forEach { (item, next, amount) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${next.dayOfMonth}/${next.monthValue}",
                            color = p.cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(item.name, color = p.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(money(amount), color = p.muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
