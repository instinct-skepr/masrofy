package me.skepr.masrofy.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class DueReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val itemId = intent.getStringExtra("itemId") ?: return
        when (intent.action) {
            ACTION_DUE -> DueScheduler.show(context, itemId)
            ACTION_CONFIRM -> DueScheduler.confirm(context, itemId)
        }
    }

    companion object {
        const val ACTION_DUE = "me.skepr.masrofy.DUE"
        const val ACTION_CONFIRM = "me.skepr.masrofy.DUE_CONFIRM"
    }
}
