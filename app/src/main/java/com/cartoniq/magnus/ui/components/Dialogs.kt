package com.cartoniq.magnus.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T

/** A kawaii-styled dialog: rounded card, title, scrollable body, close button. */
@Composable
fun KDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalMC.current
    Dialog(onDismissRequest = onDismiss) {
        KCard(Modifier.fillMaxWidth()) {
            Text(title, style = T.title, color = c.text)
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
            KButton("Close", onDismiss, Modifier.fillMaxWidth(), KStyle.Soft)
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
    extraText: String? = null,
    onExtra: (() -> Unit)? = null,
) {
    val c = LocalMC.current
    Dialog(onDismissRequest = onDismiss) {
        KCard(Modifier.fillMaxWidth()) {
            Text(title, style = T.title, color = c.text)
            Text(message, style = T.body, color = c.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                KButton("Cancel", onDismiss, Modifier.weight(1f), KStyle.Soft)
                KButton(confirmText, { onConfirm(); onDismiss() }, Modifier.weight(1f), if (danger) KStyle.Danger else KStyle.Primary)
            }
            if (extraText != null && onExtra != null) {
                KButton(extraText, { onExtra(); onDismiss() }, Modifier.fillMaxWidth(), KStyle.Ghost)
            }
        }
    }
}

/** Searchable list in a dialog. Each option is (id, label). */
@Composable
fun PickerDialog(title: String, options: List<Pair<String, String>>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val c = LocalMC.current
    var q by remember { mutableStateOf("") }
    val shown = remember(q, options) {
        val t = q.trim().lowercase()
        if (t.isEmpty()) options else options.filter { it.first.lowercase().contains(t) || it.second.lowercase().contains(t) }
    }
    Dialog(onDismissRequest = onDismiss) {
        KCard(Modifier.fillMaxWidth()) {
            Text(title, style = T.title, color = c.text)
            KField("", q, { q = it }, hint = "Search", keyboard = KeyboardType.Text)
            if (shown.isEmpty()) Text("Nothing matches that search.", style = T.body, color = c.muted)
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(shown, key = { it.first }) { o ->
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onPick(o.first); onDismiss() }.padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(o.second, style = T.body, color = c.text)
                    }
                }
            }
            KButton("Cancel", onDismiss, Modifier.fillMaxWidth(), KStyle.Soft)
        }
    }
}
