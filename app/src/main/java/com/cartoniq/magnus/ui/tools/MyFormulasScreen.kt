package com.cartoniq.magnus.ui.tools

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.Solver
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.ToolColumn
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import org.json.JSONArray
import org.json.JSONObject

/** Formulas the person saved, kept only on this phone. */
private object MyFormulas {
    private const val FILE = "magnus_formulas"
    private val WORD = Regex("[A-Za-z_][A-Za-z_0-9]*")
    private val RESERVED = setOf("sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "log", "ln", "sqrt", "cbrt", "abs", "exp", "pi", "e", "mod")

    fun load(c: Context): List<Pair<String, String>> = try {
        val a = JSONArray(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("list", "[]"))
        List(a.length()) { a.getJSONObject(it).let { o -> o.getString("n") to o.getString("f") } }
    } catch (e: Exception) { emptyList() }

    fun save(c: Context, l: List<Pair<String, String>>) {
        val a = JSONArray(); l.forEach { a.put(JSONObject().put("n", it.first).put("f", it.second)) }
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("list", a.toString()).apply()
    }

    fun variables(expr: String) = WORD.findAll(expr).map { it.value }.filter { it.lowercase() !in RESERVED }.distinct().toList()

    /** Replaces every variable with its typed value in brackets. Throws MathError if one is missing. */
    fun fill(expr: String, values: Map<String, String>) = WORD.replace(expr) { m ->
        if (m.value.lowercase() in RESERVED) m.value
        else "(" + (values[m.value]?.trim().orEmpty().ifEmpty { throw MathError("Fill in a value for ${m.value}") }) + ")"
    }
}

@Composable
fun MyFormulasScreen(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(MyFormulas.load(ctx)) }
    var name by rememberSaveable { mutableStateOf("") }
    var expr by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(-1) }
    var values by remember { mutableStateOf(mapOf<String, String>()) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    ToolColumn {
        KCard(Modifier.fillMaxWidth()) {
            Text("Save a formula", style = T.h2, color = c.text)
            KField("Name", name, { name = it }, keyboard = KeyboardType.Text, hint = "e.g. Triangle area")
            KField("Formula", expr, { expr = it }, keyboard = KeyboardType.Text, hint = "e.g. b*h/2")
            KButton("Save formula", {
                list = list + (name.trim() to expr.trim()); MyFormulas.save(ctx, list)
                name = ""; expr = ""
            }, Modifier.fillMaxWidth(), enabled = name.isNotBlank() && expr.isNotBlank())
            Hint("Use letters for the numbers you'll type later. Example: P*r*t/100 asks for P, r and t.")
        }

        if (list.isEmpty()) MessageCard("No saved formulas yet. Save one above and it stays on this phone.")
        list.forEachIndexed { i, (n, f) ->
            KCard(Modifier.fillMaxWidth(), tint = if (i == selected) c.pastel[1] else null) {
                Text(n, style = T.h2, color = c.text)
                Text(f, style = T.body, color = c.muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    KButton(if (i == selected) "Close" else "Use", { selected = if (i == selected) -1 else i; values = emptyMap(); result = null; error = null }, Modifier.weight(1f))
                    KButton("Delete", {
                        list = list.filterIndexed { k, _ -> k != i }; MyFormulas.save(ctx, list)
                        if (selected == i) selected = -1 else if (selected > i) selected -= 1
                    }, Modifier.weight(1f), KStyle.Soft)
                }
                if (i == selected) {
                    MyFormulas.variables(f).forEach { v ->
                        KField(v, values[v].orEmpty(), { t -> values = values + (v to t) }, keyboard = KeyboardType.Decimal, hint = "Value of $v")
                    }
                    KButton("Calculate", {
                        error = null; result = null
                        try {
                            val sub = MyFormulas.fill(f, values)
                            val r = Solver.solve(sub, vm.angle).answer.lines().joinToString("  ")
                            result = r; vm.addHistory("formulas", "$n: $sub", r)
                        } catch (e: MathError) { error = e.message }
                        catch (e: Exception) { error = "I couldn't work that out. Check the formula and values." }
                    }, Modifier.fillMaxWidth())
                    error?.let { MessageCard(it) }
                    result?.let { Text(it, style = T.h2.copy(fontSize = 22.sp), color = c.text) }
                }
            }
        }
    }
}
