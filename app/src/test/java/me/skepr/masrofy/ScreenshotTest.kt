package me.skepr.masrofy

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import me.skepr.masrofy.data.*
import me.skepr.masrofy.ui.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @Before
    fun seed() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Store.init(ctx)
        val d = Store.data
        d.onboarded = true
        if (d.wallets.isEmpty()) {
            Store.addWallet("كاش", 3200.0, false, WalletKind.cash, "💵")
            Store.addWallet("فودافون كاش", 1500.0, false, WalletKind.mobile, "📱")
            Store.addWallet("حساب بنكي", 2600.0, false, WalletKind.bank, "🏦")
            Store.addWallet("تحويش", 5000.0, true, WalletKind.savings, "🏺")
            d.income.amount = 9000.0
            d.income.payDay = 1
            d.income.walletId = d.wallets[2].id
            val today = LocalDate.now()
            d.items.add(
                RecurringItem(
                    id = "tr", name = "مواصلات", amount = 20.0, walletId = d.wallets[0].id,
                    cls = ItemClass.daily, freq = RecurFreq.weekdays,
                    weekdays = mutableListOf(7, 1, 2, 3, 4), anchor = today, startDate = today
                )
            )
            d.items.add(
                RecurringItem(
                    id = "gym", name = "جيم", amount = 300.0, walletId = d.wallets[0].id,
                    cls = ItemClass.reserved, freq = RecurFreq.monthly, dayOfMonth = 25,
                    anchor = today, startDate = today
                )
            )
            d.items.add(
                RecurringItem(
                    id = "net", name = "نت البيت", amount = 150.0, walletId = d.wallets[2].id,
                    cls = ItemClass.reserved, freq = RecurFreq.monthly, dayOfMonth = 28,
                    anchor = today, startDate = today
                )
            )
            Store.addExpense(45.0, d.wallets[0].id, "cat-coffee", "قهوة الصبح", today)
            Store.addExpense(30.0, d.wallets[0].id, "cat-transport", "مواصلات", today.minusDays(1))
            Store.addExpense(120.0, d.wallets[1].id, "cat-food", "غدا", today.minusDays(1))
            Store.addExpense(65.0, d.wallets[0].id, "cat-grocery", "بقالة", today.minusDays(2))
        }
    }

    private fun shot(
        name: String,
        heightPx: Int = 2340,
        content: @androidx.compose.runtime.Composable () -> Unit
    ) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            MasrofyTheme(dark = true) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .background(me.skepr.masrofy.ui.LocalPalette.current.bg)
                    ) { content() }
                }
            }
        }
        ShadowLooper.idleMainLooper()
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        val view: View = activity.window.decorView
        val w = 1080
        val h = heightPx
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        ShadowLooper.idleMainLooper()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(File("/downloads/$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun home() = shot("shot_home") { AppRoot() }

    // نفس الشاشة على طول أكبر، عشان يبان آخر حركة والمساحة تحتها
    @Test
    fun homeFull() = shot("shot_home_full", 3120) { AppRoot() }

    @Test
    fun addSheet() = shot("shot_add") { AddSheet(onClose = {}, onSaved = {}) }

    @Test
    fun reports() = shot("shot_reports") { ReportsScreen() }

    @Test
    fun settings() = shot("shot_settings") { SettingsScreen(onToast = {}) }

    // الدايرة العائمة زي انجاز: في الراحة، وفي وضع الخمول على حد الشاشة
    @Test
    fun bubbleRest() = bubbleShot("shot_bubble_rest", idle = false)

    @Test
    fun bubbleIdle() = bubbleShot("shot_bubble_idle", idle = true)

    private fun bubbleShot(name: String, idle: Boolean) {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val density = ctx.resources.displayMetrics.density
        val size = (58 * density).toInt()
        val w = (360 * density).toInt()
        val h = (200 * density).toInt()
        val root = android.widget.FrameLayout(ctx)
        root.setBackgroundColor(android.graphics.Color.parseColor("#EDEFF3"))
        val bubble = me.skepr.masrofy.overlay.FloatingService.bubbleView(ctx)
        val lp = android.widget.FrameLayout.LayoutParams(size, size)
        if (idle) {
            lp.gravity = android.view.Gravity.TOP or android.view.Gravity.END
            lp.marginEnd = -(size / 2)
            lp.topMargin = (h - size) / 2
            bubble.scaleX = 0.78f
            bubble.scaleY = 0.78f
            bubble.alpha = 0.55f
        } else {
            lp.gravity = android.view.Gravity.CENTER
        }
        root.addView(bubble, lp)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        FileOutputStream(File("/downloads/$name.png")).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    // شيت البند المتكرر: خانة الاسم لازم تفتح كيبورد نصوص
    @Test
    fun itemForm() = shot("shot_item_form") { ItemForm(null, {}, {}) }
}
