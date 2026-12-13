package com.cartoniq.magnus.ui.screens

import androidx.compose.runtime.remember
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.AdBanner
import com.cartoniq.magnus.ui.tools.MyFormulasScreen
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.Ic
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.LocalNavigate
import com.cartoniq.magnus.ui.components.MIcon
import com.cartoniq.magnus.ui.components.Mascot
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Mood
import com.cartoniq.magnus.ui.components.bounce
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.ui.tools.CalculusScreen
import com.cartoniq.magnus.ui.tools.ChemistryScreen
import com.cartoniq.magnus.ui.tools.ConverterScreen
import com.cartoniq.magnus.ui.tools.DataStorageScreen
import com.cartoniq.magnus.ui.tools.DateTimeScreen
import com.cartoniq.magnus.ui.tools.EngineeringScreen
import com.cartoniq.magnus.ui.tools.EverydayScreen
import com.cartoniq.magnus.ui.tools.FinanceScreen
import com.cartoniq.magnus.ui.tools.GeometryScreen
import com.cartoniq.magnus.ui.tools.GraphScreen
import com.cartoniq.magnus.ui.tools.LibraryScreen
import com.cartoniq.magnus.ui.tools.MatrixScreen
import com.cartoniq.magnus.ui.tools.NumberLabScreen
import com.cartoniq.magnus.ui.tools.PercentScreen
import com.cartoniq.magnus.ui.tools.PhysicsScreen
import com.cartoniq.magnus.ui.tools.ProgrammerScreen
import com.cartoniq.magnus.ui.tools.RandomScreen
import com.cartoniq.magnus.ui.tools.ScanScreen
import com.cartoniq.magnus.ui.tools.ScientificScreen
import com.cartoniq.magnus.ui.tools.SolverScreen
import com.cartoniq.magnus.ui.tools.StatsScreen
import com.cartoniq.magnus.viewmodel.AppViewModel

class Tool(
    val id: String, val title: String, val tagline: String, val icon: Ic, val group: Int, val keywords: String,
    val route: String? = null, val content: @Composable (AppViewModel) -> Unit,
)

val GROUPS = listOf("Calculate", "Maths", "Money & time", "Science & tech", "Tools & learning")

val TOOLS: List<Tool> = listOf(
    Tool("scientific", "Scientific", "Trig, logs, powers, answer memory", Ic.Calculator, 0, "calculator sin cos tan log ln factorial percent") { ScientificScreen(it) },
    Tool("solver", "Solver & Assistant", "Equations with steps, plus an offline assistant", Ic.Sparkle, 0, "solve equation system quadratic algebra homework ai steps") { SolverScreen(it) },
    Tool("graph", "Graphing", "2D curves and 3D surfaces", Ic.Graph, 0, "plot graph function curve 3d surface intersection zeros") { GraphScreen(it) },
    Tool("percent", "Percent & Profit", "Discounts, margins, ratios, fractions", Ic.Percent, 0, "percentage discount profit loss margin markup ratio proportion fraction") { PercentScreen(it) },
    Tool("everyday", "Everyday Helper", "Tips, fuel, unit price, speed", Ic.Heart, 0, "tip split bill fuel trip unit price compare speed distance time") { EverydayScreen(it) },
    Tool("myformulas", "My Formulas", "Save your own formulas and reuse them", Ic.Calculator, 4, "custom formula save reuse equation template variables own") { MyFormulasScreen(it) },

    Tool("calculus", "Calculus", "Derivatives, integrals, limits, series", Ic.Integral, 1, "derivative integral limit taylor series roots extrema differentiate") { CalculusScreen(it) },
    Tool("matrix", "Matrix & Vectors", "Determinant, inverse, eigenvalues", Ic.Matrix, 1, "matrix determinant inverse eigen rank linear algebra vector dot cross") { MatrixScreen(it) },
    Tool("stats", "Statistics", "Data, regression, probability", Ic.BarChart, 1, "mean median mode standard deviation regression binomial normal poisson probability bayes") { StatsScreen(it) },
    Tool("geometry", "Geometry", "Shapes, solids, triangles", Ic.Triangle, 1, "area volume perimeter circle triangle sphere cylinder cone polygon coordinates") { GeometryScreen(it) },
    Tool("numberlab", "Number Lab", "Primes, factors, modular maths", Ic.Hash, 1, "prime factor gcd lcm fibonacci modular totient divisor number theory") { NumberLabScreen(it) },

    Tool("finance", "Finance", "EMI, SIP, interest, tax, GST", Ic.Banknote, 2, "loan emi sip investment interest fd rd cagr income tax gst vat money") { FinanceScreen(it) },
    Tool("converter", "Converters", "Units and live currency", Ic.Exchange, 2, "unit length mass temperature currency exchange rate convert speed area volume") { ConverterScreen(it) },
    Tool("datetime", "Date & Time", "Differences, age, time zones", Ic.Clock, 2, "date difference age birthday countdown weekday time zone hours worked") { DateTimeScreen(it) },
    Tool("datastore", "Data Storage", "KB, MiB, download times", Ic.Database, 2, "bytes kilobyte megabyte gigabyte terabyte storage transfer time bandwidth") { DataStorageScreen(it) },

    Tool("physics", "Physics", "Motion, forces, waves, gas", Ic.Atom, 3, "kinematics projectile force energy gravity orbit lens snell gas relativity coulomb") { PhysicsScreen(it) },
    Tool("chemistry", "Chemistry", "Molar mass, periodic table, pH", Ic.Flask, 3, "molar mass periodic table element balance equation molarity ph gas law stoichiometry") { ChemistryScreen(it) },
    Tool("engineering", "Engineering", "Ohm, RLC, filters, decibels", Ic.Wave, 3, "electrical ohm resistor capacitor inductor rlc divider db power factor three phase") { EngineeringScreen(it) },
    Tool("programmer", "Programmer", "Bases, bits, floats, hashes", Ic.Code, 3, "binary hex octal bitwise float ieee base64 sha md5 crc") { ProgrammerScreen(it) },

    Tool("scan", "OCR Scanner", "Photo to equation to answer", Ic.Scan, 4, "scan camera photo ocr text recognise equation image") { ScanScreen(it) },
    Tool("library", "Formulas & Constants", "Look up, copy, reuse", Ic.Book, 4, "formula constants physical speed of light planck reference cheat sheet") { LibraryScreen(it) },
    Tool("notebook", "Notebook & History", "Maths that updates as you type", Ic.Notebook, 4, "notes notebook history variables sheet lines saved", route = "notebook") { },
    Tool("random", "Random & Practice", "Numbers, dice, passwords, drills", Ic.Dice, 4, "random number dice coin password picker generator practice quiz equation generator") { RandomScreen(it) },
)

fun toolById(id: String): Tool? = TOOLS.firstOrNull { it.id == id }

/** Typing a sum into the search bar answers it on the spot, offline, with the same engine as the Solver. */
private fun quickAnswer(text: String, vm: AppViewModel): String? {
    if (text.length < 3 || text.none { it.isDigit() }) return null
    com.cartoniq.magnus.engine.Convert.parse(text)?.let { return it }
    val looksLikeMaths = text.any { it in "+-*/^%=×÷!" } || text.contains(" of ", ignoreCase = true) || Regex("[a-zA-Z]+\\(").containsMatchIn(text)
    if (!looksLikeMaths) return null
    return try { com.cartoniq.magnus.engine.Solver.solve(text, vm.angle).answer.lines().joinToString("   ") } catch (e: Exception) { null }
}

@Composable
fun HomeScreen(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val nav = LocalNavigate.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = query.isNotEmpty()) { query = "" }

    val q = query.trim().lowercase()
    val quick = remember(query, prefs.degrees) { quickAnswer(query.trim(), vm) }
    val searching = q.isNotEmpty()
    val matches = if (!searching) emptyList() else TOOLS.filter { it.title.lowercase().contains(q) || it.tagline.lowercase().contains(q) || it.keywords.contains(q) }
    val favs = prefs.favorites.mapNotNull { toolById(it) }
    val recents = prefs.recents.mapNotNull { toolById(it) }.filter { r -> favs.none { it.id == r.id } }.take(4)

    fun open(t: Tool) {
        vm.noteToolOpened(t.id)
        nav(t.route ?: "tool/${t.id}")
    }
    fun pin(t: Tool) {
        val fav = t.id in prefs.favorites
        vm.toggleFavorite(t.id)
        Actions.toast(ctx, if (fav) "Unpinned ${t.title}" else "Pinned ${t.title}")
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(340.dp), modifier = Modifier.widthIn(max = 1000.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 80.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("MAGNUS", style = T.title.copy(fontSize = 26.sp, letterSpacing = 3.sp), color = c.text)
                            Text("Beyond Calculation", style = T.small.copy(fontSize = 13.sp), color = c.muted)
                        }
                        Mascot(60.dp, mood = Mood.Happy)
                    }
                    KField("", query, { query = it }, hint = "Search tools, or type: 12*7, 20% off 500, 5 km to miles", keyboard = KeyboardType.Text)
                }
            }
            if (!searching && favs.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PINNED", style = T.label, color = c.muted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(favs, key = { it.id }) { t -> Pill(t) { open(t) } } }
                }
            }
            if (!searching && recents.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("RECENT", style = T.label, color = c.muted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(recents, key = { it.id }) { t -> Pill(t) { open(t) } } }
                }
            }
            if (searching && quick != null) item(span = { GridItemSpan(maxLineSpan) }) {
                KCard(Modifier.fillMaxWidth(), tint = c.pastel[0]) {
                    Text("QUICK ANSWER", style = T.label, color = c.muted)
                    Text(quick, style = T.big, color = c.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KButton("Copy", { Actions.copy(ctx, "Result", quick) }, Modifier.weight(1f))
                        KButton("Save to history", { vm.addHistory("quick", query.trim(), quick); Actions.toast(ctx, "Saved") }, Modifier.weight(1f), KStyle.Soft)
                    }
                    KButton("Share as picture", { com.cartoniq.magnus.core.ShareCard.share(ctx, query.trim(), quick) }, Modifier.fillMaxWidth(), KStyle.Ghost)
                }
            }
            if (searching) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    if (matches.isEmpty()) { if (quick == null) MessageCard("No tool matches \"$query\". Try a simpler word like loan, area or pH.") }
                    else ToolGroup("Results", matches, prefs.favorites, ::open, ::pin)
                }
            } else {
                GROUPS.forEachIndexed { gi, name ->
                    item(key = "group-$gi") { ToolGroup(name, TOOLS.filter { it.group == gi }, prefs.favorites, ::open, ::pin) }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Hint("Tip: press and hold a tool to pin it to the top.", Modifier.padding(top = 2.dp)) }
            }
        }
        AdBanner(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ToolGroup(name: String, tools: List<Tool>, favorites: List<String>, onOpen: (Tool) -> Unit, onPin: (Tool) -> Unit) {
    val c = LocalMC.current
    val shape = RoundedCornerShape(14.dp)
    Column {
        Text(name.uppercase(), style = T.label, color = c.muted, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().background(c.surface, shape).border(1.dp, c.line, shape)) {
            tools.forEachIndexed { i, t ->
                if (i > 0) Box(Modifier.padding(start = 68.dp).fillMaxWidth().height(1.dp).background(c.line))
                Row(
                    Modifier.fillMaxWidth().bounce(onLongClick = { onPin(t) }) { onOpen(t) }.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(42.dp).background(c.tile[t.group % c.tile.size], RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                        MIcon(t.icon, Color(0xFF1F1B2E), 24.dp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = T.h2, color = c.text, maxLines = 1)
                        Text(t.tagline, style = T.small.copy(fontSize = 13.sp), color = c.muted, maxLines = 1)
                    }
                    if (t.id in favorites) MIcon(Ic.Star, c.gold, 18.dp, fill = c.gold) else MIcon(Ic.Chevron, c.muted, 18.dp)
                }
            }
        }
    }
}

@Composable
private fun Pill(t: Tool, onClick: () -> Unit) {
    val c = LocalMC.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.bounce(onClick = onClick).background(c.surface, shape).border(1.dp, c.line, shape).padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(32.dp).background(c.tile[t.group % c.tile.size], RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) { MIcon(t.icon, Color(0xFF1F1B2E), 19.dp) }
        Text(t.title, style = T.body.copy(fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.text, maxLines = 1)
    }
}
