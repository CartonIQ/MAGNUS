package com.cartoniq.magnus.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.core.Brand
import com.cartoniq.magnus.engine.Env
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.Units
import com.cartoniq.magnus.engine.evaluate
import com.cartoniq.magnus.ui.components.Chips
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KDrop
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Mood
import com.cartoniq.magnus.ui.components.PickerDialog
import com.cartoniq.magnus.ui.components.TabbedTool
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import com.cartoniq.magnus.viewmodel.RatesState

private val DEFAULT_PAIRS = mapOf(
    "Length" to ("m" to "ft"), "Mass" to ("kg" to "lb"), "Temperature" to ("°C" to "°F"), "Area" to ("m²" to "ft²"),
    "Volume" to ("L" to "gal"), "Speed" to ("km/h" to "mph"), "Time" to ("h" to "min"), "Pressure" to ("bar" to "psi"),
    "Energy" to ("kcal" to "kJ"), "Power" to ("kW" to "hp"), "Force" to ("N" to "lbf"), "Angle" to ("°" to "rad"),
    "Frequency" to ("MHz" to "kHz"), "Fuel" to ("L/100km" to "mpg US"), "Density" to ("g/cm³" to "kg/m³"),
)

@Composable
fun ConverterScreen(vm: AppViewModel) {
    TabbedTool(listOf("Units", "Live currency"), "converter") { tab ->
        if (tab == 0) UnitsTab(vm) else CurrencyTab(vm)
    }
}

@Composable
private fun UnitsTab(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    var cat by rememberSaveable { mutableStateOf(0) }
    var from by rememberSaveable { mutableStateOf(4) }
    var to by rememberSaveable { mutableStateOf(7) }
    var value by rememberSaveable { mutableStateOf("1") }

    val category = Units.categories[cat.coerceIn(0, Units.categories.lastIndex)]
    val fi = from.coerceIn(0, category.units.lastIndex)
    val ti = to.coerceIn(0, category.units.lastIndex)
    val fu = category.units[fi]; val tu = category.units[ti]

    Chips(Units.categories.map { it.name }, cat, { i ->
        cat = i
        val cc = Units.categories[i]
        val pair = DEFAULT_PAIRS[cc.name]
        from = pair?.let { p -> cc.units.indexOfFirst { it.symbol == p.first } }?.takeIf { it >= 0 } ?: 0
        to = pair?.let { p -> cc.units.indexOfFirst { it.symbol == p.second } }?.takeIf { it >= 0 } ?: 1
    }, Modifier.fillMaxWidth())

    val parsed: Double? = try { if (value.isBlank()) null else evaluate(value, Env()) } catch (e: MathError) { null }

    KCard(Modifier.fillMaxWidth()) {
        KField("Value", value, { value = it }, hint = "Enter a number")
        KDrop("From", category.units.map { "${it.name} (${it.symbol})" }, fi, { from = it })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            KButton("⇅  Swap", { val t = from; from = to; to = t }, style = KStyle.Soft)
        }
        KDrop("To", category.units.map { "${it.name} (${it.symbol})" }, ti, { to = it })
    }

    if (parsed == null) {
        if (value.isNotBlank()) MessageCard("I couldn't read that number.") else Hint("Type a value to convert.")
    } else {
        val res = Units.convert(parsed, fu, tu)
        val line = "${Fmt.num(parsed, prefs.digits, prefs.group)} ${fu.symbol} = ${Fmt.num(res, prefs.digits, prefs.group)} ${tu.symbol}"
        KCard(Modifier.fillMaxWidth(), tint = c.pastel[1]) {
            Text(Fmt.num(res, prefs.digits, prefs.group) + " " + tu.symbol, style = T.big.copy(fontSize = 30.sp), color = c.text)
            Text(line, style = T.body, color = c.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KButton("Copy", { Actions.copy(ctx, "MAGNUS conversion", line) }, Modifier.weight(1f), KStyle.Soft)
                KButton("Save", { vm.addHistory("converter", "${Fmt.num(parsed, 8)} ${fu.symbol} → ${tu.symbol}", Fmt.num(res, prefs.digits) + " " + tu.symbol); Actions.toast(ctx, "Saved to History") }, Modifier.weight(1f), KStyle.Soft)
            }
        }
        KCard(Modifier.fillMaxWidth()) {
            Text("${Fmt.num(parsed, 8)} ${fu.symbol} in every ${category.name.lowercase()} unit", style = T.h2, color = c.text)
            category.units.forEach { u ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${u.name} (${u.symbol})", style = T.body, color = c.muted, modifier = Modifier.weight(0.55f))
                    Text(Fmt.num(Units.convert(parsed, fu, u), 10, prefs.group), style = T.body, color = c.text, textAlign = TextAlign.End, modifier = Modifier.weight(0.45f))
                }
            }
        }
    }
}

private val CURRENCY_NAMES = mapOf(
    "USD" to "United States Dollar", "EUR" to "Euro", "GBP" to "British Pound", "INR" to "Indian Rupee", "JPY" to "Japanese Yen",
    "CNY" to "Chinese Yuan", "AUD" to "Australian Dollar", "CAD" to "Canadian Dollar", "CHF" to "Swiss Franc", "SGD" to "Singapore Dollar",
    "HKD" to "Hong Kong Dollar", "NZD" to "New Zealand Dollar", "AED" to "UAE Dirham", "SAR" to "Saudi Riyal", "QAR" to "Qatari Riyal",
    "KWD" to "Kuwaiti Dinar", "BHD" to "Bahraini Dinar", "OMR" to "Omani Rial", "PKR" to "Pakistani Rupee", "BDT" to "Bangladeshi Taka",
    "LKR" to "Sri Lankan Rupee", "NPR" to "Nepalese Rupee", "THB" to "Thai Baht", "MYR" to "Malaysian Ringgit", "IDR" to "Indonesian Rupiah",
    "PHP" to "Philippine Peso", "VND" to "Vietnamese Dong", "KRW" to "South Korean Won", "TWD" to "New Taiwan Dollar", "RUB" to "Russian Ruble",
    "TRY" to "Turkish Lira", "ZAR" to "South African Rand", "EGP" to "Egyptian Pound", "NGN" to "Nigerian Naira", "KES" to "Kenyan Shilling",
    "BRL" to "Brazilian Real", "MXN" to "Mexican Peso", "ARS" to "Argentine Peso", "CLP" to "Chilean Peso", "COP" to "Colombian Peso",
    "SEK" to "Swedish Krona", "NOK" to "Norwegian Krone", "DKK" to "Danish Krone", "PLN" to "Polish Zloty", "CZK" to "Czech Koruna",
    "HUF" to "Hungarian Forint", "ILS" to "Israeli Shekel",
)

@Composable
private fun CurrencyTab(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val rates by vm.rates.collectAsStateWithLifecycle()
    val state by vm.ratesState.collectAsStateWithLifecycle()
    var amount by rememberSaveable { mutableStateOf("100") }
    var from by rememberSaveable { mutableStateOf("USD") }
    var to by rememberSaveable { mutableStateOf("INR") }
    var picking by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) { vm.refreshRates(false) }

    val r = rates
    if (r == null) {
        MessageCard(
            when (state) {
                is RatesState.Loading -> "Downloading today's exchange rates…"
                is RatesState.Failed -> (state as RatesState.Failed).message + " Live currency needs the internet at least once, and then it works offline with the saved rates."
                else -> "Live currency needs the internet at least once to download rates. After that it works offline with the saved rates."
            },
            Mood.Think,
        )
        KButton("Download rates", { vm.refreshRates(true) }, Modifier.fillMaxWidth(), enabled = state !is RatesState.Loading)
        return
    }

    val codes = r.rates.keys.sorted()
    val options = codes.map { it to "$it  ·  ${CURRENCY_NAMES[it] ?: "Currency"}" }
    val amt: Double? = try { if (amount.isBlank()) null else evaluate(amount, Env()) } catch (e: MathError) { null }
    val rf = r.rates[from]; val rt = r.rates[to]

    KCard(Modifier.fillMaxWidth()) {
        KField("Amount", amount, { amount = it }, hint = "100")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("From", style = T.small, color = c.muted)
                KButton("$from  ▾", { picking = 1 }, Modifier.fillMaxWidth(), KStyle.Soft)
            }
            KButton("⇄", { val t = from; from = to; to = t }, Modifier, KStyle.Ghost)
            Column(Modifier.weight(1f)) {
                Text("To", style = T.small, color = c.muted)
                KButton("$to  ▾", { picking = 2 }, Modifier.fillMaxWidth(), KStyle.Soft)
            }
        }
        Text("${CURRENCY_NAMES[from] ?: from}  →  ${CURRENCY_NAMES[to] ?: to}", style = T.small, color = c.muted)
    }

    if (amt == null || rf == null || rt == null) {
        MessageCard(if (rf == null || rt == null) "That currency isn't in the saved rates." else "I couldn't read that amount.")
    } else {
        val res = amt * rt / rf
        val line = "${Fmt.num(amt, 10, prefs.group)} $from = ${Fmt.money(res, 2)} $to"
        KCard(Modifier.fillMaxWidth(), tint = c.pastel[1]) {
            Text(Fmt.money(res, 2) + " " + to, style = T.big.copy(fontSize = 30.sp), color = c.text)
            Text("1 $from = ${Fmt.num(rt / rf, 8)} $to", style = T.body, color = c.muted)
            Text("1 $to = ${Fmt.num(rf / rt, 8)} $from", style = T.body, color = c.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KButton("Copy", { Actions.copy(ctx, "MAGNUS currency", line) }, Modifier.weight(1f), KStyle.Soft)
                KButton("Save", { vm.addHistory("currency", "${Fmt.num(amt, 8)} $from → $to", Fmt.money(res, 2) + " " + to); Actions.toast(ctx, "Saved to History") }, Modifier.weight(1f), KStyle.Soft)
            }
        }
        KCard(Modifier.fillMaxWidth()) {
            Text("${Fmt.num(amt, 8)} $from in popular currencies", style = T.h2, color = c.text)
            listOf("USD", "EUR", "GBP", "INR", "JPY", "AUD", "CAD", "AED").filter { it != from && r.rates.containsKey(it) }.forEach { code ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(code + "  " + (CURRENCY_NAMES[code] ?: ""), style = T.body, color = c.muted, modifier = Modifier.weight(0.6f))
                    Text(Fmt.money(amt * r.rates[code]!! / rf, 2), style = T.body, color = c.text, textAlign = TextAlign.End, modifier = Modifier.weight(0.4f))
                }
            }
        }
    }

    KCard(Modifier.fillMaxWidth()) {
        Text(if (r.updated.isNotBlank()) "Rates last updated: ${r.updated}" else "Rates saved from your last update", style = T.small, color = c.muted)
        if (state is RatesState.Failed) Text((state as RatesState.Failed).message, style = T.small, color = c.danger)
        Text("These are daily reference rates, not live trading prices. Banks and card networks add their own margin.", style = T.small, color = c.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KButton(if (state is RatesState.Loading) "Updating…" else "Update now", { vm.refreshRates(true) }, Modifier.weight(1f), enabled = state !is RatesState.Loading)
            KButton("Rates by ExchangeRate-API", { Actions.openUrl(ctx, Brand.RATES_PROVIDER_URL) }, Modifier.weight(1f), KStyle.Ghost)
        }
    }

    if (picking != 0) {
        PickerDialog(if (picking == 1) "Convert from" else "Convert to", options, { code -> if (picking == 1) from = code else to = code }, { picking = 0 })
    }
}

