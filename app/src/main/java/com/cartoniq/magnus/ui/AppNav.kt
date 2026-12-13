package com.cartoniq.magnus.ui

import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import android.graphics.Color as AColor
import android.provider.Settings
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cartoniq.magnus.core.Brand
import com.cartoniq.magnus.core.Flow
import com.cartoniq.magnus.ui.components.Ic
import com.cartoniq.magnus.ui.components.LocalHaptics
import com.cartoniq.magnus.ui.components.LocalNavigate
import com.cartoniq.magnus.ui.components.MIcon
import com.cartoniq.magnus.ui.components.Mascot
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Mood
import com.cartoniq.magnus.ui.components.ToolColumn
import com.cartoniq.magnus.ui.components.bounce
import com.cartoniq.magnus.ui.components.paperGrid
import com.cartoniq.magnus.ui.screens.AboutScreen
import com.cartoniq.magnus.ui.screens.DATA_SECTIONS
import com.cartoniq.magnus.ui.screens.HistoryScreen
import com.cartoniq.magnus.ui.screens.HomeScreen
import com.cartoniq.magnus.ui.screens.InfoScreen
import com.cartoniq.magnus.ui.screens.LICENSE_SECTIONS
import com.cartoniq.magnus.ui.screens.NoteEditorScreen
import com.cartoniq.magnus.ui.screens.NotebookScreen
import com.cartoniq.magnus.ui.screens.OnboardingScreen
import com.cartoniq.magnus.ui.screens.SettingsScreen
import com.cartoniq.magnus.ui.screens.TERMS_SECTIONS
import com.cartoniq.magnus.ui.screens.toolById
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.MagnusTheme
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TOP_LEVEL = listOf("tools", "history", "notebook", "settings")

@Composable
fun MagnusApp(vm: AppViewModel) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    MagnusTheme(prefs.themeMode, prefs.accent) {
        CompositionLocalProvider(LocalHaptics provides prefs.haptics) {
            val c = LocalMC.current
            val activity = LocalContext.current as ComponentActivity
            LaunchedEffect(c.isDark) {
                val style = if (c.isDark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
                activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            var splash by rememberSaveable { mutableStateOf(true) }
            // 0 splash, 1 onboarding (first launch only), 2 the app
            val stage = Flow.stage(splash, prefs.onboarded)
            Box(Modifier.fillMaxSize().background(c.bg)) {
                Crossfade(targetState = stage, animationSpec = tween(280), label = "stage") { s ->
                    when (s) {
                        0 -> SplashScreen { splash = false }
                        1 -> OnboardingScreen { vm.completeOnboarding() }
                        else -> AppShell(vm)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- splash

@Composable
private fun SplashScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    // "Remove animations" in system settings sets the scale to 0: go straight to the app.
    val still = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val night = Color(0xFFFBF5E6); val pink = Color(0xFFFF78C8); val lav = Color(0xFF9B7FE8); val pearl = Color(0xFF1F1B2E)
    val glow = remember { Animatable(0f) }
    val graph = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    val loop = rememberInfiniteTransition(label = "night").animateFloat(
        0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "loop",
    )
    var finished by remember { mutableStateOf(false) }
    fun finish() { if (!finished) { finished = true; onDone() } }
    LaunchedEffect(Unit) {
        if (!still) {
            glow.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            graph.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            word.animateTo(1f, tween(500))
            delay(400)
        }
        finish()
    }
    val symbols = listOf("π" to (-130 to -230), "√" to (120 to -190), "+" to (-150 to -70), "÷" to (150 to -40), "×" to (-110 to 120), "∑" to (130 to 150))
    Box(Modifier.fillMaxSize().background(night).clickable { finish() }, contentAlignment = Alignment.Center) {
        // night sky: twinkling stars, a soft bloom of light and falling sakura petals
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0 until 30) {
                val x = ((i * 0.618f) % 1f) * size.width
                val y = ((i * 0.382f + 0.13f * (i % 5)) % 1f) * size.height
                val a = if (still) 0.6f else 0.25f + 0.75f * kotlin.math.abs(kotlin.math.sin((loop.value * 3f + i * 0.37f) * 3.1416f))
                drawCircle(pearl.copy(alpha = a * 0.8f), (1.2f + (i % 3) * 0.7f) * density, Offset(x, y))
            }
            val mid = Offset(size.width / 2f, size.height * 0.45f)
            drawCircle(pink.copy(alpha = 0.14f * glow.value), size.minDimension * 0.55f * glow.value, mid)
            drawCircle(lav.copy(alpha = (1f - glow.value) * 0.5f), size.minDimension * 0.6f * glow.value, mid, style = Stroke(2f * density))
            if (!still) for (i in 0 until 14) {
                val ph = (loop.value * 1.5f + i / 14f) % 1f
                val x = ((i * 0.37f) % 1f) * size.width + kotlin.math.sin(ph * 6.283f + i) * 24f
                val y = ph * (size.height + 40f) - 20f
                rotate(ph * 360f + i * 25f, Offset(x, y)) { drawOval(pink.copy(alpha = 0.45f), Offset(x - 9f, y - 5f), Size(18f, 10f)) }
            }
        }
        // maths symbols drifting up through the sky
        symbols.forEachIndexed { i, (ch, pos) ->
            Text(ch, style = T.title.copy(fontSize = 30.sp), color = pink,
                modifier = Modifier.offset(pos.first.dp, pos.second.dp).graphicsLayer {
                    val p = (loop.value * 2f + i / 6f) % 1f
                    alpha = if (still) 0f else kotlin.math.sin(p * 3.1416f) * 0.6f * glow.value
                    translationY = (0.5f - p) * 110f
                })
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // the logo, circled by one wobbly pen stroke
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(250.dp)) {
                    val ring = Path().apply {
                        for (k in 0..64) {
                            val a = k / 64f * 6.2832f * 1.04f
                            val r = size.minDimension * 0.46f * (1f + 0.025f * kotlin.math.sin(a * 3f))
                            val x = size.width / 2f + r * kotlin.math.cos(a - 1.2f); val y = size.height / 2f + r * kotlin.math.sin(a - 1.2f)
                            if (k == 0) moveTo(x, y) else lineTo(x, y)
                        }
                    }
                    val part = Path()
                    PathMeasure().apply { setPath(ring, false); getSegment(0f, length * graph.value, part, true) }
                    drawPath(part, pink, style = Stroke(4f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                Mascot(170.dp, light = glow.value)
            }
            Row(Modifier.padding(top = 24.dp)) {
                Brand.APP_NAME.forEachIndexed { i, ch ->
                    Text(ch.toString(), style = T.title.copy(fontSize = 38.sp, letterSpacing = 4.sp), color = pearl,
                        modifier = Modifier.graphicsLayer {
                            val p = (word.value * (Brand.APP_NAME.length + 2) - i).coerceIn(0f, 1f)
                            alpha = p; translationY = (1f - p) * 26f
                        })
                }
            }
            Text(Brand.TAGLINE, style = T.body, color = lav, modifier = Modifier.padding(top = 8.dp).graphicsLayer { alpha = ((word.value - 0.5f) * 2f).coerceIn(0f, 1f) })
        }
    }
}

// ---------------------------------------------------------------- shell

@Composable
private fun AppShell(vm: AppViewModel) {
    val c = LocalMC.current
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "tools"
    val topLevel = route in TOP_LEVEL
    val prefs by vm.prefs.collectAsStateWithLifecycle()

    val navigate: (String) -> Unit = { r ->
        when {
            r == "back" -> { nav.popBackStack() }
            r in TOP_LEVEL -> nav.navigate(r) { popUpTo("tools") { saveState = true }; launchSingleTop = true; restoreState = true }
            else -> nav.navigate(r) { launchSingleTop = true }
        }
    }

    val toolId = if (route.startsWith("tool/")) entry?.arguments?.getString("id") else null
    val title = when {
        toolId != null -> toolById(toolId)?.title ?: "MAGNUS"
        route.startsWith("note/") -> "Notebook page"
        route == "about" -> "About"
        route == "terms" -> "Terms"
        route == "licenses" -> "Licenses"
        route == "datainfo" -> "Data collection info"
        else -> "MAGNUS"
    }

    CompositionLocalProvider(LocalNavigate provides navigate) {
        Scaffold(
            containerColor = c.bg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (!topLevel) {
                    Column(Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
                        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconAction(Ic.Back, "Back") { nav.popBackStack() }
                            Text(title, style = T.title.copy(fontSize = 21.sp), color = c.text, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 2.dp))
                            if (toolId != null) {
                                val fav = toolId in prefs.favorites
                                IconAction(Ic.Star, if (fav) "Unpin from favourites" else "Pin to favourites", tint = if (fav) c.gold else c.muted, fill = if (fav) c.gold else null) { vm.toggleFavorite(toolId) }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                    }
                }
            },
            bottomBar = { if (topLevel) BottomBar(route, navigate) },
        ) { pad ->
            Box(
                Modifier.padding(pad).fillMaxSize()
                    .then(if (topLevel) Modifier.statusBarsPadding() else Modifier.navigationBarsPadding()),
            ) {
                NavHost(
                    navController = nav, startDestination = "tools", modifier = Modifier.fillMaxSize(),
                    enterTransition = { fadeIn(tween(200)) + slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 14 } },
                    exitTransition = { fadeOut(tween(120)) },
                    popEnterTransition = { fadeIn(tween(200)) },
                    popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(200)) { it / 14 } },
                ) {
                    composable("tools") { HomeScreen(vm) }
                    composable("history") { HistoryScreen(vm) }
                    composable("notebook") { NotebookScreen(vm) }
                    composable("settings") { SettingsScreen(vm) }
                    composable("tool/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e: NavBackStackEntry ->
                        val id = e.arguments?.getString("id") ?: ""
                        val tool = toolById(id)
                        if (tool != null) tool.content(vm) else ToolColumn { MessageCard("I couldn't find that tool.", Mood.Think) }
                    }
                    composable("note/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e: NavBackStackEntry ->
                        NoteEditorScreen(vm, e.arguments?.getLong("id") ?: 0L)
                    }
                    composable("about") { AboutScreen() }
                    composable("terms") { InfoScreen(TERMS_SECTIONS) }
                    composable("licenses") { InfoScreen(LICENSE_SECTIONS) }
                    composable("datainfo") { InfoScreen(DATA_SECTIONS) }
                }
            }
        }
    }
}

@Composable
private fun IconAction(ic: Ic, description: String, tint: Color = LocalMC.current.text, fill: Color? = null, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).semantics { contentDescription = description }.bounce(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { MIcon(ic, tint, 24.dp, fill = fill) }
}

private class NavItem(val route: String, val icon: Ic, val label: String)

@Composable
private fun BottomBar(current: String, navigate: (String) -> Unit) {
    val c = LocalMC.current
    val items = listOf(NavItem("tools", Ic.Grid, "Tools"), NavItem("history", Ic.History, "History"), NavItem("notebook", Ic.Notebook, "Notebook"), NavItem("settings", Ic.Sliders, "Settings"))
    Column(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
        Row(Modifier.fillMaxWidth().height(62.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            items.forEach { item ->
                val sel = item.route == current
                val bar by animateFloatAsState(if (sel) 1f else 0f, tween(220), label = "bar")
                Column(
                    Modifier.weight(1f).fillMaxSize().semantics { contentDescription = item.label }.bounce { if (!sel) navigate(item.route) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.width(22.dp * bar).height(3.dp).background(c.primary, RoundedCornerShape(2.dp)))
                    Box(Modifier.height(7.dp))
                    MIcon(item.icon, if (sel) c.text else c.muted, 24.dp, strokeWidth = if (sel) 2f else 1.8f)
                    Text(item.label, style = T.small.copy(fontSize = 11.5.sp, fontWeight = if (sel) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium), color = if (sel) c.text else c.muted, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
