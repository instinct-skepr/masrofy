package me.skepr.masrofy

import android.app.Application
import me.skepr.masrofy.data.Store
import me.skepr.masrofy.notify.Reminders

class MasrofyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Reminders.reschedule(this)
        me.skepr.masrofy.notify.DueScheduler.reschedule(this)
    }
}
