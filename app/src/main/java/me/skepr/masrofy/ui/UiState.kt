package me.skepr.masrofy.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import me.skepr.masrofy.overlay.FloatingService

/** حالة واجهة عامة: هل فيه شيت مفتوح؟ (بيخفي شريط التنقل والدائرة) */
object Ui {
    var sheetOpen by mutableStateOf(false)
        private set

    fun markSheet(open: Boolean) {
        if (sheetOpen == open) return
        sheetOpen = open
        FloatingService.hideBubble(open)
    }
}
