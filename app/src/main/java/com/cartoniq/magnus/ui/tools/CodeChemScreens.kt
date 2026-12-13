package com.cartoniq.magnus.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.engine.Chem
import com.cartoniq.magnus.engine.Element
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.Prog
import com.cartoniq.magnus.ui.components.BlankInput
import com.cartoniq.magnus.ui.components.Chips
import com.cartoniq.magnus.ui.components.F
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KDialog
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Out
import com.cartoniq.magnus.ui.components.Panel
import com.cartoniq.magnus.ui.components.TabbedTool
import com.cartoniq.magnus.ui.components.bounce
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import java.math.BigDecimal
import java.math.BigInteger
import kotlin.math.log10
import kotlin.math.pow

private fun num(x: Double) = Fmt.num(x, 10)

// ====================================================================== PROGRAMMER

private val RADIX = intArrayOf(2, 8, 10, 16)
private val BASE_NAMES = listOf("Binary", "Octal", "Decimal", "Hex")
private val WIDTHS = intArrayOf(8, 16, 32, 64)
private val BIT_OPS = listOf("AND", "OR", "XOR", "NAND", "NOR", "NOT A", "A << B", "A >> B", "A >>> B", "A + B", "A − B", "A × B", "A ÷ B", "A mod B")

@Composable
fun ProgrammerScreen(vm: AppViewModel) {
    TabbedTool(listOf("Bases & bits", "Bitwise", "Float inspector", "Text & hash"), "programmer") { tab ->
        when (tab) {
            0 -> BasesTab(vm)
            1 -> Panel(
                vm, "programmer-bitwise",
                listOf(
                    F("base", "", "2", opts = BASE_NAMES), F("w", "", "0", opts = WIDTHS.map { "$it-bit" }), F("op", "", "0", opts = BIT_OPS),
                    F("a", "A", "202", text = true), F("b", "B", "99", text = true, optional = true),
                ),
                { v ->
                    val radix = RADIX[v.i("base").coerceIn(0, 3)]; val bits = WIDTHS[v.i("w").coerceIn(0, 3)]
                    val op = BIT_OPS[v.i("op").coerceIn(0, BIT_OPS.lastIndex)]
                    val a = Prog.parseBase(v.s("a").ifBlank { throw BlankInput() }, radix)
                    val b = if (op == "NOT A") BigInteger.ZERO else Prog.parseBase(v.s("b").ifBlank { throw BlankInput() }, radix)
                    val r = Prog.apply(op, a, b, bits)
                    listOf(
                        Out("Result (decimal, unsigned)", Prog.unsigned(r, bits).toString(10), true),
                        Out("Signed", Prog.signed(r, bits).toString(10)), Out("Hex", "0x" + Prog.unsigned(r, bits).toString(16).uppercase()),
                        Out("Binary", Prog.binary(r, bits), wide = true),
                    )
                },
                summary = { v -> "${v.s("a")} ${BIT_OPS[v.i("op").coerceIn(0, BIT_OPS.lastIndex)]} ${v.s("b")}" },
                extra = { _, _ -> Hint("Results wrap around to the chosen bit width, like real hardware.") },
            )
            2 -> Panel(
                vm, "programmer-float",
                listOf(F("x", "Number", "0.1"), F("w", "", "1", opts = listOf("32-bit float", "64-bit double"))),
                { v ->
                    val x = v.d("x")
                    val f = if (v.i("w") == 0) Prog.inspectFloat(x.toFloat()) else Prog.inspectDouble(x)
                    val stored = if (v.i("w") == 0) x.toFloat().toDouble() else x
                    val rows = arrayListOf(
                        Out("Kind", f.kind, true), Out("Sign bit", if (f.sign == 0) "0 (positive)" else "1 (negative)"),
                        Out("Exponent bits", f.exponentBits), Out("Mantissa bits", f.mantissaBits, wide = true), Out("Exponent (unbiased)", f.exponent.toString()),
                        Out("Hex", f.hex),
                    )
                    if (!stored.isNaN() && !stored.isInfinite()) rows.add(Out("Stored exactly as", BigDecimal(stored).toPlainString(), wide = true))
                    rows
                },
                summary = { v -> "Float layout of ${v.s("x")}" },
                extra = { _, _ -> Hint("Computers store most decimals like 0.1 as the nearest binary fraction, which is why 0.1 + 0.2 isn't exactly 0.3 in code.") },
            )
            else -> Panel(
                vm, "programmer-text",
                listOf(F("m", "", "0", opts = listOf("Encode text", "Decode Base64", "Decode hex")), F("t", "Text", "Hello, MAGNUS!", text = true, lines = 3)),
                { v ->
                    val t = v.s("t"); if (t.isEmpty()) throw BlankInput()
                    when (v.i("m")) {
                        1 -> listOf(Out("Decoded text", Prog.fromBase64(t), true))
                        2 -> listOf(Out("Decoded text", Prog.fromHex(t), true))
                        else -> {
                            val bytes = t.toByteArray(Charsets.UTF_8).size
                            val rows = arrayListOf(
                                Out("UTF-8 size", "$bytes bytes", true), Out("Hex", Prog.toHex(t).take(400), wide = true),
                                Out("Base64", Prog.toBase64(t), wide = true), Out("SHA-256", Prog.hash("SHA-256", t), wide = true),
                                Out("SHA-1", Prog.hash("SHA-1", t), wide = true), Out("MD5", Prog.hash("MD5", t), wide = true), Out("CRC-32", Prog.crc32(t)),
                            )
                            if (bytes <= 24) rows.add(2, Out("Binary", Prog.toBin(t), wide = true))
                            rows
                        }
                    }
                },
                summary = { v -> "Text tools on ${v.s("t").take(40)}" },
                extra = { _, _ -> Hint("MD5 and SHA-1 are fine for checksums but not for security. Everything is computed on your device.") },
            )
        }
    }
}

@Composable
private fun BasesTab(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    var base by rememberSaveable { mutableStateOf(2) }
    var width by rememberSaveable { mutableStateOf(2) }
    var text by rememberSaveable { mutableStateOf("202") }
    val radix = RADIX[base]
    val bits = WIDTHS[width]

    Chips(BASE_NAMES, base, { newBase ->
        val cur = try { Prog.parseBase(text, radix) } catch (e: MathError) { null }
        base = newBase
        if (cur != null) text = cur.toString(RADIX[newBase]).uppercase()
    }, Modifier.fillMaxWidth())
    Chips(WIDTHS.map { "$it-bit" }, width, { width = it }, Modifier.fillMaxWidth())
    KCard(Modifier.fillMaxWidth()) {
        KField("Value in ${BASE_NAMES[base].lowercase()}", text, { text = it.uppercase() }, keyboard = KeyboardType.Ascii, mono = true)
    }

    val value: BigInteger? = try { if (text.isBlank()) null else Prog.parseBase(text, radix) } catch (e: MathError) { null }
    if (text.isNotBlank() && value == null) {
        MessageCard("That isn't a valid ${BASE_NAMES[base].lowercase()} number.")
        return
    }
    if (value == null) { Hint("Type a number to see it in every base."); return }

    val u = Prog.unsigned(value, bits)
    val fits = value.signum() < 0 && value >= BigInteger.ONE.shiftLeft(bits - 1).negate() || value.signum() >= 0 && value.bitLength() <= bits
    KCard(Modifier.fillMaxWidth(), tint = c.pastel[1]) {
        listOf("Decimal (unsigned)" to u.toString(10), "Decimal (signed)" to Prog.signed(u, bits).toString(10), "Hex" to "0x" + u.toString(16).uppercase(), "Octal" to "0o" + u.toString(8), "Binary" to Prog.binary(u, bits)).forEach { (k, s) ->
            Text(k, style = T.small, color = c.muted)
            Text(s, style = T.mono.copy(color = c.text, fontSize = 15.sp))
        }
        if (!fits) Text("This doesn't fit in $bits bits, so the lowest $bits bits are shown.", style = T.small, color = c.danger)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KButton("Copy hex", { Actions.copy(ctx, "MAGNUS hex", "0x" + u.toString(16).uppercase()) }, Modifier.weight(1f), KStyle.Soft)
            KButton("Save", { vm.addHistory("programmer", "$text (${BASE_NAMES[base]}, $bits-bit)", "0x" + u.toString(16).uppercase() + " = " + u.toString(10)); Actions.toast(ctx, "Saved to History") }, Modifier.weight(1f), KStyle.Soft)
        }
    }
    KCard(Modifier.fillMaxWidth()) {
        Text("Tap a bit to flip it", style = T.h2, color = c.text)
        val rows = bits / 8
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (k in 0 until 8) {
                    val idx = bits - 1 - (r * 8 + k)
                    val on = u.testBit(idx)
                    Box(
                        Modifier.weight(1f).height(52.dp).bounce {
                            val flipped = if (on) u.clearBit(idx) else u.setBit(idx)
                            text = flipped.toString(radix).uppercase()
                        }.background(if (on) c.primary else c.surface2, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (on) "1" else "0", style = T.h2, color = if (on) c.onPrimary else c.text)
                            Text("$idx", style = T.small.copy(fontSize = 10.sp), color = if (on) c.onPrimary else c.muted)
                        }
                    }
                }
            }
        }
    }
}

// ====================================================================== CHEMISTRY

private val CAT_LIGHT = mapOf(
    "Alkali metal" to 0xFFFFC9C9, "Alkaline earth metal" to 0xFFFFE2BD, "Transition metal" to 0xFFFFF6B8, "Post-transition metal" to 0xFFD9F2C2,
    "Metalloid" to 0xFFBFEFE0, "Nonmetal" to 0xFFBFE3FF, "Halogen" to 0xFFD6D2FF, "Noble gas" to 0xFFF0CCFF, "Lanthanide" to 0xFFFFD1E8, "Actinide" to 0xFFFFC6DD,
)

@Composable
fun ChemistryScreen(vm: AppViewModel) {
    TabbedTool(listOf("Molar mass", "Periodic table", "Balance equation", "Solutions", "Acids & pH", "Gas laws"), "chemistry") { tab ->
        when (tab) {
            0 -> Panel(
                vm, "chemistry-molar",
                listOf(F("f", "Formula", "Ca(OH)2", text = true, hint = "e.g. H2SO4 or CuSO4.5H2O"), F("g", "Mass of sample (optional)", "", suffix = "g", optional = true)),
                { v ->
                    val formula = v.s("f"); if (formula.isBlank()) throw BlankInput()
                    val counts = Chem.parseFormula(formula)
                    val mm = Chem.molarMass(counts)
                    val rows = arrayListOf(Out("Molar mass", Fmt.num(mm, 8) + " g/mol", true), Out("Composition by mass", ""))
                    counts.forEach { (sym, n) ->
                        val e = Chem.bySym(sym)!!
                        val part = e.mass * n
                        rows.add(Out("${e.name} ($sym) × ${Fmt.num(n, 6)}", Fmt.num(part, 6) + " g/mol  ·  " + Fmt.num(part / mm * 100, 5) + "%"))
                    }
                    v.dn("g")?.let { g ->
                        val mol = g / mm
                        rows.add(Out("For ${num(g)} g", "")); rows.add(Out("Moles", Fmt.num(mol, 8) + " mol")); rows.add(Out("Molecules or formula units", num(mol * 6.02214076e23)))
                    }
                    rows
                },
                summary = { v -> "Molar mass of ${v.s("f")}" },
                extra = { _, _ -> Hint("Uses abridged standard atomic weights (about 4–5 significant figures).") },
            )
            1 -> PeriodicTab()
            2 -> Panel(
                vm, "chemistry-balance",
                listOf(F("eq", "Unbalanced equation", "C3H8 + O2 -> CO2 + H2O", text = true, lines = 2)),
                { v ->
                    val eq = v.s("eq"); if (eq.isBlank()) throw BlankInput()
                    listOf(Out("Balanced equation", Chem.balance(eq), wide = true))
                },
                summary = { v -> "Balance ${v.s("eq")}" },
                extra = { _, _ -> Hint("Write + between substances and -> between the two sides, e.g. Fe + O2 -> Fe2O3. Brackets work, charges and states don't.") },
            )
            3 -> SolutionsTab(vm)
            4 -> AcidsTab(vm)
            else -> GasTab(vm)
        }
    }
}

@Composable
private fun PeriodicTab() {
    val c = LocalMC.current
    val ctx = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<Element?>(null) }
    val grid = remember { Chem.elements.associateBy { Chem.position(it.z) } }
    val q = query.trim().lowercase()
    fun matches(e: Element) = q.isEmpty() || e.symbol.lowercase() == q || e.name.lowercase().contains(q) || e.z.toString() == q || e.category.lowercase().contains(q)

    KField("Search by name, symbol, number or family", query, { query = it }, keyboard = KeyboardType.Text)
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (row in 1..9) {
                if (row == 8) Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (col in 1..18) {
                        val e = grid[row to col]
                        if (e == null) Spacer(Modifier.size(width = 46.dp, height = 52.dp))
                        else {
                            val base = Color(CAT_LIGHT[e.category] ?: 0xFFEEEEEE)
                            val bg = if (c.isDark) base.copy(alpha = 0.38f) else base
                            Box(
                                Modifier.size(width = 46.dp, height = 52.dp).bounce { selected = e }
                                    .background(bg.copy(alpha = if (matches(e)) bg.alpha else 0.18f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${e.z}", style = T.small.copy(fontSize = 9.sp), color = c.muted)
                                    Text(e.symbol, style = T.h2.copy(fontSize = 16.sp), color = c.text)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    Hint("Swipe sideways to see the whole table. Colours show element families. Tap an element for details.")

    selected?.let { e ->
        KDialog("${e.name} (${e.symbol})", { selected = null }) {
            val block = when {
                e.z in 57..71 || e.z in 89..103 -> "f"
                e.group == null -> "–"
                e.group!! <= 2 || e.z == 2 -> "s"
                e.group!! in 3..12 -> "d"
                else -> "p"
            }
            val rows = listOf(
                "Atomic number" to "${e.z}",
                "Atomic mass" to (if (e.massIsMassNumber) "[${e.mass.toInt()}] (mass number of the most stable isotope)" else Fmt.num(e.mass, 8) + " u"),
                "Family" to e.category, "Period" to "${e.period}", "Group" to (e.group?.toString() ?: "f-block"), "Block" to block,
                "Electron configuration" to Chem.electronConfig(e.z),
            )
            rows.forEach { (k, v) -> Text(k, style = T.small, color = c.muted); Text(v, style = T.body, color = c.text) }
            KButton("Copy details", { Actions.copy(ctx, "MAGNUS element", rows.joinToString("\n") { "${it.first}: ${it.second}" }) }, Modifier.fillMaxWidth(), KStyle.Soft)
        }
    }
}

@Composable
private fun SolutionsTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("Molarity", "Dilution (M₁V₁ = M₂V₂)", "Mass percent & ppm"), mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "chemistry-molarity", listOf(F("g", "Mass of solute", "5.85", suffix = "g"), F("f", "Solute formula", "NaCl", text = true), F("v", "Volume of solution", "100", suffix = "mL")), { v ->
            val mm = Chem.molarMass(Chem.parseFormula(v.s("f").ifBlank { throw BlankInput() }))
            val mol = v.pos("g") / mm; val m = mol / (v.pos("v") / 1000)
            listOf(Out("Molarity", Fmt.num(m, 8) + " mol/L", true), Out("Moles of solute", Fmt.num(mol, 8) + " mol"), Out("Molar mass used", Fmt.num(mm, 6) + " g/mol"))
        }, { v -> "Molarity of ${v.s("g")} g ${v.s("f")}" })
        1 -> Panel(vm, "chemistry-dilution", listOf(F("m1", "Starting concentration M₁", "12", optional = true, suffix = "M"), F("v1", "Starting volume V₁", "", optional = true, suffix = "mL"), F("m2", "Final concentration M₂", "1", optional = true, suffix = "M"), F("v2", "Final volume V₂", "500", optional = true, suffix = "mL")), { v ->
            val m1 = v.dn("m1"); val v1 = v.dn("v1"); val m2 = v.dn("m2"); val v2 = v.dn("v2")
            if (listOf(m1, v1, m2, v2).count { it == null } != 1) throw MathError("Leave exactly one box blank")
            when {
                v1 == null -> { if (m1 == 0.0) throw MathError("M₁ can't be 0"); val r = m2!! * v2!! / m1!!; listOf(Out("Volume of stock needed V₁", num(r) + " mL", true), Out("Water to add", num(v2!! - r) + " mL")) }
                m1 == null -> { if (v1 == 0.0) throw MathError("V₁ can't be 0"); listOf(Out("Starting concentration M₁", num(m2!! * v2!! / v1!!) + " M", true)) }
                m2 == null -> { if (v2 == 0.0) throw MathError("V₂ can't be 0"); listOf(Out("Final concentration M₂", num(m1!! * v1!! / v2!!) + " M", true)) }
                else -> { if (m2 == 0.0) throw MathError("M₂ can't be 0"); listOf(Out("Final volume V₂", num(m1 * v1 / m2) + " mL", true)) }
            }
        }, { v -> "Dilution to ${v.s("m2")} M" })
        else -> Panel(vm, "chemistry-percent", listOf(F("s", "Mass of solute", "5", suffix = "g"), F("t", "Total mass of solution", "250", suffix = "g")), { v ->
            val f = v.d("s") / v.pos("t")
            listOf(Out("Mass percent", Fmt.num(f * 100, 8) + "% w/w", true), Out("Parts per million", Fmt.num(f * 1e6, 8) + " ppm"), Out("Parts per billion", Fmt.num(f * 1e9, 8) + " ppb"))
        }, { v -> "${v.s("s")} g in ${v.s("t")} g" })
    }
}

@Composable
private fun AcidsTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("pH from [H⁺]", "[H⁺] from pH", "Strong acid / base", "Weak acid (Ka)", "Buffer"), mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "chemistry-ph0", listOf(F("h", "[H⁺]", "0.001", suffix = "mol/L")), { v ->
            val ph = Chem.pH(v.d("h"))
            listOf(Out("pH", Fmt.num(ph, 8), true), Out("pOH", Fmt.num(14 - ph, 8)), Out("[OH⁻]", num(10.0.pow(ph - 14)) + " mol/L"), Out("Nature", if (ph < 6.995) "Acidic" else if (ph > 7.005) "Basic" else "Neutral"))
        }, { v -> "pH of ${v.s("h")} M H⁺" })
        1 -> Panel(vm, "chemistry-ph1", listOf(F("ph", "pH", "3.5")), { v ->
            listOf(Out("[H⁺]", num(10.0.pow(-v.d("ph"))) + " mol/L", true), Out("pOH", Fmt.num(14 - v.d("ph"), 8)), Out("[OH⁻]", num(10.0.pow(v.d("ph") - 14)) + " mol/L"))
        }, { v -> "[H⁺] at pH ${v.s("ph")}" })
        2 -> Panel(vm, "chemistry-strong", listOf(F("c", "Concentration", "0.01", suffix = "mol/L"), F("t", "", "0", opts = listOf("Strong acid (1 H⁺)", "Strong base (1 OH⁻)"))), { v ->
            val c = v.pos("c"); val ph = if (v.i("t") == 0) -log10(c) else 14 + log10(c)
            listOf(Out("pH", Fmt.num(ph, 8), true), Out("pOH", Fmt.num(14 - ph, 8)))
        }, { v -> "Strong ${if (v.i("t") == 0) "acid" else "base"} ${v.s("c")} M" })
        3 -> Panel(vm, "chemistry-weak", listOf(F("c", "Starting concentration", "0.1", suffix = "mol/L"), F("ka", "Acid constant Ka", "1.8E-5")), { v ->
            val h = Chem.weakAcidH(v.pos("c"), v.pos("ka"))
            listOf(Out("pH", Fmt.num(Chem.pH(h), 8), true), Out("[H⁺]", num(h) + " mol/L"), Out("Percent ionised", Fmt.num(h / v.pos("c") * 100, 6) + "%"), Out("pKa", Fmt.num(-log10(v.pos("ka")), 6)))
        }, { v -> "Weak acid ${v.s("c")} M, Ka ${v.s("ka")}" })
        else -> Panel(vm, "chemistry-buffer", listOf(F("pka", "pKa", "4.76"), F("a", "Conjugate base [A⁻]", "0.2", suffix = "mol/L"), F("ha", "Weak acid [HA]", "0.1", suffix = "mol/L")), { v ->
            listOf(Out("Buffer pH", Fmt.num(Chem.hendersonHasselbalch(v.d("pka"), v.pos("a"), v.pos("ha")), 8), true))
        }, { v -> "Buffer pKa ${v.s("pka")}" })
    }
}

@Composable
private fun GasTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("Ideal gas", "Combined gas law", "Gas density", "Volume at STP"), mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    val rAtm = 0.082057366
    when (mode) {
        0 -> Panel(vm, "chemistry-gas0", listOf(F("p", "Pressure", "", suffix = "atm", optional = true), F("v", "Volume", "22.4", suffix = "L", optional = true), F("n", "Amount", "1", suffix = "mol", optional = true), F("t", "Temperature", "273.15", suffix = "K", optional = true)), { v ->
            val p = v.dn("p"); val vol = v.dn("v"); val n = v.dn("n"); val t = v.dn("t")
            if (listOf(p, vol, n, t).count { it == null } != 1) throw MathError("Leave exactly one box blank")
            when {
                p == null -> listOf(Out("Pressure", num(n!! * rAtm * t!! / vol!!) + " atm", true))
                vol == null -> listOf(Out("Volume", num(n!! * rAtm * t!! / p) + " L", true))
                n == null -> listOf(Out("Amount", num(p * vol / (rAtm * t!!)) + " mol", true))
                else -> listOf(Out("Temperature", num(p * vol / (n * rAtm)) + " K", true), Out("In °C", num(p * vol / (n * rAtm) - 273.15)))
            }
        }, { v -> "Ideal gas law" })
        1 -> Panel(vm, "chemistry-gas1", listOf(F("p1", "P₁", "1", optional = true), F("v1", "V₁", "10", optional = true), F("t1", "T₁ (K)", "300", optional = true), F("p2", "P₂", "2", optional = true), F("v2", "V₂", "", optional = true), F("t2", "T₂ (K)", "350", optional = true)), { v ->
            val a = listOf(v.dn("p1"), v.dn("v1"), v.dn("t1"), v.dn("p2"), v.dn("v2"), v.dn("t2"))
            if (a.count { it == null } != 1) throw MathError("Leave exactly one box blank")
            val i = a.indexOfFirst { it == null }
            val p1 = a[0]; val v1 = a[1]; val t1 = a[2]; val p2 = a[3]; val v2 = a[4]; val t2 = a[5]
            val r = when (i) {
                0 -> v2!! * p2!! * t1!! / (t2!! * v1!!)
                1 -> p2!! * v2!! * t1!! / (t2!! * p1!!)
                2 -> p1!! * v1!! * t2!! / (p2!! * v2!!)
                3 -> p1!! * v1!! * t2!! / (t1!! * v2!!)
                4 -> p1!! * v1!! * t2!! / (t1!! * p2!!)
                else -> p2!! * v2!! * t1!! / (p1!! * v1!!)
            }
            if (r.isNaN() || r.isInfinite()) throw MathError("That combination divides by zero")
            listOf(Out(listOf("P₁", "V₁", "T₁", "P₂", "V₂", "T₂")[i], num(r), true))
        }, { v -> "Combined gas law" })
        2 -> Panel(vm, "chemistry-gas2", listOf(F("f", "Gas formula", "CO2", text = true), F("p", "Pressure", "1", suffix = "atm"), F("t", "Temperature", "298.15", suffix = "K")), { v ->
            val mm = Chem.molarMass(Chem.parseFormula(v.s("f").ifBlank { throw BlankInput() }))
            listOf(Out("Density", num(v.pos("p") * mm / (rAtm * v.pos("t"))) + " g/L", true), Out("Molar mass", Fmt.num(mm, 6) + " g/mol"))
        }, { v -> "Density of ${v.s("f")}" })
        else -> Panel(vm, "chemistry-gas3", listOf(F("n", "Amount", "2.5", suffix = "mol")), { v ->
            listOf(Out("Volume at 0 °C and 1 atm", num(v.d("n") * 22.413969545) + " L", true), Out("Volume at 25 °C and 1 atm", num(v.d("n") * 24.465) + " L"))
        }, { v -> "Gas volume for ${v.s("n")} mol" })
    }
}

