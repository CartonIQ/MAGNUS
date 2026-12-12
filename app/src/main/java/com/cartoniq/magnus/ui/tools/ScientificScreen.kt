package com.cartoniq.magnus.ui.tools

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.engine.Env
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.evaluate
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.Segmented
import com.cartoniq.magnus.ui.components.bounce
import com.cartoniq.magnus.ui.theme.Display
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel

private enum class KeyKind { Num, Op, Fn, Util, Equals }
private class KeyDef(val label: String, val kind: KeyKind, val tap: () -> Unit)

private fun closeParens(s: String): String {
    val open = s.count { it == '(' } - s.count { it == ')' }
    return if (open > 0) s + ")".repeat(open) else s
}

@Composable
fun ScientificScreen(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val incoming by vm.toScientific.collectAsStateWithLifecycle()

    var expr by rememberSaveable { mutableStateOf("") }
    var showTape by remember { mutableStateOf(false) }
    val tape = remember { androidx.compose.runtime.mutableStateListOf<Pair<String, String>>() }
    var shown by rememberSaveable { mutableStateOf("") }
    var errorText by rememberSaveable { mutableStateOf("") }
    var ans by rememberSaveable { mutableStateOf(0.0) }
    var fresh by rememberSaveable { mutableStateOf(false) }
    var second by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(incoming) {
        val inc = incoming
        if (inc != null) {
            expr = if (fresh || expr.isEmpty()) inc else expr + inc
            fresh = false; shown = ""; errorText = ""
            vm.consumeScientific()
        }
    }

    fun type(tok: String, operator: Boolean = false) {
        errorText = ""
        if (fresh) {
            expr = if (operator) "Ans$tok" else tok
            fresh = false; shown = ""
        } else expr += tok
    }

    fun backspace() {
        errorText = ""
        if (fresh) { fresh = false; shown = ""; return }
        val m = Regex("([a-z0-9]+\\(|Ans|√\\()$").find(expr)
        expr = if (m != null) expr.dropLast(m.value.length) else expr.dropLast(1)
    }

    if (showTape) androidx.compose.material3.AlertDialog(
        onDismissRequest = { showTape = false },
        confirmButton = { KButton("Close", { showTape = false }, style = KStyle.Soft) },
        title = { Text("Tape", style = T.h2, color = c.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tape.isEmpty()) Text("Results from this session appear here. Tap one to reuse it.", style = T.body, color = c.muted)
                tape.forEach { (e, r) ->
                    com.cartoniq.magnus.ui.components.KCard(Modifier.fillMaxWidth(), onClick = { type(r); showTape = false }) {
                        Text(e, style = T.small, color = c.muted)
                        Text("= $r", style = T.h2, color = c.text)
                    }
                }
            }
        },
    )

    fun clearAll() { expr = ""; shown = ""; errorText = ""; fresh = false }

    val angle = vm.angle
    val envFor = { Env(mutableMapOf("ans" to ans), angle) }

    fun equals() {
        if (expr.isBlank() || fresh) return
        try {
            val v = evaluate(closeParens(expr), envFor())
            val text = Fmt.num(v, prefs.digits, prefs.group)
            shown = text; ans = v; fresh = true; errorText = ""
            vm.addHistory("scientific", closeParens(expr), text)
            tape.add(0, closeParens(expr) to text)
            if (tape.size > 30) tape.removeAt(tape.size - 1)
        } catch (e: MathError) {
            errorText = e.message ?: "Can't calculate that"
        } catch (e: Exception) {
            errorText = "Can't calculate that"
        }
    }

    val preview = remember(expr, ans, angle, prefs.digits, prefs.group) {
        if (expr.isBlank() || fresh) "" else try {
            Fmt.num(evaluate(closeParens(expr), Env(mutableMapOf("ans" to ans), angle)), prefs.digits, prefs.group)
        } catch (e: MathError) { "" }
    }
    val resultText = if (errorText.isNotEmpty()) errorText else shown.ifEmpty { preview }
    val fractionHint = if (fresh && shown.isNotEmpty()) Fmt.frac(ans) else null

    val keys: List<List<KeyDef>> = listOf(
        listOf(
            KeyDef(if (second) "2nd ●" else "2nd", KeyKind.Util) { second = !second },
            KeyDef(if (second) "sin⁻¹" else "sin", KeyKind.Fn) { type(if (second) "asin(" else "sin("); second = false },
            KeyDef(if (second) "cos⁻¹" else "cos", KeyKind.Fn) { type(if (second) "acos(" else "cos("); second = false },
            KeyDef(if (second) "tan⁻¹" else "tan", KeyKind.Fn) { type(if (second) "atan(" else "tan("); second = false },
            KeyDef("⌫", KeyKind.Util) { backspace() },
        ),
        listOf(
            KeyDef(if (second) "eˣ" else "ln", KeyKind.Fn) { type(if (second) "exp(" else "ln("); second = false },
            KeyDef(if (second) "10ˣ" else "log", KeyKind.Fn) { type(if (second) "10^(" else "log("); second = false },
            KeyDef(if (second) "∛" else "√", KeyKind.Fn) { type(if (second) "cbrt(" else "√("); second = false },
            KeyDef(if (second) "x³" else "x²", KeyKind.Fn) { type(if (second) "^3" else "^2", true); second = false },
            KeyDef("AC", KeyKind.Util) { clearAll() },
        ),
        listOf(
            KeyDef("(", KeyKind.Fn) { type("(") },
            KeyDef(")", KeyKind.Fn) { type(")") },
            KeyDef(if (second) "nCr" else "x!", KeyKind.Fn) { if (second) { type("ncr("); second = false } else type("!", true) },
            KeyDef(if (second) "," else "%", KeyKind.Fn) { if (second) { type(","); second = false } else type("%", true) },
            KeyDef("÷", KeyKind.Op) { type("÷", true) },
        ),
        listOf(
            KeyDef("7", KeyKind.Num) { type("7") }, KeyDef("8", KeyKind.Num) { type("8") }, KeyDef("9", KeyKind.Num) { type("9") },
            KeyDef(if (second) "ʸ√" else "xʸ", KeyKind.Fn) { if (second) { type("root("); second = false } else type("^", true) },
            KeyDef("×", KeyKind.Op) { type("×", true) },
        ),
        listOf(
            KeyDef("4", KeyKind.Num) { type("4") }, KeyDef("5", KeyKind.Num) { type("5") }, KeyDef("6", KeyKind.Num) { type("6") },
            KeyDef("π", KeyKind.Fn) { type("π") },
            KeyDef("−", KeyKind.Op) { type("−", true) },
        ),
        listOf(
            KeyDef("1", KeyKind.Num) { type("1") }, KeyDef("2", KeyKind.Num) { type("2") }, KeyDef("3", KeyKind.Num) { type("3") },
            KeyDef("e", KeyKind.Fn) { type("\u212F") },
            KeyDef("+", KeyKind.Op) { type("+", true) },
        ),
        listOf(
            KeyDef("0", KeyKind.Num) { type("0") }, KeyDef(".", KeyKind.Num) { type(".") },
            KeyDef("Ans", KeyKind.Fn) { type("Ans") },
            KeyDef("EXP", KeyKind.Fn) { type("E") },
            KeyDef("=", KeyKind.Equals) { equals() },
        ),
    )

    @Composable
    fun DisplayPanel(modifier: Modifier) {
        val shape = RoundedCornerShape(16.dp)
        Column(
            modifier.background(c.surface, shape).border(1.dp, c.line, shape).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Segmented(listOf("DEG", "RAD"), if (prefs.degrees) 0 else 1, { i -> vm.updatePrefs { it.copy(degrees = i == 0) } }, Modifier.widthIn(min = 120.dp, max = 140.dp))
                if (second) Text("2nd", style = T.label, color = c.accentText)
                Box(Modifier.weight(1f))
                KButton("Tape", { showTape = true }, style = KStyle.Ghost, small = true)
                KButton("Copy", {
                    val t = if (shown.isNotEmpty()) shown else preview
                    if (t.isNotEmpty()) Actions.copy(ctx, "MAGNUS result", t) else Actions.toast(ctx, "Nothing to copy yet")
                }, style = KStyle.Ghost, small = true)
            }
            Box(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState(), reverseScrolling = true)) {
                Text(
                    expr.ifEmpty { "0" }, style = T.h2.copy(fontSize = 24.sp, fontWeight = FontWeight.Medium),
                    color = if (expr.isEmpty()) c.muted else c.text, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                resultText.ifEmpty { " " },
                style = T.big.copy(fontSize = if (resultText.length > 16) 26.sp else 40.sp),
                color = when {
                    errorText.isNotEmpty() -> c.danger
                    fresh -> c.text
                    else -> c.muted
                },
                textAlign = TextAlign.End, maxLines = 2, modifier = Modifier.fillMaxWidth(),
            )
            if (fractionHint != null) Text("= $fractionHint", style = T.small, color = c.muted, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        }
    }

    @Composable
    fun KeypadPanel(modifier: Modifier) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            keys.forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { k ->
                        val is2nd = k.label.startsWith("2nd")
                        val shape = RoundedCornerShape(12.dp)
                        val bg = when {
                            k.kind == KeyKind.Equals -> c.primary
                            is2nd && second -> c.primary
                            k.kind == KeyKind.Num -> c.surface
                            k.kind == KeyKind.Op -> c.pastel[0]
                            else -> c.surface2
                        }
                        val fg = when {
                            k.kind == KeyKind.Equals || (is2nd && second) -> c.onPrimary
                            k.label == "AC" -> c.danger
                            else -> c.text
                        }
                        val edge = when {
                            k.kind == KeyKind.Equals -> Modifier.border(1.5.dp, c.ink, shape)
                            k.kind == KeyKind.Num -> Modifier.border(1.dp, c.line, shape)
                            else -> Modifier
                        }
                        Box(
                            Modifier.weight(1f).fillMaxSize().heightIn(min = 40.dp).bounce { k.tap() }
                                .background(bg, shape).then(edge),
                            contentAlignment = Alignment.Center,
                        ) {
                            val big = k.kind == KeyKind.Num || k.kind == KeyKind.Equals || k.kind == KeyKind.Op
                            Text(
                                k.label.removeSuffix(" ●"),
                                style = (if (big) T.title.copy(fontSize = 23.sp, fontWeight = FontWeight.Medium) else T.body.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp)),
                                color = fg, maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth > maxHeight * 1.15f
        if (wide) {
            Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DisplayPanel(Modifier.weight(0.9f).fillMaxSize())
                KeypadPanel(Modifier.weight(1.3f).fillMaxSize())
            }
        } else {
            Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DisplayPanel(Modifier.fillMaxWidth().weight(0.3f).heightIn(min = 150.dp))
                KeypadPanel(Modifier.fillMaxWidth().weight(0.7f))
            }
        }
    }
}

