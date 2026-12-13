package com.cartoniq.magnus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.data.HistoryItem
import com.cartoniq.magnus.engine.Env
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.NotebookEngine
import com.cartoniq.magnus.engine.evaluate
import com.cartoniq.magnus.ui.components.ConfirmDialog
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.LocalNavigate
import com.cartoniq.magnus.ui.components.Mascot
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Mood
import com.cartoniq.magnus.ui.components.ToolColumn
import com.cartoniq.magnus.ui.components.bounce
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val STAMP = DateTimeFormatter.ofPattern("d MMM, HH:mm")
private fun stamp(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(STAMP)

private fun toolLabel(id: String) = when (id) {
    "scientific" -> "Scientific"; "solver" -> "Solver"; "solver (AI)" -> "AI solver"; "converter" -> "Converter"; "currency" -> "Currency"
    "matrix" -> "Matrix"; "programmer" -> "Programmer"; "scan" -> "Scanner"
    else -> id.replaceFirstChar { it.uppercase() }
}

// ====================================================================== HISTORY

@Composable
fun HistoryScreen(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val nav = LocalNavigate.current
    val items by vm.history.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(0L) }
    var confirm by remember { mutableStateOf(false) }

    val t = q.trim().lowercase()
    val shown = remember(items, t) {
        val f = if (t.isEmpty()) items else items.filter { it.expr.lowercase().contains(t) || it.result.lowercase().contains(t) || toolLabel(it.tool).lowercase().contains(t) }
        f.sortedByDescending { it.pinned }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 640.dp).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("History", style = T.title, color = c.text, modifier = Modifier.weight(1f))
                        if (items.isNotEmpty()) KButton("Clear", { confirm = true }, style = KStyle.Soft)
                    }
                    if (items.isNotEmpty()) KField("", q, { q = it }, hint = "Search your calculations", keyboard = KeyboardType.Text)
                }
            }
            if (items.isEmpty()) item {
                MessageCard("Nothing here yet. Everything you calculate shows up here, saved only on your phone.", Mood.Happy)
            } else if (shown.isEmpty()) item { MessageCard("No calculation matches that search.") }
            items(shown, key = { it.id }) { h -> HistoryCard(h, open == h.id, { open = if (open == h.id) 0L else h.id }, vm, ctx, nav) }
        }
    }

    if (confirm) {
        ConfirmDialog(
            "Clear history?", "This removes your saved calculations from this phone. Pinned items stay unless you clear everything.",
            "Clear unpinned", { vm.clearHistory(true) }, { confirm = false }, danger = true,
            extraText = "Clear everything", onExtra = { vm.clearHistory(false) },
        )
    }
}

@Composable
private fun HistoryCard(h: HistoryItem, expanded: Boolean, toggle: () -> Unit, vm: AppViewModel, ctx: android.content.Context, nav: (String) -> Unit) {
    val c = LocalMC.current
    KCard(Modifier.fillMaxWidth(), tint = if (h.pinned) c.pastel[3] else null, onClick = toggle) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text((if (h.pinned) "★  " else "") + toolLabel(h.tool), style = T.small, color = c.accentText)
            Text(stamp(h.time), style = T.small, color = c.muted)
        }
        Text(h.expr, style = T.body, color = c.muted, maxLines = if (expanded) 10 else 2)
        Text(h.result, style = T.h2.copy(fontSize = 20.sp), color = c.text, maxLines = if (expanded) 10 else 2)
        if (expanded) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KButton("Copy", { Actions.copy(ctx, "MAGNUS", h.result) }, Modifier.weight(1f), KStyle.Soft)
                KButton(if (h.pinned) "Unpin" else "Pin", { vm.togglePin(h.id) }, Modifier.weight(1f), KStyle.Soft)
                KButton("Delete", { vm.deleteHistory(h.id) }, Modifier.weight(1f), KStyle.Soft)
            }
            val numeric = try { evaluate(h.result.replace(",", ""), Env()); true } catch (e: MathError) { false }
            if (numeric) KButton("Use result in calculator", { vm.sendToScientific(h.result.replace(",", "")); nav("tool/scientific") }, Modifier.fillMaxWidth(), KStyle.Ghost)
        }
    }
}

// ====================================================================== NOTEBOOK LIST

private const val SAMPLE_NOTE = "# Trip budget\nhotel = 3 * 2800\nfood = 4 * 350 * 3\nfuel = 320 / 16 * 105\ntotal = hotel + food + fuel\neach = total / 4\n\n# percent helpers\n18% of total\n20% off 2499\n\n# a quick running total\n120\n80.5\n45\nsum"

@Composable
fun NotebookScreen(vm: AppViewModel) {
    val c = LocalMC.current
    val nav = LocalNavigate.current
    val notes by vm.notes.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<Long?>(null) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 640.dp).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Notebook", style = T.title, color = c.text, modifier = Modifier.weight(1f))
                    KButton("＋ New page", { nav("note/${vm.newNote()}") })
                }
            }
            if (notes.isEmpty()) item {
                KCard(Modifier.fillMaxWidth(), tint = c.pastel[3]) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Mascot(60.dp, mood = Mood.Cheer)
                        Text("A notebook that does the maths as you type. Name your numbers, use % of, and add a running sum.", style = T.body, color = c.text, modifier = Modifier.weight(1f))
                    }
                    KButton("Try a sample page", { nav("note/${vm.addNoteWithText("Trip budget (sample)", SAMPLE_NOTE)}") }, Modifier.fillMaxWidth())
                }
            }
            items(notes, key = { it.id }) { n ->
                KCard(Modifier.fillMaxWidth(), onClick = { nav("note/${n.id}") }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(n.title, style = T.h2, color = c.text, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(stamp(n.updated), style = T.small, color = c.muted)
                    }
                    val preview = n.text.lines().filter { it.isNotBlank() }.take(3).joinToString("\n")
                    if (preview.isNotEmpty()) Text(preview, style = T.mono.copy(color = c.muted, fontSize = 13.sp), maxLines = 3)
                    KButton("Delete", { deleting = n.id }, Modifier.align(Alignment.End), KStyle.Ghost)
                }
            }
        }
    }
    deleting?.let { id ->
        ConfirmDialog("Delete this page?", "The page and its lines will be removed from this phone.", "Delete", { vm.deleteNote(id) }, { deleting = null }, danger = true)
    }
}

// ====================================================================== NOTE EDITOR

private class Ln(val id: Long, text: String) { var text by mutableStateOf(text) }

@Composable
fun NoteEditorScreen(vm: AppViewModel, id: Long) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val nav = LocalNavigate.current
    val notes by vm.notes.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val note = notes.firstOrNull { it.id == id }
    if (note == null) { ToolColumn { MessageCard("This page doesn't exist any more.") }; return }

    var title by rememberSaveable(id) { mutableStateOf(note.title) }
    val idGen = remember(id) { longArrayOf(0L) }
    val lines = remember(id) { mutableStateListOf<Ln>().apply { addAll(note.text.split("\n").map { Ln(idGen[0]++, it) }) } }
    var focusId by remember { mutableStateOf(-1L) }
    var confirmDelete by remember { mutableStateOf(false) }

    val body = lines.joinToString("\n") { it.text }
    LaunchedEffect(title, body) { delay(600); vm.saveNote(id, title, body) }
    val latest = rememberUpdatedState(title to body)
    DisposableEffect(id) { onDispose { vm.saveNote(id, latest.value.first, latest.value.second) } }

    val results = NotebookEngine.evaluate(lines.map { it.text }, vm.angle, prefs.digits, prefs.group)

    fun insertAfter(i: Int) { val nl = Ln(idGen[0]++, ""); lines.add(i + 1, nl); focusId = nl.id }
    fun removeAt(i: Int) {
        if (lines.size <= 1) return
        val target = if (i > 0) lines[i - 1].id else lines[1].id
        lines.removeAt(i); focusId = target
    }

    ToolColumn {
        KField("Page title", title, { title = it }, keyboard = KeyboardType.Text)
        KCard(Modifier.fillMaxWidth()) {
            lines.forEachIndexed { i, ln ->
                key(ln.id) {
                    NoteLine(
                        ln, results.getOrNull(i)?.result, results.getOrNull(i)?.error, results.getOrNull(i)?.isComment == true,
                        focusId, { focusId = -1L }, { insertAfter(i) }, { removeAt(i) }, { s -> Actions.copy(ctx, "MAGNUS", s) },
                    )
                }
            }
            KButton("＋ Add line", { insertAfter(lines.lastIndex) }, Modifier.fillMaxWidth(), KStyle.Soft)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KButton("Copy page", {
                val out = lines.mapIndexed { i, l -> val r = results.getOrNull(i)?.result; if (r != null) "${l.text}  →  $r" else l.text }.joinToString("\n")
                Actions.copy(ctx, "MAGNUS notebook", out)
            }, Modifier.weight(1f), KStyle.Soft)
            KButton("Delete page", { confirmDelete = true }, Modifier.weight(1f), KStyle.Ghost)
        }
        Hint("Name a value like  price = 1200  and use it on later lines. Try  18% of price,  20% off 2499,  sum,  avg  or a # comment. Results appear on the right and are saved automatically.")
    }
    if (confirmDelete) {
        ConfirmDialog("Delete this page?", "The page and its lines will be removed from this phone.", "Delete", { vm.deleteNote(id); nav("back") }, { confirmDelete = false }, danger = true)
    }
}

@Composable
private fun NoteLine(
    ln: Ln, result: String?, error: String?, comment: Boolean,
    focusId: Long, onFocusHandled: () -> Unit, onEnter: () -> Unit, onBackspaceEmpty: () -> Unit, onCopy: (String) -> Unit,
) {
    val c = LocalMC.current
    val req = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focusId) {
        if (focusId == ln.id) {
            try { req.requestFocus() } catch (e: IllegalStateException) { }
            onFocusHandled()
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicTextField(
            value = ln.text, onValueChange = { ln.text = it.replace("\n", "") },
            modifier = Modifier.weight(1f).focusRequester(req).onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Backspace && ln.text.isEmpty()) { onBackspaceEmpty(); true } else false
                },
            singleLine = true,
            textStyle = T.mono.copy(color = if (comment) c.muted else c.text, fontSize = 15.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onEnter() }, onDone = { onEnter() }),
            cursorBrush = SolidColor(c.accentText),
            decorationBox = { inner -> Box(Modifier.fillMaxWidth().heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) { inner() } },
        )
        if (result != null) {
            Text(result, style = T.h2.copy(fontSize = 15.sp), color = c.accentText, textAlign = TextAlign.End, maxLines = 1,
                modifier = Modifier.widthIn(max = 150.dp).bounce { onCopy(result.substringAfter("= ")) })
        } else if (error != null && !focused) {
            Text("⚠ " + error, style = T.small, color = c.danger, maxLines = 1, modifier = Modifier.widthIn(max = 150.dp))
        }
    }
}

