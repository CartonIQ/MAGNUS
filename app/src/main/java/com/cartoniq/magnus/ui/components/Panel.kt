package com.cartoniq.magnus.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.engine.AngleMode
import com.cartoniq.magnus.engine.Env
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.evaluate
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel

/** One input of a calculator panel. [opts] makes it a choice (value = index). [text] makes it a plain text box. */
class F(
    val key: String,
    val label: String,
    val def: String = "",
    val suffix: String = "",
    val opts: List<String>? = null,
    val text: Boolean = false,
    val optional: Boolean = false,
    val hint: String = "",
    val lines: Int = 1,
)

/** One line of output. */
class Out(val label: String, val value: String, val big: Boolean = false, val wide: Boolean = false)

private class Outcome(val rows: List<Out>, val error: String?, val waiting: Boolean)

/** Thrown when a required field is still empty (the panel just waits, no error shown). */
class BlankInput : Exception()

/** Reads field values. Numbers may be expressions such as 5000*12 or 1/3. */
class V(private val raw: Map<String, String>, private val labels: Map<String, String>, val angle: AngleMode) {
    fun s(key: String): String = raw[key] ?: ""
    fun i(key: String): Int = raw[key]?.toIntOrNull() ?: 0
    fun dn(key: String): Double? {
        val t = s(key).trim()
        if (t.isEmpty()) return null
        return try { evaluate(t, Env(angle = angle)) } catch (e: MathError) { throw MathError("${labels[key] ?: key}: ${e.message}") }
    }
    fun d(key: String): Double = dn(key) ?: throw BlankInput()
    fun pos(key: String): Double { val x = d(key); if (x <= 0) throw MathError("${labels[key] ?: key} must be above 0"); return x }
    fun nonNeg(key: String): Double { val x = d(key); if (x < 0) throw MathError("${labels[key] ?: key} can't be negative"); return x }
    fun int(key: String): Int {
        val x = d(key)
        if (x != Math.floor(x) || Math.abs(x) > 2e9) throw MathError("${labels[key] ?: key} must be a whole number")
        return x.toInt()
    }
}

fun copyText(rows: List<Out>) = rows.joinToString("\n") { "${it.label}: ${it.value}" }

@Composable
fun ResultCard(rows: List<Out>, onSave: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    if (rows.isEmpty()) return
    KCard(modifier.fillMaxWidth(), tint = c.pastel[1]) {
        Text("RESULT", style = T.label, color = c.muted)
        rows.forEachIndexed { i, r ->
            val prev = rows.getOrNull(i - 1)
            val plainDetail = r.value.isNotEmpty() && !r.big && !r.wide
            if (plainDetail && prev != null && prev.value.isNotEmpty() && !prev.big) DashedRule(Modifier.padding(vertical = 2.dp))
            if (r.value.isEmpty()) {
                Text(r.label.uppercase(), style = T.label, color = c.muted, modifier = Modifier.padding(top = 8.dp))
            } else if (r.wide) {
                Text(r.label, style = T.small, color = c.muted)
                Text(r.value, style = T.mono.copy(color = c.text, fontSize = 15.sp), modifier = Modifier.fillMaxWidth())
            } else if (r.big) {
                Text(r.label, style = T.small, color = c.muted)
                Text(r.value, style = T.big.copy(fontSize = if (r.value.length > 14) 24.sp else 34.sp), color = c.text)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Text(r.label, style = T.body, color = c.muted, modifier = Modifier.weight(0.5f))
                    Text(r.value, style = T.body.copy(color = c.text, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), textAlign = TextAlign.End, modifier = Modifier.weight(0.5f))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            KButton("Copy", { Actions.copy(ctx, "MAGNUS result", copyText(rows)) }, Modifier.weight(1f), KStyle.Soft, small = true)
            if (onSave != null) KButton("Save", { onSave(); Actions.toast(ctx, "Saved to History") }, Modifier.weight(1f), KStyle.Soft, small = true)
        }
    }
}

/**
 * A complete little calculator: inputs on top, live results below. [name] keeps typed values when you switch tabs or rotate.
 * [calc] runs on every change and may throw MathError (shown kindly) or BlankInput (waits quietly).
 */
@Composable
fun Panel(
    vm: AppViewModel,
    name: String,
    fields: List<F>,
    calc: (V) -> List<Out>,
    summary: ((V) -> String)? = null,
    extra: @Composable (List<Out>, V) -> Unit = { _, _ -> },
) {
    val c = LocalMC.current
    var texts by rememberSaveable(name) { mutableStateOf(fields.map { it.def }) }
    val labels = remember(name) { fields.associate { it.key to it.label } }
    val angleMode = vm.angle
    val values = fields.indices.associate { fields[it].key to texts.getOrElse(it) { "" } }

    val v = V(values, labels, angleMode)
    // Heavy maths must not re-run on every redraw (focus changes, keyboard animation...): only when an input changes.
    val outcome = remember(name, texts, angleMode) {
        try {
            Outcome(calc(v), null, false)
        } catch (e: BlankInput) {
            Outcome(emptyList(), null, true)
        } catch (e: MathError) {
            Outcome(emptyList(), e.message, false)
        } catch (e: StackOverflowError) {
            Outcome(emptyList(), "That is too complicated to work out here", false)
        } catch (e: Exception) {
            Outcome(emptyList(), "That doesn't look right. Check the numbers you typed.", false)
        }
    }
    val err = outcome.error
    val outRows = outcome.rows
    val isWaiting = outcome.waiting

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            fields.forEachIndexed { idx, f ->
                val cur = texts.getOrElse(idx) { f.def }
                val set: (String) -> Unit = { nv -> texts = texts.toMutableList().also { l -> l[idx] = nv } }
                if (f.opts != null) {
                    Chips(f.opts, cur.toIntOrNull() ?: 0, { set(it.toString()) }, Modifier.fillMaxWidth())
                } else {
                    KField(
                        label = f.label + if (f.optional) " (optional)" else "", value = cur, onChange = set,
                        hint = f.hint, suffix = f.suffix,
                        keyboard = if (f.text) KeyboardType.Text else KeyboardType.Decimal,
                        singleLine = f.lines == 1, minLines = f.lines, mono = f.text && f.lines > 1,
                    )
                }
            }
        }
        if (err != null) MessageCard(err, Mood.Think)
        else if (isWaiting) Hint("Fill in the empty boxes above and the answer appears here.", Modifier.padding(horizontal = 8.dp))
        ResultCard(outRows, onSave = if (outRows.isNotEmpty()) {
            {
                val head = outRows.firstOrNull { it.big } ?: outRows.first()
                vm.addHistory(name.substringBefore("-"), (try { summary?.invoke(v) } catch (e: Exception) { null }) ?: head.label, head.value)
            }
        } else null)
        if (outRows.isNotEmpty()) extra(outRows, v)
    }
}

/** Tab chips on top, one [Panel] (or anything else) below. */
@Composable
fun TabbedTool(titles: List<String>, key: String, content: @Composable (Int) -> Unit) {
    var sel by rememberSaveable(key) { mutableStateOf(0) }
    ToolColumn {
        Chips(titles, sel, { sel = it }, Modifier.fillMaxWidth())
        content(sel)
    }
}
