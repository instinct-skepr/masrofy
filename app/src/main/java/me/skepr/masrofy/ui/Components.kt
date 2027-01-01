package me.skepr.masrofy.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** شكل Material 3 Expressive (سكويركل) للكروت */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun squircle(): androidx.compose.ui.graphics.Shape = MaterialShapes.Cookie4Sided.toShape()

@Composable
fun CardBox(
    modifier: Modifier = Modifier,
    color: Color = LocalPalette.current.card,
    radius: Dp = 28.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        color = color,
        shape = RoundedCornerShape(radius)
    ) {
        Column(content = content)
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            color = LocalPalette.current.text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
fun Muted(text: String, size: Int = 12, modifier: Modifier = Modifier) {
    Text(text, color = LocalPalette.current.muted, fontSize = size.sp, modifier = modifier)
}

@Composable
fun Pill(text: String, color: Color, filled: Boolean = false, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier = modifier
            .background(if (filled) color else color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = if (filled) 0f else 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text,
            color = if (filled) Color(0xFF04120D) else color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** شريحة اختيار (فئة / محفظة) */
@Composable
fun SelectChip(
    label: String,
    leading: String?,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = modifier
            .background(
                if (selected) accent.copy(alpha = 0.26f) else p.card2,
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            Text(leading, fontSize = 15.sp)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            color = if (selected) accent else p.text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/**
 * الحقل المشترك. الافتراضي كيبورد نصوص، والحقل الرقمي لازم يطلبه بنفسه،
 * عشان أي حقل جديد ما يورّثش كيبورد الأرقام بالغلط.
 */
@Composable
fun AppField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {}
) {
    val p = LocalPalette.current
    val focus = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (autoFocus) {
            delay(120)
            try {
                focus.requestFocus()
            } catch (_: Exception) {
            }
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 13.sp) },
        singleLine = true,
        textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = p.text),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
            onDone = {
                kb?.hide()
                onDone()
            }
        ),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = p.card2,
            unfocusedContainerColor = p.card2,
            focusedIndicatorColor = p.mint,
            unfocusedIndicatorColor = p.line,
            focusedTextColor = p.text,
            unfocusedTextColor = p.text,
            focusedLabelColor = p.mint,
            unfocusedLabelColor = p.muted,
            cursorColor = p.mint
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth().focusRequester(focus)
    )
}

@Composable
fun NumField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
    decimal: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {}
) {
    AppField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        autoFocus = autoFocus,
        keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
        imeAction = imeAction,
        onDone = onDone
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(
                if (enabled) Brush.verticalGradient(listOf(p.mint, Color(0xFF16C98F)))
                else Brush.verticalGradient(listOf(p.card2, p.card2)),
                RoundedCornerShape(18.dp)
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) Color(0xFF04120D) else p.muted,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(p.card2, RoundedCornerShape(16.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** حلقة تقدّم دائرية */
@Composable
fun RingProgress(progress: Float, color: Color, size: Dp = 96.dp, stroke: Dp = 9.dp, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    val animated by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), label = "ring")
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val inset = sw / 2
            drawArc(
                color = p.line.copy(alpha = 0.6f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - sw, this.size.height - sw),
                style = Stroke(width = sw, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - sw, this.size.height - sw),
                style = Stroke(width = sw, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/** كيبورد حسابي — بيتكتب بيه المبلغ. دايمًا LTR زي أي كيبورد آلة حاسبة */
@Composable
fun Keypad(onKey: (String) -> Unit, onSave: () -> Unit, canSave: Boolean) {
    val p = LocalPalette.current
    val rows = listOf(
        listOf("7", "8", "9", "+"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "×"),
        listOf("0", ".", "⌫", "÷")
    )
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
    ) {
        Column(Modifier.fillMaxWidth()) {
            rows.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { k ->
                        val label = k
                        val isOp = label in listOf("+", "−", "×", "÷")
                        val isDel = label == "⌫"
                        KeyButton(
                            label,
                            Modifier.weight(1f),
                            isOp = isOp || isDel
                        ) { onKey(if (isDel) "DEL" else label) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyButton("(", Modifier.weight(1f), isOp = true) { onKey("(") }
                KeyButton(")", Modifier.weight(1f), isOp = true) { onKey(")") }
                Box(
                    modifier = Modifier
                        .weight(2f)
                        .height(50.dp)
                        .background(
                            if (canSave) Brush.verticalGradient(listOf(p.mint, Color(0xFF16C98F)))
                            else Brush.verticalGradient(listOf(p.card2, p.card2)),
                            RoundedCornerShape(18.dp)
                        )
                        .clickable(enabled = canSave) { onSave() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "سجّل",
                        color = if (canSave) Color(0xFF04120D) else p.muted,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyButton(label: String, modifier: Modifier, isOp: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = modifier
            .height(50.dp)
            .background(p.card2, RoundedCornerShape(16.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (isOp) p.cyan else p.text,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

/** أعمدة آخر ٧ أيام */
@Composable
fun BarsChart(values: List<Pair<String, Double>>, accent: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val maxV = (values.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(140.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            values.forEach { (label, v) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        if (v > 0) me.skepr.masrofy.money.money(v) else "0",
                        color = if (v > 0) p.text else p.muted,
                        fontSize = 10.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    val h = (110f * (v / maxV)).toInt().coerceAtLeast(if (v > 0) 8 else 3)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(h.dp)
                            .background(
                                if (v > 0) Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.35f)))
                                else Brush.verticalGradient(listOf(p.line, p.line)),
                                RoundedCornerShape(8.dp)
                            )
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(label, color = p.muted, fontSize = 11.sp)
                }
            }
        }
    }
}

/** شريط نسبة أفقي */
@Composable
fun RatioBar(ratio: Float, color: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(p.line, RoundedCornerShape(50))
    ) {
        Box(
            Modifier
                .fillMaxWidth(ratio.coerceIn(0.02f, 1f))
                .fillMaxHeight()
                .background(color, RoundedCornerShape(50))
        )
    }
}

/** غلاف الشيت السفلي */
@Composable
fun SheetScaffold(
    title: String,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(p.bg2, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .width(42.dp)
                .height(4.dp)
                .background(p.line, RoundedCornerShape(50))
                .align(Alignment.CenterHorizontally)
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .size(36.dp)
                    .background(p.card2, CircleShape)
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Text("✕", color = p.muted, fontSize = 15.sp)
            }
        }
        content()
    }
}

@Composable
fun M3Switch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val trackW = 52.dp
    val trackH = 32.dp
    val thumbD = 24.dp
    // الـoffset بيتعامل مع اتجاه التخطيط، فالقيمة دي صح في RTL وLTR
    val half = (trackW - thumbD) / 2
    val x by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (checked) half else -half,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.75f,
            stiffness = 620f
        ),
        label = "thumb"
    )
    Box(
        modifier = Modifier
            .size(trackW, trackH)
            .clip(RoundedCornerShape(50))
            .background(if (checked) p.mint else p.card2)
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .offset(x = x)
                .size(thumbD)
                .background(if (checked) Color(0xFF04120D) else p.muted, CircleShape)
        )
    }
}
