package me.skepr.masrofy.overlay

import android.animation.ValueAnimator
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import me.skepr.masrofy.AddActivity
import me.skepr.masrofy.MainActivity
import me.skepr.masrofy.R
import me.skepr.masrofy.notify.Reminders
import me.skepr.masrofy.ui.AddSheet
import me.skepr.masrofy.ui.MasrofyTheme
import kotlin.math.abs
import kotlin.math.max

/**
 * دائرة عائمة فوق كل التطبيقات. ضغطة واحدة تفتح شيت الإضافة **جوه نافذة الأوفرلاي نفسها**،
 * فالتطبيق اللي ورا بيفضل ظاهر، ومفيش activity بتتفتح ومفيش رجوع للتطبيق.
 */
class FloatingService : Service() {

    private lateinit var wm: WindowManager
    private var circle: View? = null
    private var circleParams: WindowManager.LayoutParams? = null

    private var sheetView: ComposeView? = null
    private var sheetOwner: OverlayOwner? = null

    private val handler = Handler(Looper.getMainLooper())
    private var collapsed = false
    private var sideRight = false
    private var sheetOpen = false
    private var animator: ValueAnimator? = null
    private val collapseRunnable = Runnable { collapse() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Reminders.ensureChannels(this)
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        self = this
        running = true
        addCircle()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        self = null
        handler.removeCallbacks(collapseRunnable)
        animator?.cancel()
        closeSheet()
        circle?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
        }
        circle = null
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // مقاسات انجاز ٣.٢ بالحرف
    private val bubbleSize: Int get() = dp(58)
    private val sideGap: Int get() = dp(6)
    private val firstRunGap: Int get() = dp(8)
    private val topGap: Int get() = dp(8)
    private val bottomGap: Int get() = dp(16)

    private fun bubblePrefs() = getSharedPreferences("bubble", MODE_PRIVATE)

    private fun savePos(x: Int, y: Int) {
        bubblePrefs().edit().putInt("bubble_x", x).putInt("bubble_y", y).apply()
    }

    /** المنطقة الآمنة: الشاشة ناقص شرائط النظام وناقص الكيبورد لو مفتوح */
    @Suppress("DEPRECATION")
    private fun safeRect(): Rect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val m = wm.currentWindowMetrics
            val b = m.bounds
            val ins = m.windowInsets
            val bars = ins.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars())
            val ime = ins.getInsets(WindowInsets.Type.ime())
            val bottom = max(bars.bottom, ime.bottom)
            val r = Rect(
                b.left + bars.left,
                b.top + bars.top,
                b.right - bars.right,
                b.bottom - bottom
            )
            if (r.width() > bubbleSize * 2 && r.height() > bubbleSize * 2) return r
            // لو المقاس جه غلط أو صغير، نرجع لمقاس الشاشة الحقيقي
            val real = android.util.DisplayMetrics()
            try {
                (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(real)
            } catch (_: Exception) {
                real.setTo(resources.displayMetrics)
            }
            return Rect(0, 0, real.widthPixels, real.heightPixels)
        }
        val real = android.util.DisplayMetrics()
        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(real)
        } catch (_: Exception) {
            real.setTo(resources.displayMetrics)
        }
        return Rect(0, 0, real.widthPixels, real.heightPixels)
    }

    /** تثبيت الدايرة جوه المنطقة الآمنة (استثناؤنا الوحيد عن انجاز) */
    private fun clampToSafe(p: WindowManager.LayoutParams): Boolean {
        val r = safeRect()
        val radius = bubbleSize / 2
        val minCx = r.left + radius + sideGap
        val maxCx = max(minCx, r.right - radius - sideGap)
        val minCy = r.top + radius + topGap
        val maxCy = max(minCy, r.bottom - radius - bottomGap)
        val cx = (p.x + radius).coerceIn(minCx, maxCx)
        val cy = (p.y + radius).coerceIn(minCy, maxCy)
        val nx = cx - radius
        val ny = cy - radius
        val moved = nx != p.x || ny != p.y
        p.x = nx
        p.y = ny
        return moved
    }

    private fun clampYOnly(p: WindowManager.LayoutParams) {
        val r = safeRect()
        val radius = bubbleSize / 2
        p.y = (p.y + radius)
            .coerceIn(r.top + radius + topGap, max(r.top + radius + topGap, r.bottom - radius - bottomGap)) - radius
    }

    private fun clampAndUpdate() {
        val v = circle ?: return
        val p = circleParams ?: return
        // في الخمول مركزها على الحرف: مسموح لها تخرج بنص قطرها، فبنثبّت y بس
        val moved = if (collapsed) {
            val before = p.y
            clampYOnly(p)
            before != p.y
        } else {
            clampToSafe(p)
        }
        if (moved) {
            try {
                wm.updateViewLayout(v, p)
            } catch (_: Exception) {
            }
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val v = circle ?: return
        val p = circleParams ?: return
        val r = safeRect()
        sideRight = p.x + bubbleSize / 2 >= (r.left + r.right) / 2
        clampToSafe(p)
        try {
            wm.updateViewLayout(v, p)
        } catch (_: Exception) {
        }
        if (collapsed) collapse() else scheduleCollapse()
    }

    private fun addCircle() {
        if (circle != null) return
        if (me.skepr.masrofy.data.Store.data.settings.hideBubble) return
        val size = bubbleSize
        val bubble = bubbleView(this)
        val p = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        // LEFT مطلق، مش START: START بيتقلب لليمين في واجهة عربية فالإحداثيات بتقلب
        p.gravity = Gravity.TOP or Gravity.LEFT
        val prefs = bubblePrefs()
        val savedX = prefs.getInt("bubble_x", -1)
        val savedY = prefs.getInt("bubble_y", -1)
        val safe = safeRect()
        p.x = if (savedX < 0) safe.right - size - firstRunGap else savedX
        p.y = if (savedY < 0) (safe.top + safe.bottom) / 2 - size / 2 else savedY
        clampToSafe(p)

        bubble.setOnApplyWindowInsetsListener { _, insets ->
            clampAndUpdate()
            insets
        }

        attachDrag(bubble, p)

        try {
            wm.addView(bubble, p)
            circle = bubble
            circleParams = p
            sideRight = p.x + size / 2 >= (safe.left + safe.right) / 2
            scheduleCollapse()
        } catch (e: Exception) {
            stopSelf()
        }
    }

    private fun attachDrag(v: View, p: WindowManager.LayoutParams) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var wasIdle = false

        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    wasIdle = collapsed
                    if (collapsed) expand()
                    handler.removeCallbacks(collapseRunnable)
                    animator?.cancel()
                    downX = e.rawX
                    downY = e.rawY
                    startX = p.x
                    startY = p.y
                    moved = false
                    // ضغطة: 0.90 في 90ms — من غير ripple ولا تغيير لون
                    v.animate().scaleX(0.90f).scaleY(0.90f).setDuration(90).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) {
                        p.x = (startX + dx).toInt()
                        p.y = (startY + dy).toInt()
                        // استثناؤنا: ما ينفعش تخرج بره الشاشة أو تنزل تحت البار
                        clampToSafe(p)
                        try {
                            wm.updateViewLayout(v, p)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    if (!moved) {
                        if (wasIdle) expand() else openSheet()
                    } else {
                        snapToEdge(v, p)
                    }
                    scheduleCollapse()
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    // من غير ده الدايرة بتفضل معلقة على 0.90
                    v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    scheduleCollapse()
                    true
                }
                else -> false
            }
        }
    }

    /** بعد السحب: تلزق على أقرب حرف، جوه الشاشة، بمسافة 6dp */
    private fun snapToEdge(v: View, p: WindowManager.LayoutParams) {
        val r = safeRect()
        val radius = bubbleSize / 2
        sideRight = p.x + radius >= (r.left + r.right) / 2
        val targetX = if (sideRight) r.right - bubbleSize - sideGap else r.left + sideGap
        clampToSafe(p)
        collapsed = false
        v.alpha = 1f
        v.scaleX = 1f
        v.scaleY = 1f
        animateXTo(v, p, targetX, 144, clamp = true) { savePos(targetX, p.y) }
    }

    private fun animateXTo(
        v: View,
        p: WindowManager.LayoutParams,
        targetX: Int,
        durationMs: Long,
        clamp: Boolean = true,
        onEnd: () -> Unit = {}
    ) {
        animator?.cancel()
        val from = p.x
        if (from == targetX) {
            onEnd()
            return
        }
        animator = ValueAnimator.ofInt(from, targetX).apply {
            duration = durationMs
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                p.x = it.animatedValue as Int
                if (clamp) clampYOnly(p)
                try {
                    wm.updateViewLayout(v, p)
                } catch (_: Exception) {
                }
            }
            doOnEndCompat(onEnd)
            start()
        }
    }

    private fun ValueAnimator.doOnEndCompat(action: () -> Unit) {
        addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
                action()
            }
        })
    }

    /** بعد ٣ ثواني من غير لمس: تصغر وتخفت ومركزها يقف على حد الشاشة — زي انجاز */
    private fun collapse() {
        if (sheetOpen) return
        val v = circle ?: return
        val p = circleParams ?: return
        val r = safeRect()
        val radius = bubbleSize / 2
        collapsed = true
        sideRight = p.x + radius >= (r.left + r.right) / 2
        v.animate().scaleX(0.78f).scaleY(0.78f).alpha(0.55f).setDuration(260).start()
        clampYOnly(p)
        val targetX = if (sideRight) r.right - radius else r.left - radius
        animateXTo(v, p, targetX, 220, clamp = false) { savePos(targetX, p.y) }
    }

    /** وأول ما تلمسها: ترجع كاملة وتدخل جوه الشاشة */
    private fun expand() {
        if (!collapsed) return
        val v = circle ?: return
        val p = circleParams ?: return
        val r = safeRect()
        collapsed = false
        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180).start()
        val targetX = if (sideRight) r.right - bubbleSize - sideGap else r.left + sideGap
        animateXTo(v, p, targetX, 180, clamp = true) { savePos(targetX, p.y) }
    }

    private fun scheduleCollapse() {
        handler.removeCallbacks(collapseRunnable)
        if (sheetOpen) return
        handler.postDelayed(collapseRunnable, 3000)
    }

    /** شيت الإضافة جوه نافذة الأوفرلاي — الشاشة اللي ورا بتفضل زي ما هي */
    private fun openSheet() {
        if (sheetView != null) return
        sheetOpen = true
        handler.removeCallbacks(collapseRunnable)
        animator?.cancel()
        collapsed = false
        circle?.alpha = 1f
        circle?.visibility = View.GONE
        try {
            val owner = OverlayOwner()
            owner.create()
            val cv = ComposeView(this)
            cv.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            cv.setViewTreeLifecycleOwner(owner)
            cv.setViewTreeSavedStateRegistryOwner(owner)
            cv.setViewTreeViewModelStoreOwner(owner)
            cv.setContent {
                MasrofyTheme(dark = true) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        AddSheet(onClose = { closeSheet() }, onSaved = { closeSheet() })
                    }
                }
            }
            cv.isFocusableInTouchMode = true
            cv.setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    closeSheet()
                    true
                } else false
            }
            val p = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            )
            p.gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    p.setBlurBehindRadius(dp(24))
                } catch (_: Exception) {
                }
            }
            wm.addView(cv, p)
            sheetView = cv
            sheetOwner = owner
            owner.start()
        } catch (e: Exception) {
            closeSheet()
            // لو الأوفرلاي رفض يرسم كومبوز، بنفتح الشيت كـactivity شفافة بدل ما الدوسة تروح على الفاضي
            try {
                startActivity(
                    Intent(this, AddActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION or
                            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                    )
                )
            } catch (_: Exception) {
            }
        }
    }

    private fun closeSheet() {
        val v = sheetView
        sheetView = null
        if (v != null) {
            try {
                wm.removeView(v)
            } catch (_: Exception) {
            }
        }
        sheetOwner?.destroy()
        sheetOwner = null
        sheetOpen = false
        circle?.visibility = View.VISIBLE
        scheduleCollapse()
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 2, Intent(this, FloatingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, Reminders.CHANNEL_FLOAT)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("مصروفي")
            .setContentText("الدائرة شغالة")
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
            .setContentIntent(open)
            .addAction(0, "إيقاف", stop)
            .build()
    }

    companion object {
        private var self: FloatingService? = null

        /** شكل الدايرة بالحرف زي انجاز ٣.٢: 58dp أبيض بحلقة 3dp وعلامة زائد 26dp */
        fun bubbleView(ctx: Context): ImageView {
            val pad = (16 * ctx.resources.displayMetrics.density).toInt()
            return ImageView(ctx).apply {
                setImageResource(R.drawable.ic_plus_white)
                setPadding(pad, pad, pad, pad)
                setBackgroundResource(R.drawable.bg_bubble)
                contentDescription = "إضافة مصروف"
            }
        }
    /** بيخفي الدائرة والشريحة طول ما فيه شيت مفتوح (من التطبيق أو من الأوفرلاي) */
    fun hideBubble(hidden: Boolean) {
        val svc = self ?: return
        val v = svc.circle ?: return
        svc.handler.removeCallbacks(svc.collapseRunnable)
        v.visibility = if (hidden) View.INVISIBLE else View.VISIBLE
        if (hidden) {
            v.alpha = 1f
            svc.collapsed = false
            svc.circleParams?.let { p ->
                val r = svc.safeRect()
                p.x = if (svc.sideRight) r.right - svc.bubbleSize - svc.sideGap else r.left + svc.sideGap
                svc.clampToSafe(p)
                try {
                    svc.wm.updateViewLayout(v, p)
                } catch (_: Exception) {
                }
            }
        } else {
            svc.scheduleCollapse()
        }
    }

        const val ACTION_STOP = "me.skepr.masrofy.STOP_FLOAT"
        private const val NOTIF_ID = 1001

        var running: Boolean = false
            private set

        fun hasPermission(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

        fun start(ctx: Context) {
            val i = Intent(ctx, FloatingService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
            else ctx.startService(i)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, FloatingService::class.java))
        }
    }
}

/** مالك دورة حياة بسيط لنافذة الأوفرلاي عشان Compose يشتغل جواها */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val registry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun create() {
        savedStateController.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    fun start() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }
}
