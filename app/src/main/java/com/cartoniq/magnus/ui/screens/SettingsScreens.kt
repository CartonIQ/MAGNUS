package com.cartoniq.magnus.ui.screens

import com.cartoniq.magnus.core.UiPrefs
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cartoniq.magnus.BuildConfig
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.core.Brand
import com.cartoniq.magnus.ui.components.Chips
import com.cartoniq.magnus.ui.components.ConfirmDialog
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.Ic
import com.cartoniq.magnus.ui.components.MIcon
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KDialog
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.LocalNavigate
import com.cartoniq.magnus.ui.components.Mascot
import com.cartoniq.magnus.ui.components.Mood
import com.cartoniq.magnus.ui.components.SectionTitle
import com.cartoniq.magnus.ui.components.ToolColumn
import com.cartoniq.magnus.ui.components.bounce
import com.cartoniq.magnus.ui.theme.Accents
import com.cartoniq.magnus.ui.theme.MColors
import com.cartoniq.magnus.ui.theme.accentSwatch
import com.cartoniq.magnus.ui.theme.mColors
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import com.cartoniq.magnus.viewmodel.RatesState

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalMC.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.body, color = c.text)
            if (subtitle.isNotEmpty()) Text(subtitle, style = T.small, color = c.muted)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onPrimary, checkedTrackColor = c.primary,
                uncheckedThumbColor = c.muted, uncheckedTrackColor = c.surface2, uncheckedBorderColor = c.line,
            ),
        )
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String = "", danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalMC.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).bounce(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.body, color = if (danger) c.danger else c.text)
            if (subtitle.isNotEmpty()) Text(subtitle, style = T.small, color = c.muted)
        }
        MIcon(Ic.Chevron, c.muted, 18.dp)
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val nav = LocalNavigate.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val rates by vm.rates.collectAsStateWithLifecycle()
    val ratesState by vm.ratesState.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var showUpdate by remember { mutableStateOf(false) }

    ToolColumn {
        Text("Settings", style = T.title, color = c.text)

        KCard(Modifier.fillMaxWidth()) {
            SectionTitle("Look & feel")
            Text("Theme", style = T.small, color = c.muted)
            ThemePicker(prefs.themeMode, prefs.accent) { m -> vm.updatePrefs { it.copy(themeMode = m) } }
            Text("Accent colour", style = T.small, color = c.muted, modifier = Modifier.padding(top = 4.dp))
            AccentPicker(prefs.accent) { a -> vm.updatePrefs { it.copy(accent = a) } }
            SwitchRow("Haptic taps", "A tiny vibration when you press keys", prefs.haptics) { v -> vm.updatePrefs { it.copy(haptics = v) } }
        }

        KCard(Modifier.fillMaxWidth()) {
            SectionTitle("Calculator")
            Text("Angle unit", style = T.small, color = c.muted)
            Chips(listOf("Degrees", "Radians"), if (prefs.degrees) 0 else 1, { i -> vm.updatePrefs { it.copy(degrees = i == 0) } }, Modifier.fillMaxWidth())
            Text("Digits shown in results", style = T.small, color = c.muted)
            val digitOptions = listOf(6, 8, 10, 12, 15)
            Chips(digitOptions.map { it.toString() }, digitOptions.indexOf(prefs.digits).coerceAtLeast(0), { i -> vm.updatePrefs { it.copy(digits = digitOptions[i]) } }, Modifier.fillMaxWidth())
            SwitchRow("Thousands separators", "Show 1,234,567 instead of 1234567", prefs.group) { v -> vm.updatePrefs { it.copy(group = v) } }
        }

        KCard(Modifier.fillMaxWidth()) {
            SectionTitle("Comfort")
            Text("Text size", style = T.small, color = c.muted)
            val sizes = listOf(0.95f, 1.1f, 1.3f)
            Chips(listOf("Small", "Medium", "Large"), sizes.indexOfFirst { kotlin.math.abs(it - UiPrefs.textScale) < 0.02f }.coerceAtLeast(1),
                { i -> UiPrefs.textScale = sizes[i]; UiPrefs.save(ctx) }, Modifier.fillMaxWidth())
            SwitchRow("Keep screen on", "Stops the screen sleeping while MAGNUS is open", UiPrefs.keepScreenOn) { v ->
                UiPrefs.keepScreenOn = v; UiPrefs.save(ctx)
                (ctx as? android.app.Activity)?.window?.let { w ->
                    if (v) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }

        KCard(Modifier.fillMaxWidth()) {
            SectionTitle("Your data")
            Text("Share your calculation history as plain text, or keep it as a backup.", style = T.body, color = c.muted)
            KButton("Export history", {
                val h = vm.history.value
                if (h.isEmpty()) Actions.toast(ctx, "Nothing to export yet")
                else Actions.share(ctx, h.joinToString("\n") { "${it.tool}: ${it.expr} = ${it.result}" })
            }, Modifier.fillMaxWidth(), KStyle.Soft)
        }

        KCard(Modifier.fillMaxWidth()) {
            SectionTitle("Live currency")
            Text(
                rates.let { r -> if (r != null) "Saved rates: ${r.updated.ifBlank { "downloaded earlier" }}" else "No rates saved yet." },
                style = T.body, color = c.muted,
            )
            if (ratesState is RatesState.Failed) Text((ratesState as RatesState.Failed).message, style = T.small, color = c.danger)
            KButton(if (ratesState is RatesState.Loading) "Updating…" else "Update rates now", { vm.refreshRates(true) }, Modifier.fillMaxWidth(), KStyle.Soft, enabled = ratesState !is RatesState.Loading)
            Hint("Rates download only when you open the currency tool or press this button, at most every few hours.")
        }

        KCard(Modifier.fillMaxWidth()) {
            var mems by remember { mutableStateOf(Brain.memories(ctx).size) }
            SectionTitle("MAGNUS assistant")
            Text("The assistant runs entirely on this phone. Its memory and chat history never leave the device and nothing is sent anywhere.", style = T.body, color = c.muted)
            Text("$mems saved ${if (mems == 1) "memory" else "memories"}. Open Solver, then Ask MAGNUS, to view or forget them one by one.", style = T.body, color = c.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KButton("Clear memories", { Brain.clearMemories(ctx); mems = 0; Actions.toast(ctx, "Memories cleared") }, Modifier.weight(1f), KStyle.Soft, enabled = mems > 0)
                KButton("Clear chat", { Brain.clearChat(ctx); Actions.toast(ctx, "Chat cleared") }, Modifier.weight(1f), KStyle.Soft)
            }
        }

        KCard(Modifier.fillMaxWidth()) {
            SectionTitle("About MAGNUS")
            ActionRow("About") { nav("about") }
            ActionRow("Terms") { nav("terms") }
            ActionRow("Licenses") { nav("licenses") }
            ActionRow("Data collection info") { nav("datainfo") }
            ActionRow("Delete My Data", "Wipes history, notebooks, settings and assistant memory", danger = true) { confirmDelete = true }
            ActionRow("Contact Support") { Actions.contactSupport(ctx) }
            ActionRow("Rate") { Actions.rate(ctx) }
            ActionRow("Share") { Actions.shareApp(ctx) }
            ActionRow("Check for Updates") { showUpdate = true }
            ActionRow("Report a Bug") { Actions.reportBug(ctx) }
        }
        Text("${Brand.APP_NAME} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})  ·  by ${Brand.COMPANY}", style = T.small, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }

    if (confirmDelete) {
        ConfirmDialog(
            "Delete all my data?",
            "This permanently removes your history, notebook pages, settings, saved currency rates and assistant memory from this phone. It can't be undone.",
            "Delete everything", { vm.deleteEverything(); Actions.toast(ctx, "All data deleted") }, { confirmDelete = false }, danger = true,
        )
    }
    if (showUpdate) {
        KDialog("Check for updates", { showUpdate = false }) {
            Text("You have ${Brand.APP_NAME} ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}).", style = T.body, color = c.text)
            Text("${Brand.APP_NAME} doesn't contact any update server, so it can't check by itself. Updates arrive through the store you installed it from.", style = T.body, color = c.muted)
            KButton("Open store page", { Actions.rate(ctx) }, Modifier.fillMaxWidth())
        }
    }
}

// ---------------------------------------------------------------- theme + accent pickers

private fun DrawScope.miniUi(col: MColors, x0: Float, w: Float, h: Float) {
    drawRect(col.bg, Offset(x0, 0f), Size(w, h))
    drawRoundRect(col.ink, Offset(x0 + w * 0.10f, h * 0.13f), Size(w * 0.34f, h * 0.08f), CornerRadius(4f))
    drawRoundRect(col.surface, Offset(x0 + w * 0.10f, h * 0.31f), Size(w * 0.80f, h * 0.28f), CornerRadius(8f))
    drawRoundRect(col.line, Offset(x0 + w * 0.10f, h * 0.31f), Size(w * 0.80f, h * 0.28f), CornerRadius(8f), style = Stroke(2f))
    drawRoundRect(col.text.copy(alpha = 0.55f), Offset(x0 + w * 0.17f, h * 0.40f), Size(w * 0.40f, h * 0.05f), CornerRadius(3f))
    drawRoundRect(col.primary, Offset(x0 + w * 0.10f, h * 0.70f), Size(w * 0.30f, h * 0.16f), CornerRadius(6f))
    drawRoundRect(col.surface2, Offset(x0 + w * 0.46f, h * 0.70f), Size(w * 0.44f, h * 0.16f), CornerRadius(6f))
}

/** Light / Dark / Match phone, each with a live miniature of the app. */
@Composable
private fun ThemePicker(mode: Int, accent: Int, onSelect: (Int) -> Unit) {
    val c = LocalMC.current
    // display order: Light (1), Dark (2), Match phone (0)
    val options = listOf(1 to "Light", 2 to "Dark", 0 to "Match phone")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { (value, label) ->
            val sel = mode == value
            val shape = RoundedCornerShape(12.dp)
            Column(
                Modifier.weight(1f).semantics { contentDescription = "$label theme" + if (sel) ", selected" else "" }.bounce { onSelect(value) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(92.dp).background(c.surface, shape).border(if (sel) 2.5.dp else 1.dp, if (sel) c.ink else c.line, shape).padding(3.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val light = mColors(false, accent); val dark = mColors(true, accent)
                        val w = size.width; val h = size.height
                        when (value) {
                            1 -> miniUi(light, 0f, w, h)
                            2 -> miniUi(dark, 0f, w, h)
                            else -> { clipRect(0f, 0f, w / 2, h) { miniUi(light, 0f, w, h) }; clipRect(w / 2, 0f, w, h) { miniUi(dark, 0f, w, h) } }
                        }
                    }
                    if (sel) Box(Modifier.align(Alignment.BottomEnd).padding(5.dp).size(22.dp).background(c.ink, CircleShape), contentAlignment = Alignment.Center) { MIcon(Ic.Check, c.onInk, 14.dp, strokeWidth = 2.6f) }
                }
                Text(label, style = T.small.copy(fontWeight = if (sel) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium, fontSize = 13.sp), color = if (sel) c.text else c.muted)
            }
        }
    }
}

@Composable
private fun AccentPicker(selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalMC.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Accents.forEachIndexed { i, name ->
            val sel = i == selected
            Column(
                Modifier.weight(1f).semantics { contentDescription = "$name accent" + if (sel) ", selected" else "" }.bounce { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier.size(44.dp).background(accentSwatch(i, c.isDark), CircleShape).border(if (sel) 2.5.dp else 1.dp, if (sel) c.ink else c.line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (sel) MIcon(Ic.Check, Color(0xFF1F1B2E), 20.dp, strokeWidth = 2.6f) }
                Text(name, style = T.small.copy(fontSize = 12.sp), color = if (sel) c.text else c.muted)
            }
        }
    }
}

// ---------------------------------------------------------------- about & info pages

@Composable
fun AboutScreen() {
    val c = LocalMC.current
    val ctx = LocalContext.current
    ToolColumn {
        KCard(Modifier.fillMaxWidth(), tint = c.pastel[0]) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { Mascot(120.dp, mood = Mood.Cheer) }
            Text(Brand.APP_NAME, style = T.title.copy(fontSize = 30.sp, letterSpacing = 4.sp), color = c.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(Brand.TAGLINE, style = T.body, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = T.small, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        KCard(Modifier.fillMaxWidth()) {
            Text("One app instead of many", style = T.h2, color = c.text)
            Text(
                "MAGNUS brings more than twenty calculators together: scientific, graphing, finance, converters, matrices, calculus, statistics, " +
                    "programmer, engineering, geometry, physics, chemistry, dates, a formula library, an OCR scanner, a live notebook and more. " +
                    "It works offline and has no accounts. A single small banner ad (Google AdMob) appears on the Home screen when you are online. Read the privacy policy in Settings.",
                style = T.body, color = c.text,
            )
        }
        KCard(Modifier.fillMaxWidth()) {
            Text("Contact me", style = T.h2, color = c.text)
            Text(Brand.FOUNDER, style = T.body.copy(fontSize = 17.sp), color = c.text)
            Text("${Brand.FOUNDER_TITLE}, ${Brand.COMPANY}", style = T.body, color = c.muted)
            Text(Brand.LOCATION, style = T.body, color = c.muted)
            KButton("Email  ${Brand.EMAIL}", { Actions.email(ctx, "Hello from MAGNUS") }, Modifier.fillMaxWidth())
            KButton("Privacy policy", { Actions.openUrl(ctx, Brand.PRIVACY_URL) }, Modifier.fillMaxWidth(), KStyle.Soft)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KButton("Website", { Actions.openUrl(ctx, Brand.WEBSITE) }, Modifier.weight(1f), KStyle.Soft)
                KButton("GitHub", { Actions.openUrl(ctx, Brand.GITHUB) }, Modifier.weight(1f), KStyle.Soft)
            }
        }
    }
}

@Composable
fun InfoScreen(sections: List<Pair<String, String>>) {
    val c = LocalMC.current
    ToolColumn {
        sections.forEach { (title, body) ->
            KCard(Modifier.fillMaxWidth()) {
                Text(title, style = T.h2, color = c.text)
                Text(body, style = T.body, color = c.text)
            }
        }
    }
}

val TERMS_SECTIONS = listOf(
    "Using MAGNUS" to "MAGNUS is a set of calculators and tools made by ${Brand.COMPANY}. You may use it for personal, school and work purposes. Please don't copy, resell or reverse engineer the app.",
    "Check important results" to "MAGNUS is built to be accurate and is tested against known answers, but no software is perfect. Numerical methods (limits, integrals, root finding, graph analysis) are approximations. Always double-check results that matter.",
    "Not professional advice" to "Financial, tax, engineering, physics and chemistry results are for information and learning only. They are not financial, tax, legal, safety or professional engineering advice. Rules such as tax slabs change, so confirm them with an official source or a qualified person.",
    "Online features" to "Live currency rates come from a free public service and are daily reference rates, not trading prices. The offline assistant can be wrong, so check important results. MAGNUS isn't responsible for third-party services.",
    "No warranty" to "MAGNUS is provided as it is, without promises that it will be error-free or always available. To the extent the law allows, ${Brand.COMPANY} isn't liable for losses that come from using it.",
    "Changes and contact" to "These terms may be updated as the app grows. Questions? Write to ${Brand.EMAIL}.\n\nLast updated: December 2026.",
)

val LICENSE_SECTIONS = listOf(
    "Kotlin and kotlinx.coroutines" to "Apache License 2.0. © JetBrains s.r.o. and contributors.",
    "AndroidX and Jetpack Compose" to "Apache License 2.0. © The Android Open Source Project. Includes Core, Activity, Lifecycle, ViewModel, Navigation, Foundation, Animation and Material 3.",
    "Google ML Kit text recognition" to "Used under the ML Kit Terms of Service. Text is recognised on your device with a bundled model; pictures aren't uploaded.",
    "Bricolage Grotesque and DM Sans fonts" to "SIL Open Font License 1.1. Bricolage Grotesque © The Bricolage Grotesque Project Authors. DM Sans © The DM Sans Project Authors. Full licence texts are in the project's licenses folder.",
    "Exchange rates" to "Rates by ExchangeRate-API (exchangerate-api.com), used through its free open endpoint with attribution.",
    "Ask MAGNUS assistant" to "Works entirely on your phone. Its memory and chat are stored locally and are never sent anywhere.",
    "MAGNUS" to "© ${Brand.COMPANY}. The maths engine (expression parser, symbolic calculus, matrices, statistics, chemistry and the rest) was written for this app and isn't based on a third-party maths library.",
)

val DATA_SECTIONS = listOf(
    "What stays on your phone" to "Your calculation history, notebook pages, settings and the last downloaded currency rates are stored only on this device. If you add an AI key, it is stored encrypted using the Android Keystore. Cloud backup of this data is turned off.",
    "What MAGNUS does not do" to "No accounts or sign-in. No analytics or crash-reporting services. Your history, notes and assistant memory never leave the phone. The only third party is Google AdMob, which shows one banner on Home; see the privacy policy for what it may collect.",
    "When it uses the internet" to "1) Live currency: when you open the currency tool or press Update, MAGNUS asks open.er-api.com for today's rates. The service can see your IP address like any website, but no personal data is sent.\nThe assistant and every other tool work entirely offline.",
    "Photos and the scanner" to "When you scan, the picture is read on your phone by an on-device model. Temporary copies are kept in the app's private cache and are never uploaded. MAGNUS needs no camera permission because it uses your camera app.",
    "Permissions" to "Only Internet access, used for the two features above.",
    "Your control" to "Settings → Delete My Data erases everything MAGNUS stored, including the saved key. Contact: ${Brand.EMAIL}.",
)
