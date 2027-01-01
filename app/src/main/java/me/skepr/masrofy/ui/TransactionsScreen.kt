package me.skepr.masrofy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.skepr.masrofy.data.Store
import me.skepr.masrofy.data.Txn
import me.skepr.masrofy.engine.Engine
import me.skepr.masrofy.money.money

@Composable
fun TransactionsScreen(onEdit: (Txn) -> Unit) {
    val p = LocalPalette.current
    val txns = Store.data.txns.sortedWith(compareByDescending<Txn> { it.date }.thenByDescending { it.id })

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 28.dp)
    ) {
        item {
            Text("الحركات", color = p.text, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Muted("كل الصرف والدخل والتحويلات", 12)
            Spacer(Modifier.height(12.dp))
        }

        if (txns.isEmpty()) {
            item {
                CardBox(Modifier.fillMaxWidth()) {
                    Text(
                        "مفيش حركات لسه.",
                        color = p.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    )
                }
            }
        }

        val grouped = txns.groupBy { it.date }
        grouped.forEach { (date, list) ->
            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(Engine.dayLabel(date), color = p.muted, fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${date.dayOfMonth}/${date.monthValue}",
                        color = p.line,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.weight(1f))
                    val dayTotal = list.filter { it.type == me.skepr.masrofy.data.TxType.expense }.sumOf { it.amount }
                    if (dayTotal > 0) {
                        Text("-${money(dayTotal)}", color = p.muted, fontSize = 12.sp)
                    }
                }
            }
            items(list) { t ->
                TxnRow(t) { onEdit(t) }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
