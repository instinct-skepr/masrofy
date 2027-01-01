package me.skepr.masrofy

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import me.skepr.masrofy.data.Store
import me.skepr.masrofy.data.ThemeMode2
import me.skepr.masrofy.notify.Reminders
import me.skepr.masrofy.overlay.FloatingService
import me.skepr.masrofy.ui.AppRoot
import me.skepr.masrofy.ui.MasrofyTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Reminders.ensureChannels(this)
        askNotifications()
        setContent {
            val theme = Store.data.settings.theme
            val dark = when (theme) {
                ThemeMode2.dark -> true
                ThemeMode2.light -> false
                ThemeMode2.system -> isSystemInDarkTheme()
            }
            MasrofyTheme(dark = dark) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AppRoot()
                }
            }
        }
    }

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 41)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Store.refresh()
        me.skepr.masrofy.notify.DueScheduler.reschedule(this)
        if (Store.data.onboarded && FloatingService.hasPermission(this) && !FloatingService.running) {
            try {
                FloatingService.start(this)
            } catch (_: Exception) {
            }
        }
    }
}

/** شيت الإضافة فوق أي تطبيق */
class AddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // بلور خلفية الشيت (أندرويد ١٢+). لو النظام رفضه بيفضل السكريم الغامق.
            try {
                window.setBackgroundBlurRadius((24 * resources.displayMetrics.density).toInt())
            } catch (_: Exception) {
            }
        }
        setContent {
            MasrofyTheme(dark = true) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    me.skepr.masrofy.ui.AddSheet(
                        onClose = { finish() },
                        onSaved = { finish() }
                    )
                }
            }
        }
    }
}
