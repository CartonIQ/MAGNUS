package com.cartoniq.magnus.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.engine.Env
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.Library
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.NumTheory
import com.cartoniq.magnus.engine.evaluate
import com.cartoniq.magnus.ui.components.BlankInput
import com.cartoniq.magnus.ui.components.Chips
import com.cartoniq.magnus.ui.components.F
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.LocalNavigate
import com.cartoniq.magnus.ui.components.Mascot
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Mood
import com.cartoniq.magnus.ui.components.Out
import com.cartoniq.magnus.ui.components.Panel
import com.cartoniq.magnus.ui.components.TabbedTool
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import java.math.BigInteger
import java.security.SecureRandom
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

// ====================================================================== LIBRARY

@Composable
fun LibraryScreen(vm: AppViewModel) {
    TabbedTool(listOf("Formulas", "Constants"), "library") { tab -> if (tab == 0) FormulasTab() else ConstantsTab(vm) }
}

@Composable
private fun FormulasTab() {
    val c = LocalMC.current
    val ctx = LocalContext.current
    var q by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("All") + Library.formulaCategories, cat, { cat = it }, Modifier.fillMaxWidth())
    KField("Search formulas", q, { q = it }, keyboard = KeyboardType.Text, hint = "e.g. quadratic, Ohm, EMI")
    val t = q.trim().lowercase()
    val list = Library.formulas.filter { (cat == 0 || it.category == Library.formulaCategories[cat - 1]) && (t.isEmpty() || it.name.lowercase().contains(t) || it.expr.lowercase().contains(t) || it.note.lowercase().contains(t)) }
    if (list.isEmpty()) MessageCard("No formula matches that search.")
    list.forEach { f ->
        KCard(Modifier.fillMaxWidth(), onClick = { Actions.copy(ctx, f.name, f.expr) }) {
            Text(f.category, style = T.small, color = c.muted)
            Text(f.name, style = T.h2, color = c.text)
            Text(f.expr, style = T.mono.copy(color = c.text, fontSize = 15.sp))
            if (f.note.isNotEmpty()) Text(f.note, style = T.small, color = c.muted)
        }
    }
    Hint("Tap a formula to copy it.")
}

@Composable
private fun ConstantsTab(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val nav = LocalNavigate.current
    var q by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("All") + Library.constantCategories, cat, { cat = it }, Modifier.fillMaxWidth())
    KField("Search constants", q, { q = it }, keyboard = KeyboardType.Text, hint = "e.g. light, Planck, gas")
    val t = q.trim().lowercase()
    val list = Library.constants.filter { (cat == 0 || it.category == Library.constantCategories[cat - 1]) && (t.isEmpty() || it.name.lowercase().contains(t) || it.symbol.lowercase().contains(t)) }
    if (list.isEmpty()) MessageCard("No constant matches that search.")
    list.forEach { k ->
        KCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(k.name, style = T.h2, color = c.text, modifier = Modifier.weight(1f))
                Text(k.symbol, style = T.h2, color = c.accentText)
            }
            Text(Fmt.num(k.value, 12) + (if (k.unit.isNotEmpty()) "  " + k.unit else ""), style = T.mono.copy(color = c.text, fontSize = 15.sp))
            if (k.exact) Text("Exact by definition", style = T.small, color = c.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KButton("Copy", { Actions.copy(ctx, k.name, Fmt.num(k.value, 15)) }, Modifier.weight(1f), KStyle.Soft)
                KButton("Use in calculator", { vm.sendToScientific(Fmt.num(k.value, 15)); nav("tool/scientific") }, Modifier.weight(1f))
            }
        }
    }
    Hint("Values are CODATA 2018 / SI 2019, as I know them. For precision-critical work, check the official source.")
}

// ====================================================================== NUMBER LAB

private val SUP = "⁰¹²³⁴⁵⁶⁷⁸⁹"
private fun sup(n: Int) = n.toString().map { SUP[it - '0'] }.joinToString("")

private fun bigOf(s: String, what: String = "a whole number"): BigInteger {
    val t = s.trim()
    if (t.isEmpty()) throw BlankInput()
    return t.toBigIntegerOrNull() ?: throw MathError("Enter $what (digits only)")
}

@Composable
fun NumberLabScreen(vm: AppViewModel) {
    TabbedTool(listOf("Factorize", "GCD & LCM", "Primes", "Fibonacci", "Modular maths"), "numberlab") { tab ->
        when (tab) {
            0 -> Panel(
                vm, "numberlab-factor", listOf(F("n", "Whole number (up to 18 digits)", "360", text = true)),
                { v ->
                    val n = bigOf(v.s("n"))
                    if (n.signum() < 0) throw MathError("Use a positive whole number")
                    if (n.toString().length > 18) throw MathError("Please keep it to 18 digits so it stays quick")
                    if (n < BigInteger.valueOf(2)) throw MathError("Enter a number of 2 or more")
                    val f = NumTheory.factorize(n)
                    val prime = f.size == 1 && f[0].second == 1
                    val rows = arrayListOf(Out(if (prime) "Result" else "Prime factors", if (prime) "$n is prime" else f.joinToString(" × ") { if (it.second == 1) "${it.first}" else "${it.first}${sup(it.second)}" }, true, wide = !prime))
                    var count = BigInteger.ONE
                    f.forEach { count = count.multiply(BigInteger.valueOf(it.second + 1L)) }
                    rows.add(Out("Number of divisors", count.toString()))
                    rows.add(Out("Euler's totient φ(n)", NumTheory.totient(n).toString()))
                    if (count <= BigInteger.valueOf(200)) {
                        val ds = NumTheory.divisors(n)
                        rows.add(Out("Sum of divisors", ds.fold(BigInteger.ZERO) { a, b -> a.add(b) }.toString()))
                        rows.add(Out("All divisors", ds.joinToString(", "), wide = true))
                    }
                    rows
                },
                summary = { v -> "Factorize ${v.s("n")}" },
            )
            1 -> Panel(
                vm, "numberlab-gcd", listOf(F("l", "Whole numbers (commas or spaces)", "48, 180, 84", text = true)),
                { v ->
                    val nums = v.s("l").split(',', ' ', ';', '\n').filter { it.isNotBlank() }.map { bigOf(it) }
                    if (nums.size < 2) throw MathError("Enter at least two numbers")
                    if (nums.any { it.signum() <= 0 }) throw MathError("Use positive whole numbers")
                    val g = nums.reduce { a, b -> a.gcd(b) }
                    val l = nums.reduce { a, b -> a.divide(a.gcd(b)).multiply(b) }
                    listOf(Out("Greatest common divisor (HCF)", g.toString(), true), Out("Least common multiple", l.toString()), Out("Numbers used", nums.size.toString()))
                },
                summary = { v -> "GCD and LCM of ${v.s("l")}" },
            )
            2 -> Panel(
                vm, "numberlab-primes", listOf(F("lo", "From", "1"), F("hi", "To (up to 5,000,000)", "100")),
                { v ->
                    val lo = v.int("lo"); val hi = v.int("hi")
                    if (hi > 5_000_000) throw MathError("Keep 'To' at 5,000,000 or less")
                    if (lo < 0 || hi < lo) throw MathError("Use 0 or more, and 'To' not smaller than 'From'")
                    val comp = NumTheory.primesUpTo(hi)
                    val ps = (max(2, lo)..hi).filter { !comp[it] }
                    val rows = arrayListOf(Out("Primes found", ps.size.toString(), true))
                    if (ps.isNotEmpty()) rows.add(Out("Largest", ps.last().toString()))
                    rows.add(Out(if (ps.size > 150) "First 150 primes" else "The primes", ps.take(150).joinToString(", "), wide = true))
                    rows.add(Out("Next prime after $hi", BigInteger.valueOf(hi.toLong()).nextProbablePrime().toString()))
                    rows
                },
                summary = { v -> "Primes from ${v.s("lo")} to ${v.s("hi")}" },
            )
            3 -> Panel(
                vm, "numberlab-fib", listOf(F("n", "Position n (0 to 20000)", "100")),
                { v ->
                    val n = v.int("n")
                    val f = NumTheory.fib(n)
                    val s = f.toString()
                    listOf(
                        Out("Fibonacci F($n)", if (s.length > 40) s.take(18) + "…" + s.takeLast(18) else s, true),
                        Out("Digits", s.length.toString()),
                        Out("Full value", if (s.length <= 400) s else s.take(400) + "…", wide = true),
                    )
                },
                summary = { v -> "Fibonacci F(${v.s("n")})" },
            )
            else -> Panel(
                vm, "numberlab-mod", listOf(F("a", "a", "7"), F("b", "Exponent b", "128"), F("m", "Modulus m", "13")),
                { v ->
                    val a = bigOf(v.s("a")); val b = bigOf(v.s("b")); val m = bigOf(v.s("m"))
                    if (m.signum() <= 0) throw MathError("The modulus must be above 0")
                    if (b.signum() < 0) throw MathError("Use a non-negative exponent")
                    val rows = arrayListOf(Out("a^b mod m", a.modPow(b, m).toString(), true), Out("gcd(a, m)", a.gcd(m).toString()))
                    if (a.gcd(m) == BigInteger.ONE && m > BigInteger.ONE) rows.add(Out("Inverse of a mod m", a.modInverse(m).toString())) else rows.add(Out("Inverse of a mod m", "doesn't exist (a and m share a factor)"))
                    if (a.bitLength() < 62 && m.bitLength() < 62) {
                        val (g, x, y) = NumTheory.extGcd(a.toLong(), m.toLong())
                        rows.add(Out("Bézout: a·x + m·y = gcd", "${a}·($x) + ${m}·($y) = $g"))
                    }
                    rows
                },
                summary = { v -> "${v.s("a")}^${v.s("b")} mod ${v.s("m")}" },
            )
        }
    }
}

// ====================================================================== RANDOM & PRACTICE

private val rng = SecureRandom()
private fun rint(lo: Int, hi: Int) = lo + rng.nextInt(hi - lo + 1)

@Composable
fun RandomScreen(vm: AppViewModel) {
    TabbedTool(listOf("Numbers", "Dice & coin", "Picker", "Password", "Maths practice"), "random") { tab ->
        when (tab) {
            0 -> NumbersTab()
            1 -> DiceTab()
            2 -> PickerTab()
            3 -> PasswordTab()
            else -> PracticeTab(vm)
        }
    }
}

@Composable
private fun ResultBox(text: String, label: String = "Result") {
    val c = LocalMC.current
    val ctx = LocalContext.current
    if (text.isEmpty()) return
    KCard(Modifier.fillMaxWidth(), tint = c.pastel[1]) {
        Text(label, style = T.small, color = c.muted)
        Text(text, style = T.mono.copy(color = c.text, fontSize = 16.sp))
        KButton("Copy", { Actions.copy(ctx, "MAGNUS", text) }, Modifier.fillMaxWidth(), KStyle.Soft)
    }
}

@Composable
private fun NumbersTab() {
    var lo by rememberSaveable { mutableStateOf("1") }
    var hi by rememberSaveable { mutableStateOf("100") }
    var count by rememberSaveable { mutableStateOf("5") }
    var kind by rememberSaveable { mutableStateOf(0) }
    var uniq by rememberSaveable { mutableStateOf(0) }
    var sorted by rememberSaveable { mutableStateOf(0) }
    var out by rememberSaveable { mutableStateOf("") }
    var err by rememberSaveable { mutableStateOf("") }

    KCard(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KField("Smallest", lo, { lo = it }, Modifier.weight(1f)); KField("Largest", hi, { hi = it }, Modifier.weight(1f))
        }
        KField("How many", count, { count = it }, keyboard = KeyboardType.Number)
        Chips(listOf("Whole numbers", "Decimals (2 places)"), kind, { kind = it }, Modifier.fillMaxWidth())
        Chips(listOf("Repeats allowed", "No repeats"), uniq, { uniq = it }, Modifier.fillMaxWidth())
        Chips(listOf("As drawn", "Sorted"), sorted, { sorted = it }, Modifier.fillMaxWidth())
        KButton("Generate", {
            err = ""
            try {
                val a = evaluate(lo); val b = evaluate(hi); val n = evaluate(count).toInt()
                if (b < a) throw MathError("Largest must not be smaller than smallest")
                if (n < 1 || n > 1000) throw MathError("Ask for 1 to 1000 numbers")
                val list = ArrayList<Double>()
                if (kind == 0) {
                    val l = Math.ceil(a).toLong(); val h = Math.floor(b).toLong()
                    if (h < l) throw MathError("There's no whole number in that range")
                    val span = h - l + 1
                    if (uniq == 1 && n > span) throw MathError("Only $span different whole numbers fit in that range")
                    val seen = HashSet<Long>()
                    while (list.size < n) {
                        val x = l + (rng.nextDouble() * span).toLong().coerceAtMost(span - 1)
                        if (uniq == 1 && !seen.add(x)) continue
                        list.add(x.toDouble())
                    }
                } else {
                    val possible = Math.floor((b - a) * 100).toLong() + 1
                    if (uniq == 1 && n > possible) throw MathError("Only $possible different values fit in that range")
                    val seen = HashSet<Double>()
                    while (list.size < n) {
                        val x = Math.round((a + rng.nextDouble() * (b - a)) * 100) / 100.0
                        if (uniq == 1 && !seen.add(x)) continue
                        list.add(x)
                    }
                }
                if (sorted == 1) list.sort()
                out = list.joinToString(", ") { Fmt.num(it, 12) } + (if (list.size > 1) "\n\nSum: ${Fmt.num(list.sum(), 12)}   Average: ${Fmt.num(list.average(), 8)}" else "")
            } catch (e: MathError) { err = e.message ?: ""; out = "" }
        }, Modifier.fillMaxWidth())
    }
    if (err.isNotEmpty()) MessageCard(err)
    ResultBox(out, "Your numbers")
    Hint("Uses your phone's secure random generator.")
}

@Composable
private fun DiceTab() {
    val c = LocalMC.current
    var spec by rememberSaveable { mutableStateOf("2d6+3") }
    var out by rememberSaveable { mutableStateOf("") }
    var err by rememberSaveable { mutableStateOf("") }
    var coin by rememberSaveable { mutableStateOf("") }
    val dice = listOf("d4", "d6", "d8", "d10", "d12", "d20", "d100")

    KCard(Modifier.fillMaxWidth()) {
        KField("Dice notation (like 3d8+2)", spec, { spec = it }, keyboard = KeyboardType.Text)
        Chips(dice, -1, { spec = "1" + dice[it] }, Modifier.fillMaxWidth())
        KButton("Roll", {
            val m = Regex("""^\s*(\d*)\s*[dD]\s*(\d+)\s*([+-]\s*\d+)?\s*$""").matchEntire(spec)
            if (m == null) { err = "Write it like 2d6, d20 or 3d8+2"; out = "" }
            else {
                val n = m.groupValues[1].ifEmpty { "1" }.toInt(); val sides = m.groupValues[2].toInt(); val mod = m.groupValues[3].replace(" ", "").ifEmpty { "0" }.toInt()
                if (n < 1 || n > 100 || sides < 2 || sides > 1000) { err = "Use 1 to 100 dice with 2 to 1000 sides"; out = "" }
                else {
                    err = ""
                    val rolls = List(n) { rint(1, sides) }
                    out = "Rolls: ${rolls.joinToString(", ")}\nTotal: ${rolls.sum() + mod}" + (if (mod != 0) "  (${rolls.sum()} ${if (mod > 0) "+" else "−"} ${abs(mod)})" else "")
                }
            }
        }, Modifier.fillMaxWidth())
    }
    if (err.isNotEmpty()) MessageCard(err)
    ResultBox(out, "Dice")
    KCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mascot(56.dp, mood = if (coin.isEmpty()) Mood.Happy else Mood.Wow)
            Column(Modifier.weight(1f)) {
                Text("Coin flip", style = T.h2, color = c.text)
                Text(coin.ifEmpty { "Tap the button to flip" }, style = T.big.copy(fontSize = 24.sp), color = c.accentText)
            }
        }
        KButton("Flip", { coin = if (rng.nextBoolean()) "Heads" else "Tails" }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PickerTab() {
    var items by rememberSaveable { mutableStateOf("Pizza\nSushi\nBiryani\nTacos") }
    var out by rememberSaveable { mutableStateOf("") }
    val list = items.lines().map { it.trim() }.filter { it.isNotEmpty() }
    KCard(Modifier.fillMaxWidth()) {
        KField("Options, one per line", items, { items = it }, keyboard = KeyboardType.Text, singleLine = false, minLines = 4)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KButton("Pick one", { out = if (list.isEmpty()) "" else "Chosen: " + list[rng.nextInt(list.size)] }, Modifier.weight(1f))
            KButton("Shuffle", { out = if (list.isEmpty()) "" else list.shuffled(rng).mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n") }, Modifier.weight(1f), KStyle.Soft)
        }
    }
    ResultBox(out, "Your pick")
}

@Composable
private fun PasswordTab() {
    val c = LocalMC.current
    var len by rememberSaveable { mutableStateOf(2) }
    var set by rememberSaveable { mutableStateOf(1) }
    var out by rememberSaveable { mutableStateOf("") }
    var pool by rememberSaveable { mutableStateOf(0) }
    val lens = intArrayOf(8, 12, 16, 20, 24, 32)

    KCard(Modifier.fillMaxWidth()) {
        Text("Length", style = T.small, color = c.muted)
        Chips(lens.map { it.toString() }, len, { len = it }, Modifier.fillMaxWidth())
        Text("Characters", style = T.small, color = c.muted)
        Chips(listOf("Letters + digits", "Letters + digits + symbols", "Digits only", "Easy to read"), set, { set = it }, Modifier.fillMaxWidth())
        KButton("Generate", {
            val letters = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"; val digits = "0123456789"; val sym = "!@#$%^&*()-_=+[]{};:,.?"
            val chars = when (set) { 0 -> letters + digits; 1 -> letters + digits + sym; 2 -> digits; else -> "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789" }
            pool = chars.length
            out = String(CharArray(lens[len]) { chars[rng.nextInt(chars.length)] })
        }, Modifier.fillMaxWidth())
    }
    if (out.isNotEmpty()) {
        ResultBox(out, "Password")
        val bits = lens[len] * ln(pool.toDouble()) / ln(2.0)
        Hint("About ${Fmt.num(bits, 4)} bits of randomness: " + when { bits < 40 -> "weak"; bits < 60 -> "okay"; bits < 80 -> "strong"; else -> "very strong" } + ". It isn't saved anywhere.")
    }
}

// ---------------- practice

private class Problem(val q: String, val answer: Double, val steps: String, val solver: String)

private fun makeProblem(type: Int, level: Int, r: java.util.Random): Problem {
    fun ri(lo: Int, hi: Int) = lo + r.nextInt(hi - lo + 1)
    return when (type) {
        0 -> {
            val e = when (level) {
                0 -> { val a = ri(10, 60); val b = ri(2, 12); when (ri(0, 2)) { 0 -> "$a + $b"; 1 -> "$a − $b"; else -> "${ri(3, 12)} × ${ri(3, 12)}" } }
                1 -> "${ri(2, 9)} + ${ri(2, 9)} × ${ri(2, 9)} − ${ri(1, 9)}"
                else -> "(${ri(5, 30)} + ${ri(2, 20)}) × ${ri(2, 9)} − ${ri(10, 60)} ÷ ${listOf(2, 4, 5, 10)[r.nextInt(4)]}"
            }
            val ans = evaluate(e)
            Problem("Work out: $e", ans, "Brackets first, then × and ÷, then + and −. The result is ${Fmt.num(ans, 10)}.", e)
        }
        1 -> {
            val x = ri(-9, 12); val a = ri(2, 9); val b = ri(-15, 15)
            when (level) {
                0 -> { val c = a * x + b; Problem("Solve for x: ${a}x ${if (b < 0) "−" else "+"} ${abs(b)} = $c", x.toDouble(), "Move ${if (b < 0) "+" else "−"}${abs(b)} across: ${a}x = ${c - b}. Then divide by $a: x = $x.", "${a}x ${if (b < 0) "-" else "+"} ${abs(b)} = $c") }
                1 -> { var cc = ri(1, 8); if (cc == a) cc += 1; val d = a * x + b - cc * x; Problem("Solve for x: ${a}x ${if (b < 0) "−" else "+"} ${abs(b)} = ${cc}x ${if (d < 0) "−" else "+"} ${abs(d)}", x.toDouble(), "Collect x terms: ${a - cc}x = ${d - b}. Then x = $x.", "${a}x ${if (b < 0) "-" else "+"} ${abs(b)} = ${cc}x ${if (d < 0) "-" else "+"} ${abs(d)}") }
                else -> { val c = a * (x + b); Problem("Solve for x: $a(x ${if (b < 0) "−" else "+"} ${abs(b)}) = $c", x.toDouble(), "Divide both sides by $a: x ${if (b < 0) "−" else "+"} ${abs(b)} = ${x + b}. So x = $x.", "$a(x ${if (b < 0) "-" else "+"} ${abs(b)}) = $c") }
            }
        }
        2 -> {
            var r1 = ri(-8, 9); var r2 = ri(-8, 9); if (r1 == r2) r2 += 1
            val a = if (level == 2) ri(2, 4) else 1
            val sum = -(r1 + r2) * a; val prod = r1 * r2 * a
            val eq = "${if (a == 1) "" else a}x² ${if (sum < 0) "−" else "+"} ${abs(sum)}x ${if (prod < 0) "−" else "+"} ${abs(prod)} = 0"
            val big = maxOf(r1, r2)
            Problem("Find the larger root of: $eq", big.toDouble(), "Roots are x = $r1 and x = $r2 (factor or use the quadratic formula). The larger is $big.", eq.replace("x²", "x^2").replace("−", "-"))
        }
        3 -> {
            when (level) {
                0 -> { val p = listOf(5, 10, 15, 20, 25, 30, 40, 50, 75)[r.nextInt(9)]; val n = ri(2, 30) * 20; Problem("What is $p% of $n?", p * n / 100.0, "$p% of $n = $p ÷ 100 × $n = ${Fmt.num(p * n / 100.0, 10)}.", "$p% of $n") }
                1 -> { val p = listOf(10, 15, 20, 25, 30, 40)[r.nextInt(6)]; val n = ri(2, 40) * 50; val ans = n * (100 - p) / 100.0; Problem("A price of $n has $p% off. What do you pay?", ans, "Pay ${100 - p}% of $n = ${Fmt.num(ans, 10)}.", "$n - $p%") }
                else -> { val a = ri(4, 20) * 10; val b = a + ri(1, 12) * 5; val ans = (b - a).toDouble() / a * 100; Problem("A value rises from $a to $b. What is the percentage increase? (answer in %, 2 decimals fine)", Fmt.num(ans, 4).toDouble(), "Increase ÷ original × 100 = ${b - a} ÷ $a × 100 = ${Fmt.num(ans, 6)}%.", "($b - $a) / $a * 100") }
            }
        }
        else -> when (level) {
            0 -> { val n = ri(2, 15); if (r.nextBoolean()) Problem("What is $n²?", (n * n).toDouble(), "$n × $n = ${n * n}.", "$n^2") else Problem("What is √${n * n}?", n.toDouble(), "$n × $n = ${n * n}, so the root is $n.", "sqrt(${n * n})") }
            1 -> { val b = ri(2, 5); val e = ri(2, 4); Problem("What is $b^$e?", b.toDouble().pow(e), "$b multiplied by itself $e times = ${Fmt.num(b.toDouble().pow(e), 10)}.", "$b^$e") }
            else -> { val n = ri(2, 12); val m = ri(2, 6); val ans = n.toDouble() + m.toDouble().pow(3); Problem("Work out: √${n * n} + $m³", ans, "√${n * n} = $n and $m³ = ${m * m * m}, so $n + ${m * m * m} = ${Fmt.num(ans, 10)}.", "sqrt(${n * n}) + $m^3") }
        }
    }
}

@Composable
private fun PracticeTab(vm: AppViewModel) {
    val c = LocalMC.current
    val nav = LocalNavigate.current
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }
    var type by rememberSaveable { mutableStateOf(0) }
    var level by rememberSaveable { mutableStateOf(0) }
    var answer by rememberSaveable { mutableStateOf("") }
    var state by rememberSaveable { mutableStateOf(0) }   // 0 asking, 1 correct, 2 wrong
    var shown by rememberSaveable { mutableStateOf(false) }
    var streak by rememberSaveable { mutableStateOf(0) }
    var best by rememberSaveable { mutableStateOf(0) }
    val problem = remember(seed, type, level) { makeProblem(type, level, java.util.Random(seed)) }

    fun next() { seed = System.nanoTime(); answer = ""; state = 0; shown = false }

    Chips(listOf("Arithmetic", "Equations", "Quadratics", "Percentages", "Powers & roots"), type, { type = it; next() }, Modifier.fillMaxWidth())
    Chips(listOf("Easy", "Medium", "Hard"), level, { level = it; next() }, Modifier.fillMaxWidth())

    KCard(Modifier.fillMaxWidth(), tint = when (state) { 1 -> c.pastel[2]; 2 -> c.pastel[0]; else -> c.pastel[3] }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mascot(64.dp, mood = when (state) { 1 -> Mood.Cheer; 2 -> Mood.Think; else -> Mood.Happy })
            Column(Modifier.weight(1f)) {
                Text("Streak $streak   ·   Best $best", style = T.small, color = c.muted)
                Text(problem.q, style = T.h2.copy(fontSize = 19.sp), color = c.text)
            }
        }
    }
    KCard(Modifier.fillMaxWidth()) {
        KField("Your answer", answer, { answer = it; if (state == 2) state = 0 }, keyboard = KeyboardType.Decimal, hint = "Numbers or fractions like 3/4")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KButton("Check", {
                try {
                    val v = evaluate(answer, Env())
                    if (abs(v - problem.answer) <= 1e-6 * max(1.0, abs(problem.answer)) + (if (type == 3 && level == 2) 0.01 else 0.0)) {
                        if (state != 1) { streak += 1; best = max(best, streak) }
                        state = 1
                    } else { state = 2; streak = 0 }
                } catch (e: MathError) { state = 2 }
            }, Modifier.weight(1f), enabled = answer.isNotBlank() && state != 1)
            KButton("Next", { next() }, Modifier.weight(1f), KStyle.Soft)
        }
        if (state == 1) Text("Correct! Nicely done.", style = T.h2, color = c.accentText)
        if (state == 2) Text("Not quite. Try again, or peek at the solution.", style = T.body, color = c.danger)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KButton(if (shown) "Hide solution" else "Show solution", { shown = !shown; if (shown) streak = 0 }, Modifier.weight(1f), KStyle.Ghost)
            KButton("Open in solver", { vm.sendToSolver(problem.solver); nav("tool/solver") }, Modifier.weight(1f), KStyle.Ghost)
        }
        if (shown) Text(problem.steps + "\nAnswer: " + Fmt.num(problem.answer, 10), style = T.body, color = c.text)
    }
    Hint("Every problem is made up on the spot with its own answer, so you never run out.")
}
