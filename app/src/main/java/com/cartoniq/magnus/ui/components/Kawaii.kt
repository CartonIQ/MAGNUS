package com.cartoniq.magnus.ui.components

import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T

val LocalHaptics = compositionLocalOf { true }

private val R_CARD = 14.dp
private val R_CONTROL = 12.dp
private val R_FIELD = 10.dp

/** Gentle press feedback + a tiny haptic tick. Every tappable thing in MAGNUS uses this. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.bounce(enabled: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.965f else 1f, spring(dampingRatio = 0.55f, stiffness = 700f), label = "press")
    val haptic = LocalHapticFeedback.current
    val on = LocalHaptics.current
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = src, indication = null, enabled = enabled, onLongClick = onLongClick,
            onClick = {
                if (on) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
}

/** Faint graph-paper grid, used behind hero areas (splash, onboarding, home header). */
fun Modifier.paperGrid(color: Color, step: Dp = 24.dp): Modifier = this.drawBehind {
    val s = step.toPx()
    var x = 0f
    while (x <= size.width) { drawLine(color, Offset(x, 0f), Offset(x, size.height), 1f); x += s }
    var y = 0f
    while (y <= size.height) { drawLine(color, Offset(0f, y), Offset(size.width, y), 1f); y += s }
}

/** "Sticker": flat fill, ink outline and a hard offset shadow. Used sparingly for the one thing that matters on a screen. */
@Composable
fun Modifier.sticker(fill: Color, radius: Dp = R_CARD, offset: Dp = 3.dp): Modifier {
    val c = LocalMC.current
    val shape = SketchShape(radius)
    return this
        .padding(end = offset, bottom = offset)
        .drawBehind {
            val o = offset.toPx()
            drawRoundRect(c.shadow, Offset(o, o), size, CornerRadius(radius.toPx()))
        }
        .background(fill, shape)
        .border(2.5.dp, c.ink, shape)
}

// ---------------------------------------------------------------- mascot

enum class Mood { Happy, Wow, Cheer, Think }

private val INK = Color(0xFF1F1B2E)
private val BODY = Color(0xFFFF6B8E)
private val SCREEN = Color(0xFFFFF6E6)
private val LEAF = Color(0xFF7DDBB4)
private val BLUSH = Color(0xFFFF9DB5)
private val BUTTER = Color(0xFFFFD86B)
private val KEYMINT = Color(0xFF8EE3C2)

/** A rounded box with slightly uneven corners, like one drawn with a pen. */
class SketchShape(private val r: Dp) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density): androidx.compose.ui.graphics.Outline {
        val p = with(density) { r.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        fun cr(f: Float) = androidx.compose.ui.geometry.CornerRadius(p * f)
        return androidx.compose.ui.graphics.Outline.Rounded(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, cr(1.1f), cr(0.4f), cr(1.2f), cr(0.5f)))
    }
}

/** The one MAGNUS logo (the supplied artwork, unmodified). [light] fades it in. `mood` and [line] are kept for old callers. */
@Composable
fun Mascot(size: Dp, modifier: Modifier = Modifier, mood: Mood = Mood.Happy, line: Float = 1f, light: Float = 1f) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(com.cartoniq.magnus.R.drawable.ic_launcher_art), "MAGNUS logo",
        modifier.requiredSize(size).clip(androidx.compose.foundation.shape.RoundedCornerShape(size * 0.2f)).graphicsLayer { alpha = light.coerceIn(0f, 1f) },
    )
}

private fun DrawScope.drawMascot(u: Float, mood: Mood, blink: Float, wave: Float) {
    fun p(v: Float) = v * u
    fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, fill: Color, sw: Float) {
        drawRoundRect(fill, Offset(p(x), p(y)), Size(p(w), p(h)), CornerRadius(p(r)))
        drawRoundRect(INK, Offset(p(x), p(y)), Size(p(w), p(h)), CornerRadius(p(r)), style = Stroke(p(sw), join = StrokeJoin.Round))
    }
    // ground shadow
    drawOval(Color(0x24000000), Offset(p(24f), p(93f)), Size(p(52f), p(5f)))
    // leaves
    for (side in listOf(1f, -1f)) {
        val leaf = Path().apply {
            moveTo(p(50f), p(17f))
            cubicTo(p(50f + 7f * side), p(7f), p(50f + 16f * side), p(7f), p(50f + 19f * side), p(10f))
            cubicTo(p(50f + 17f * side), p(19f), p(50f + 8f * side), p(21f), p(50f), p(17f))
            close()
        }
        drawPath(leaf, LEAF)
        drawPath(leaf, INK, style = Stroke(p(2.5f), join = StrokeJoin.Round, cap = StrokeCap.Round))
    }
    // body + screen
    rr(16f, 16f, 68f, 76f, 20f, BODY, 4f)
    rr(25f, 25f, 50f, 28f, 9f, SCREEN, 3f)
    // eyes
    val ey = if (mood == Mood.Think) 35.5f else 37f
    val ex = if (mood == Mood.Think) 1.6f else 0f
    if (mood == Mood.Cheer) {
        for (cx in listOf(38f, 62f)) {
            val a = Path().apply { moveTo(p(cx - 4f), p(39f)); quadraticBezierTo(p(cx), p(31f), p(cx + 4f), p(39f)) }
            drawPath(a, INK, style = Stroke(p(2.6f), cap = StrokeCap.Round))
        }
    } else {
        val rx = if (mood == Mood.Wow) 4.2f else 3.4f
        val ry = (if (mood == Mood.Wow) 5.2f else 4.2f) * blink
        for (cx in listOf(38f, 62f)) {
            drawOval(INK, Offset(p(cx + ex - rx), p(ey - ry)), Size(p(rx * 2), p(ry * 2)))
            if (blink > 0.5f) drawCircle(Color.White, p(1.1f), Offset(p(cx + ex + 1.2f), p(ey - 1.4f)))
        }
    }
    drawOval(BLUSH, Offset(p(26.8f), p(42.4f)), Size(p(8.4f), p(5.2f)))
    drawOval(BLUSH, Offset(p(64.8f), p(42.4f)), Size(p(8.4f), p(5.2f)))
    // mouth
    when (mood) {
        Mood.Happy -> drawPath(Path().apply { moveTo(p(45f), p(43.5f)); quadraticBezierTo(p(50f), p(48.5f), p(55f), p(43.5f)) }, INK, style = Stroke(p(2.4f), cap = StrokeCap.Round))
        Mood.Wow -> drawOval(INK, Offset(p(47.4f), p(43f)), Size(p(5.2f), p(6.4f)))
        Mood.Cheer -> drawPath(Path().apply { moveTo(p(43f), p(42.5f)); quadraticBezierTo(p(50f), p(54f), p(57f), p(42.5f)); close() }, Color(0xFF7A2540))
        Mood.Think -> drawLine(INK, Offset(p(46f), p(46.5f)), Offset(p(54f), p(46.5f)), p(2.4f), StrokeCap.Round)
    }
    // keys
    val keys = listOf(
        Triple(26f, 60f, SCREEN), Triple(43f, 60f, SCREEN), Triple(60f, 60f, KEYMINT),
        Triple(26f, 75f, SCREEN), Triple(43f, 75f, SCREEN), Triple(60f, 75f, BUTTER),
    )
    keys.forEach { (x, y, col) -> rr(x, y, 14f, 12f, 4f, col, 2.4f) }
    drawLine(INK, Offset(p(63.5f), p(79f)), Offset(p(70.5f), p(79f)), p(2f), StrokeCap.Round)
    drawLine(INK, Offset(p(63.5f), p(82.6f)), Offset(p(70.5f), p(82.6f)), p(2f), StrokeCap.Round)
    // hands (the right one waves)
    for ((hx, hy) in listOf(13f to 62f, 87f to 62f + (if (mood == Mood.Cheer || mood == Mood.Happy) wave else 0f))) {
        drawCircle(BODY, p(5.5f), Offset(p(hx), p(hy)))
        drawCircle(INK, p(5.5f), Offset(p(hx), p(hy)), style = Stroke(p(3f)))
    }
}

// ---------------------------------------------------------------- surfaces

@Composable
fun KCard(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalMC.current
    val tap = if (onClick != null) Modifier.bounce(onLongClick = onLongClick, onClick = onClick) else Modifier
    val look = if (tint != null) Modifier.sticker(tint) else {
        val shape = SketchShape(R_CARD)
        Modifier.background(c.surface, shape).border(2.dp, c.ink, shape)
    }
    Column(modifier.then(tap).then(look).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

enum class KStyle { Primary, Accent, Soft, Ghost, Danger }

@Composable
fun KButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: KStyle = KStyle.Primary,
    enabled: Boolean = true,
    small: Boolean = false,
) {
    val c = LocalMC.current
    val shape = SketchShape(R_CONTROL)
    val fill = when (style) {
        KStyle.Primary -> c.ink
        KStyle.Accent -> c.primary
        KStyle.Soft -> c.surface
        KStyle.Ghost -> Color.Transparent
        KStyle.Danger -> c.danger
    }
    val fg = when (style) {
        KStyle.Primary -> c.onInk
        KStyle.Accent -> c.onPrimary
        KStyle.Danger -> if (c.isDark) Color(0xFF16131F) else Color.White
        KStyle.Ghost -> c.accentText
        KStyle.Soft -> c.text
    }
    val base = modifier.heightIn(min = if (small) 40.dp else 48.dp)
    val look = when (style) {
        KStyle.Accent -> Modifier.sticker(fill, R_CONTROL, 2.dp)
        KStyle.Soft -> Modifier.background(fill, shape).border(2.dp, c.ink, shape)
        else -> Modifier.background(fill, shape)
    }
    Box(
        base.bounce(enabled = enabled, onClick = onClick).then(look).graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .padding(horizontal = if (small) 14.dp else 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = T.h2.copy(fontSize = if (small) 14.sp else 15.sp), color = fg, textAlign = TextAlign.Center)
    }
}

@Composable
fun Chips(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalMC.current
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(options, key = { i, o -> "$i-$o" }) { i, o ->
            val sel = i == selected
            val shape = SketchShape(R_FIELD)
            Box(
                Modifier.heightIn(min = 44.dp).bounce { onSelect(i) }
                    .background(if (sel) c.primary else c.surface, shape)
                    .border(if (sel) 2.5.dp else 2.dp, if (sel) c.ink else c.line, shape)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(o, style = T.body.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp), color = if (sel) c.onPrimary else c.text)
            }
        }
    }
}

@Composable
fun KField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    suffix: String = "",
    keyboard: KeyboardType = KeyboardType.Decimal,
    singleLine: Boolean = true,
    minLines: Int = 1,
    mono: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
    secret: Boolean = false,
) {
    val c = LocalMC.current
    val shape = SketchShape(R_FIELD)
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label.isNotEmpty()) {
            Text(label, style = T.small, color = c.muted, modifier = Modifier.padding(bottom = 5.dp))
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            textStyle = (if (mono) T.mono else T.body).copy(color = c.text, fontSize = 16.sp),
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            cursorBrush = SolidColor(c.accentText),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).background(c.surface, shape)
                        .border(if (focused) 3.dp else 2.dp, if (focused) c.ink else c.line, shape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && hint.isNotEmpty()) Text(hint, style = T.body, color = c.muted.copy(alpha = 0.65f))
                        inner()
                    }
                    if (suffix.isNotEmpty()) Text(suffix, style = T.small, color = c.muted, modifier = Modifier.padding(start = 8.dp))
                }
            },
        )
    }
}

@Composable
fun KDrop(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalMC.current
    val shape = SketchShape(R_FIELD)
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label.isNotEmpty()) Text(label, style = T.small, color = c.muted, modifier = Modifier.padding(bottom = 5.dp))
        Box {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).bounce { open = true }
                    .background(c.surface, shape).border(2.dp, c.ink, shape).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(options.getOrElse(selected) { "" }, style = T.body, color = c.text, modifier = Modifier.weight(1f))
                MIcon(Ic.Chevron, c.muted, 18.dp, Modifier.graphicsLayer { rotationZ = 90f })
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEachIndexed { i, o ->
                    DropdownMenuItem(text = { Text(o, style = T.body) }, onClick = { onSelect(i); open = false })
                }
            }
        }
    }
}

/** Small-caps section label. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = T.label, color = LocalMC.current.muted, modifier = modifier.padding(top = 6.dp))
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = T.small.copy(fontSize = 13.sp, lineHeight = 18.sp), color = LocalMC.current.muted, modifier = modifier)
}

@Composable
fun MessageCard(text: String, mood: Mood = Mood.Think, modifier: Modifier = Modifier) {
    val c = LocalMC.current
    KCard(modifier.fillMaxWidth(), tint = c.pastel[3]) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mascot(44.dp, mood = mood)
            Text(text, style = T.body, color = c.text, modifier = Modifier.weight(1f))
        }
    }
}

/** Scrollable, centred, width-limited column used by every tool: looks right on a small phone and on a tablet. */
@Composable
fun ToolColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
fun Gap(h: Dp = 8.dp) { Spacer(Modifier.height(h)) }

@Composable
fun SplitBar(parts: List<Pair<Float, Color>>, modifier: Modifier = Modifier) {
    val c = LocalMC.current
    val total = parts.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.0001f)
    Row(modifier.fillMaxWidth().height(14.dp).border(2.5.dp, c.ink, SketchShape(4.dp))) {
        parts.forEach { (v, col) ->
            Box(Modifier.weight((v / total).coerceAtLeast(0.001f)).fillMaxSize().background(col))
        }
    }
}

/** A dotted rule, like the tear line on a receipt. */
@Composable
fun DashedRule(modifier: Modifier = Modifier) {
    val c = LocalMC.current
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        drawLine(c.ink.copy(alpha = 0.35f), Offset(0f, 0f), Offset(size.width, 0f), 1.5f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
    }
}

/** Compact segmented control for two to four mutually exclusive options. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalMC.current
    val shape = SketchShape(R_FIELD)
    Row(modifier.background(c.surface, shape).border(2.dp, c.ink, shape).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, o ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 38.dp).bounce { onSelect(i) }
                    .background(if (sel) c.ink else Color.Transparent, SketchShape(R_FIELD - 3.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(o, style = T.small.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp), color = if (sel) c.onInk else c.muted) }
        }
    }
}
