package me.skepr.masrofy.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class Palette(
    val bg: Color,
    val bg2: Color,
    val card: Color,
    val card2: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val mint: Color,
    val cyan: Color,
    val amber: Color,
    val red: Color,
    val violet: Color
)

val DarkPalette = Palette(
    bg = Color(0xFF080B10),
    bg2 = Color(0xFF0D1117),
    card = Color(0xFF141A22),
    card2 = Color(0xFF1B232D),
    line = Color(0xFF232C38),
    text = Color(0xFFEAF0F6),
    muted = Color(0xFF8C9AAB),
    mint = Color(0xFF2DE1A0),
    cyan = Color(0xFF38BDF8),
    amber = Color(0xFFFBBF24),
    red = Color(0xFFF87171),
    violet = Color(0xFFA78BFA)
)

val LightPalette = Palette(
    bg = Color(0xFFF3F5F8),
    bg2 = Color(0xFFE9EDF2),
    card = Color(0xFFFFFFFF),
    card2 = Color(0xFFF1F4F8),
    line = Color(0xFFDCE3EB),
    text = Color(0xFF10151C),
    muted = Color(0xFF66717F),
    mint = Color(0xFF12B981),
    cyan = Color(0xFF0EA5E9),
    amber = Color(0xFFD97706),
    red = Color(0xFFDC2626),
    violet = Color(0xFF7C3AED)
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

val LocalIsDark = staticCompositionLocalOf { true }

/** الخط: خط النظام (مفيش خطوط مرفقة عشان الحجم) */
private fun typo() = Typography(
    displayLarge = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun MasrofyTheme(dark: Boolean, content: @Composable () -> Unit) {
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.mint,
            onPrimary = Color(0xFF04120D),
            background = p.bg,
            onBackground = p.text,
            surface = p.card,
            onSurface = p.text,
            surfaceVariant = p.card2,
            onSurfaceVariant = p.muted,
            outline = p.line,
            error = p.red
        )
    } else {
        lightColorScheme(
            primary = p.mint,
            onPrimary = Color.White,
            background = p.bg,
            onBackground = p.text,
            surface = p.card,
            onSurface = p.text,
            surfaceVariant = p.card2,
            onSurfaceVariant = p.muted,
            outline = p.line,
            error = p.red
        )
    }
    CompositionLocalProvider(LocalPalette provides p, LocalIsDark provides dark) {
        MaterialTheme(colorScheme = scheme, typography = typo(), content = content)
    }
}

/** لون الحالة: آمن / تحذير / متجاوز */
fun stateColor(p: Palette, state: Int): Color = when (state) {
    0 -> p.mint
    1 -> p.amber
    else -> p.red
}
