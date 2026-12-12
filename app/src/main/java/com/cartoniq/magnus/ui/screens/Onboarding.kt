package com.cartoniq.magnus.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoniq.magnus.core.Flow
import com.cartoniq.magnus.ui.components.Ic
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.MIcon
import com.cartoniq.magnus.ui.components.Mascot
import com.cartoniq.magnus.ui.components.Mood
import com.cartoniq.magnus.ui.components.paperGrid
import com.cartoniq.magnus.ui.components.sticker
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import kotlinx.coroutines.delay

private val INK = Color(0xFF1F1B2E)

private class Page(val title: String, val body: String)

private val PAGES = listOf(
    Page("Meet Magnus", "One friendly app for every sum, graph, formula and conversion. Twenty-two tools, no clutter, no account."),
    Page("Everything you calculate", "From quick sums to calculus, loans, chemistry and 3D graphs. Scan an equation with your camera, or keep live notes that do the maths as you type."),
    Page("Private by design", "Magnus does its thinking on your phone, so it is quick, works anywhere and keeps your numbers to itself."),
    Page("Ready when you are", "Pin your favourites, pick light or dark in Settings, and start calculating. Magnus will be right here."),
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val c = LocalMC.current
    var page by rememberSaveable { mutableStateOf(0) }
    val last = Flow.isLastPage(page, PAGES.size)
    BackHandler(enabled = page > 0) { page = Flow.prevPage(page) }

    BoxWithConstraints(Modifier.fillMaxSize().background(c.bg).paperGrid(c.ink.copy(alpha = if (c.isDark) 0.05f else 0.045f))) {
        // phones in landscape get illustration + text side by side instead of a cramped column
        val wide = maxWidth > maxHeight * 1.2f
        Column(
            Modifier.widthIn(max = if (wide) 900.dp else 560.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp).align(Alignment.TopCenter),
        ) {
            // progress + skip
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${page + 1}/${PAGES.size}", style = T.label.copy(fontSize = 13.sp), color = c.text, modifier = Modifier.semantics { contentDescription = "Step ${page + 1} of ${PAGES.size}" })
                Row(Modifier.weight(1f).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (i in PAGES.indices) {
                        val col by animateColorAsState(if (i <= page) c.ink else c.line, tween(260), label = "seg")
                        Box(Modifier.weight(1f).height(4.dp).background(col, RoundedCornerShape(2.dp)))
                    }
                }
                if (!last) KButton("Skip", onFinish, style = KStyle.Ghost, small = true) else Box(Modifier.size(width = 64.dp, height = 40.dp))
            }

            AnimatedContent(
                targetState = page, modifier = Modifier.weight(1f).fillMaxWidth(), label = "page",
                transitionSpec = {
                    if (targetState > initialState) (slideInHorizontally(tween(340)) { it / 3 } + fadeIn(tween(340))) togetherWith (slideOutHorizontally(tween(240)) { -it / 4 } + fadeOut(tween(180)))
                    else (slideInHorizontally(tween(340)) { -it / 3 } + fadeIn(tween(340))) togetherWith (slideOutHorizontally(tween(240)) { it / 4 } + fadeOut(tween(180)))
                },
            ) { p ->
                if (wide) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { PageArt(p) }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { PageText(p) }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.Start) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { PageArt(p) }
                        PageText(p)
                    }
                }
            }

            if (last) KButton("Get started", onFinish, Modifier.fillMaxWidth().height(56.dp), KStyle.Accent)
            else KButton("Next", { page = Flow.nextPage(page, PAGES.size) }, Modifier.fillMaxWidth().height(56.dp), KStyle.Primary)
        }
    }
}

@Composable
private fun PageArt(p: Int) {
    when (p) {
        0 -> WelcomeArt()
        1 -> FeaturesArt()
        2 -> BenefitsArt()
        else -> ReadyArt()
    }
}

@Composable
private fun PageText(p: Int) {
    val c = LocalMC.current
    Text(PAGES[p].title, style = T.title.copy(fontSize = 30.sp, lineHeight = 34.sp), color = c.text, modifier = Modifier.padding(top = 8.dp))
    Text(PAGES[p].body, style = T.body.copy(fontSize = 16.sp, lineHeight = 23.sp), color = c.muted, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
}

// ------------------------------------------------------------------ building blocks

@Composable
private fun PopIn(delayMs: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(delayMs.toLong()); a.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 260f)) }
    Box(modifier.graphicsLayer { val s = 0.55f + 0.45f * a.value; scaleX = s; scaleY = s; alpha = a.value.coerceIn(0f, 1f) }) { content() }
}

@Composable
private fun Tile(fill: Color, rot: Float, size: Dp, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.size(size).graphicsLayer { rotationZ = rot }.sticker(fill, 14.dp), contentAlignment = Alignment.Center, content = content)
}

@Composable
private fun Glyph(text: String) = Text(text, style = T.title.copy(fontSize = 24.sp), color = INK)

// ------------------------------------------------------------------ 1 · welcome

@Composable
private fun WelcomeArt() {
    val c = LocalMC.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val s = minOf(maxWidth, maxHeight, 330.dp)
        Box(Modifier.size(s), contentAlignment = Alignment.Center) {
            PopIn(0) { Box(Modifier.size(s * 0.74f).sticker(c.pastel[1], radius = s)) }
            PopIn(120) { Mascot(s * 0.56f, mood = Mood.Cheer) }
            PopIn(280, Modifier.align(Alignment.TopStart).offset(x = 6.dp, y = s * 0.08f)) { Tile(c.tile[0], -8f, 46.dp) { Glyph("+") } }
            PopIn(380, Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = s * 0.16f)) { Tile(c.tile[1], 7f, 46.dp) { Glyph("×") } }
            PopIn(480, Modifier.align(Alignment.BottomStart).offset(x = 10.dp, y = -(s * 0.12f))) { Tile(c.tile[2], 6f, 46.dp) { Glyph("π") } }
            PopIn(580, Modifier.align(Alignment.BottomEnd).offset(x = (-8).dp, y = -(s * 0.06f))) { Tile(c.tile[3], -6f, 46.dp) { Glyph("=") } }
        }
    }
}

// ------------------------------------------------------------------ 2 · features

@Composable
private fun FeaturesArt() {
    val c = LocalMC.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val tile = minOf(92.dp, (maxWidth - 36.dp) / 3, (maxHeight - 16.dp) / 2.4f)
        val icons = listOf(Ic.Graph, Ic.Banknote, Ic.Flask, Ic.Matrix, Ic.Clock, Ic.Code)
        val rots = listOf(-3f, 2f, -2f, 2f, -3f, 3f)
        Box(contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                for (r in 0 until 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        for (k in 0 until 3) {
                            val i = r * 3 + k
                            PopIn(i * 90) { Tile(c.tile[i % c.tile.size], rots[i], tile) { MIcon(icons[i], INK, tile * 0.46f, strokeWidth = 1.9f) } }
                        }
                    }
                }
            }
            PopIn(700, Modifier.align(Alignment.BottomEnd).offset(x = 14.dp, y = 34.dp)) { Mascot(tile * 0.8f, mood = Mood.Wow) }
        }
    }
}

// ------------------------------------------------------------------ 3 · benefits

@Composable
private fun BenefitsArt() {
    val c = LocalMC.current
    val items = listOf(
        Triple(Ic.Offline, "Works offline", "Every calculator runs on your phone"),
        Triple(Ic.Shield, "No accounts", "One small ad on Home, nothing to sign up for"),
        Triple(Ic.Lock, "Yours alone", "History and notes never leave the device"),
    )
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val maxH = maxHeight
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (maxH > 330.dp) PopIn(0) { Mascot(minOf(110.dp, maxH * 0.3f), mood = Mood.Happy) }
            items.forEachIndexed { i, (icon, title, sub) ->
                PopIn(150 + i * 130, Modifier.padding(start = if (i == 1) 14.dp else 0.dp, end = if (i == 1) 0.dp else 14.dp)) {
                    Row(
                        Modifier.fillMaxWidth().sticker(c.surface, 14.dp).padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.size(44.dp).background(c.tile[i], RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { MIcon(icon, INK, 24.dp) }
                        Column {
                            Text(title, style = T.h2, color = c.text)
                            Text(sub, style = T.small.copy(fontSize = 13.sp), color = c.muted)
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 4 · ready

@Composable
private fun ReadyArt() {
    val c = LocalMC.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val s = minOf(maxWidth, maxHeight, 330.dp)
        val confetti = remember {
            listOf(
                floatArrayOf(0.10f, 0.14f, 0f, 0f, 14f), floatArrayOf(0.86f, 0.10f, 1f, 1f, 11f), floatArrayOf(0.24f, 0.78f, 2f, 2f, 12f),
                floatArrayOf(0.80f, 0.74f, 0f, 3f, 12f), floatArrayOf(0.50f, 0.04f, 1f, 4f, 10f), floatArrayOf(0.94f, 0.46f, 2f, 5f, 12f),
                floatArrayOf(0.04f, 0.50f, 1f, 1f, 10f), floatArrayOf(0.66f, 0.92f, 0f, 2f, 11f), floatArrayOf(0.34f, 0.08f, 2f, 0f, 10f),
            )
        }
        Box(Modifier.size(s), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                confetti.forEachIndexed { i, f ->
                    val cx = f[0] * size.width; val cy = f[1] * size.height; val r = f[4] * density
                    val col = c.tile[f[3].toInt() % c.tile.size]
                    rotate(i * 37f, Offset(cx, cy)) {
                        when (f[2].toInt()) {
                            0 -> { drawCircle(col, r * 0.6f, Offset(cx, cy)); drawCircle(INK, r * 0.6f, Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(2f)) }
                            1 -> { drawRect(col, Offset(cx - r * 0.55f, cy - r * 0.55f), Size(r * 1.1f, r * 1.1f)); drawRect(INK, Offset(cx - r * 0.55f, cy - r * 0.55f), Size(r * 1.1f, r * 1.1f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f)) }
                            else -> {
                                val p = Path().apply { moveTo(cx, cy - r * 0.7f); lineTo(cx + r * 0.7f, cy + r * 0.6f); lineTo(cx - r * 0.7f, cy + r * 0.6f); close() }
                                drawPath(p, col); drawPath(p, INK, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                            }
                        }
                    }
                }
            }
            PopIn(0) { Mascot(s * 0.62f, mood = Mood.Cheer) }
        }
    }
}
