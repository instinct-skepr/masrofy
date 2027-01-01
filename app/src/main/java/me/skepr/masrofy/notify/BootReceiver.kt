package me.skepr.masrofy.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import me.skepr.masrofy.data.Store
import me.skepr.masrofy.overlay.FloatingService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Reminders.reschedule(context)
        if (Store.data.onboarded && FloatingService.hasPermission(context)) {
            try {
                FloatingService.start(context)
            } catch (_: Exception) {
            }
        }
    }
}
