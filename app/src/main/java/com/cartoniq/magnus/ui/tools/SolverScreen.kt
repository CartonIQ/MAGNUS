package com.cartoniq.magnus.ui.tools

import com.cartoniq.magnus.ui.screens.Brain
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.SolveResult
import com.cartoniq.magnus.engine.Solver
import com.cartoniq.magnus.net.NetError
import com.cartoniq.magnus.ui.components.Chips
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.LocalNavigate
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Mood
import com.cartoniq.magnus.ui.components.Mascot
import com.cartoniq.magnus.ui.components.ToolColumn
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import kotlinx.coroutines.launch

private val EXAMPLES = listOf("2x + 3 = 11", "x^2 - 5x + 6 = 0", "x + y = 10; x - y = 2", "cos(x) = x", "sqrt(144) / 3 + 2^5")

@Composable
fun SolverScreen(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val nav = LocalNavigate.current
    val scope = rememberCoroutineScope()
    val incoming by vm.toSolver.collectAsStateWithLifecycle()

    var input by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(0) }
    var offline by remember { mutableStateOf<SolveResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var chat by remember { mutableStateOf(Brain.history(ctx)) }
    var mems by remember { mutableStateOf(Brain.memories(ctx)) }

    LaunchedEffect(incoming) {
        val inc = incoming
        if (inc != null) { input = inc; offline = null; error = null; vm.consumeSolver() }
    }

    fun solveOffline() {
        error = null; offline = null
        try {
            val r = Solver.solve(input, vm.angle)
            offline = r
            vm.addHistory("solver", input.trim().replace("\n", "; "), r.answer.lines().joinToString("  "))
        } catch (e: MathError) { error = e.message }
        catch (e: StackOverflowError) { error = "That is too complicated to work out here" }
        catch (e: Exception) { error = "I couldn't work that out. Check how it is typed." }
    }

    fun askLocal() {
        if (input.isBlank()) return
        val q = input.trim()
        val a = Brain.reply(ctx, q) { t ->
            try { Solver.solve(t, vm.angle).let { r -> r.answer.lines().joinToString("  ") } } catch (e: Exception) { null }
        }
        Brain.addTurn(ctx, q, a); chat = Brain.history(ctx); mems = Brain.memories(ctx); input = ""
    }

    ToolColumn {
        Chips(listOf("Offline solver", "Ask MAGNUS"), mode, { mode = it }, Modifier.fillMaxWidth())
        KCard(Modifier.fillMaxWidth()) {
            KField(
                label = if (mode == 0) "Expression, equation or system" else "Ask or teach MAGNUS",
                value = input, onChange = { input = it }, keyboard = KeyboardType.Text,
                singleLine = false, minLines = 3, hint = if (mode == 0) "e.g. x^2 - 5x + 6 = 0" else "e.g. how do I work out a loan EMI?",
            )
            if (mode == 0) Chips(EXAMPLES, -1, { input = EXAMPLES[it] }, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KButton(if (mode == 0) "Solve" else "Ask", { if (mode == 0) solveOffline() else askLocal() }, Modifier.weight(1f))
                KButton("Clear", { input = ""; offline = null; error = null }, Modifier.weight(0.6f), KStyle.Soft)
            }
        }

        if (mode == 0) {
            Hint("Works fully offline: arithmetic, linear and polynomial equations (exact steps), linear systems with ;, and numeric roots for equations like cos(x) = x.")
            error?.let { MessageCard(it) }
            offline?.let { r ->
                KCard(Modifier.fillMaxWidth(), tint = c.pastel[1]) {
                    Text(r.title, style = T.small, color = c.muted)
                    Text(r.answer, style = T.h2.copy(fontSize = 22.sp), color = c.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KButton("Copy answer", { Actions.copy(ctx, "MAGNUS answer", r.answer) }, Modifier.weight(1f), KStyle.Soft)
                    }
                }
                KCard(Modifier.fillMaxWidth()) {
                    Text("Steps", style = T.h2, color = c.text)
                    r.steps.forEachIndexed { i, s -> Text("${i + 1}. $s", style = T.body, color = c.text) }
                }
            }
        } else {
            Hint("Works offline and privately. Say \"remember that ...\" to teach it something, or \"forget ...\" to correct it. It retrieves what you saved; it doesn't retrain itself.")
            chat.asReversed().forEach { (q, a) ->
                KCard(Modifier.fillMaxWidth(), tint = c.pastel[1]) {
                    Text(q, style = T.small, color = c.muted)
                    Text(a, style = T.body, color = c.text)
                }
            }
            if (chat.isNotEmpty()) KButton("Clear chat", { Brain.clearChat(ctx); chat = emptyList() }, Modifier.fillMaxWidth(), KStyle.Soft)
            KCard(Modifier.fillMaxWidth()) {
                Text("Memories (${mems.size})", style = T.h2, color = c.text)
                if (mems.isEmpty()) Text("Nothing saved yet.", style = T.body, color = c.muted)
                mems.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(m, style = T.body, color = c.text, modifier = Modifier.weight(1f))
                        KButton("Forget", { Brain.forget(ctx, m); mems = Brain.memories(ctx) }, style = KStyle.Soft, small = true)
                    }
                }
            }
        }
    }
}
