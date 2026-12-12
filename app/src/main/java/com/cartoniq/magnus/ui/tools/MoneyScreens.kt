package com.cartoniq.magnus.ui.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import com.cartoniq.magnus.engine.Finance
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.Units
import com.cartoniq.magnus.engine.gcdL
import com.cartoniq.magnus.ui.components.F
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.Out
import com.cartoniq.magnus.ui.components.Panel
import com.cartoniq.magnus.ui.components.SplitBar
import com.cartoniq.magnus.ui.components.TabbedTool
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.viewmodel.AppViewModel
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.round

private fun money(x: Double) = Fmt.money(x)
private fun num(x: Double) = Fmt.num(x, 10)
private fun pct(x: Double) = Fmt.num(x, 8) + "%"

// =============================================================== FINANCE

@Composable
fun FinanceScreen(vm: AppViewModel) {
    val c = LocalMC.current
    TabbedTool(listOf("EMI", "SIP", "Lump sum", "Simple interest", "FD", "RD", "CAGR", "Income tax", "GST / VAT"), "finance") { tab ->
        when (tab) {
            0 -> Panel(
                vm, "finance-emi",
                listOf(
                    F("amt", "Loan amount", "500000"), F("rate", "Interest rate", "9", suffix = "% a year"),
                    F("term", "Loan term", "5"), F("u", "", "0", opts = listOf("Years", "Months")),
                ),
                { v ->
                    val p = v.pos("amt"); val r = v.nonNeg("rate")
                    val months = if (v.i("u") == 0) Math.round(v.pos("term") * 12).coerceIn(0L, 100000L).toInt() else Math.round(v.pos("term")).coerceIn(0L, 100000L).toInt()
                    if (months < 1 || months > 1200) throw MathError("Term must be between 1 month and 100 years")
                    val emi = Finance.emi(p, r, months)
                    val total = emi * months
                    val rows = ArrayList<Out>()
                    rows.add(Out("Monthly EMI", money(emi), true))
                    rows.add(Out("Total interest", money(total - p)))
                    rows.add(Out("Total payment", money(total)))
                    rows.add(Out("Interest share of payment", pct((total - p) / total * 100)))
                    rows.add(Out("Year by year", ""))
                    Finance.loanYears(p, r, months).forEach {
                        rows.add(Out("Year ${it.period}", "Paid ${money(it.principalPaid + it.interestPaid)} · Left ${money(it.balance)}"))
                    }
                    rows
                },
                summary = { v -> "EMI on ${v.s("amt")} at ${v.s("rate")}% for ${v.s("term")} ${if (v.i("u") == 0) "years" else "months"}" },
                extra = { _, v ->
                    val parts = try {
                        val p = v.pos("amt")
                        val months = if (v.i("u") == 0) Math.round(v.pos("term") * 12).coerceIn(0L, 100000L).toInt() else Math.round(v.pos("term")).coerceIn(0L, 100000L).toInt()
                        val interest = Finance.emi(p, v.nonNeg("rate"), months) * months - p
                        listOf(p.toFloat() to c.primary, max(interest, 0.0).toFloat() to Color(0xFF7C6CFF))
                    } catch (e: Exception) { null }
                    if (parts != null) {
                        SplitBar(parts)
                        Hint("The first colour is the loan itself, the second is the interest you pay on top.")
                    }
                },
            )
            1 -> Panel(
                vm, "finance-sip",
                listOf(F("m", "Monthly investment", "5000"), F("r", "Expected return", "12", suffix = "% a year"), F("y", "Years", "10")),
                { v ->
                    val m = v.pos("m"); val y = v.pos("y")
                    val fv = Finance.sip(m, v.d("r"), y)
                    val invested = m * Math.floor(y * 12)
                    listOf(
                        Out("Future value", money(fv), true), Out("Total invested", money(invested)),
                        Out("Estimated gain", money(fv - invested)), Out("Money multiplied", num(fv / invested) + "×"),
                    )
                },
                summary = { v -> "SIP ${v.s("m")} a month at ${v.s("r")}% for ${v.s("y")} years" },
                extra = { _, _ -> Hint("Assumes a fixed return and investing at the start of every month. Real returns vary, so treat this as an estimate.") },
            )
            2 -> Panel(
                vm, "finance-lump",
                listOf(
                    F("p", "Amount", "100000"), F("r", "Interest rate", "7", suffix = "% a year"), F("y", "Years", "5"),
                    F("c", "", "0", opts = listOf("Yearly", "Half-yearly", "Quarterly", "Monthly", "Daily")),
                ),
                { v ->
                    val per = intArrayOf(1, 2, 4, 12, 365)[v.i("c").coerceIn(0, 4)]
                    val a = Finance.compound(v.pos("p"), v.d("r"), v.pos("y"), per)
                    listOf(Out("Maturity value", money(a), true), Out("Interest earned", money(a - v.pos("p"))), Out("Effective yearly rate", pct(((1 + v.d("r") / 100 / per).pow(per) - 1) * 100)))
                },
                summary = { v -> "Compound ${v.s("p")} at ${v.s("r")}% for ${v.s("y")} years" },
            )
            3 -> Panel(
                vm, "finance-simple",
                listOf(F("p", "Principal", "100000"), F("r", "Rate", "6", suffix = "% a year"), F("t", "Time", "3", suffix = "years")),
                { v ->
                    val i = v.pos("p") * v.d("r") * v.pos("t") / 100
                    listOf(Out("Simple interest", money(i), true), Out("Total amount", money(v.pos("p") + i)))
                },
                summary = { v -> "Simple interest on ${v.s("p")} at ${v.s("r")}% for ${v.s("t")} years" },
            )
            4 -> Panel(
                vm, "finance-fd",
                listOf(F("p", "Deposit", "100000"), F("r", "Interest rate", "7", suffix = "% a year"), F("m", "Term", "24", suffix = "months")),
                { v ->
                    val a = Finance.compound(v.pos("p"), v.d("r"), v.pos("m") / 12, 4)
                    listOf(Out("Maturity amount", money(a), true), Out("Interest earned", money(a - v.pos("p"))))
                },
                summary = { v -> "FD ${v.s("p")} at ${v.s("r")}% for ${v.s("m")} months" },
                extra = { _, _ -> Hint("Quarterly compounding, the common bank convention. Your bank's exact rules may differ slightly.") },
            )
            5 -> Panel(
                vm, "finance-rd",
                listOf(F("m", "Monthly deposit", "5000"), F("r", "Interest rate", "6.5", suffix = "% a year"), F("n", "Term", "36", suffix = "months")),
                { v ->
                    val months = v.int("n")
                    if (months < 1) throw MathError("Term must be at least 1 month")
                    val a = Finance.recurringDeposit(v.pos("m"), v.d("r"), months)
                    val dep = v.pos("m") * months
                    listOf(Out("Maturity amount", money(a), true), Out("Total deposited", money(dep)), Out("Interest earned", money(a - dep)))
                },
                summary = { v -> "RD ${v.s("m")} a month at ${v.s("r")}% for ${v.s("n")} months" },
                extra = { _, _ -> Hint("Quarterly compounding with deposits at the start of each month. Your bank's exact rules may differ slightly.") },
            )
            6 -> Panel(
                vm, "finance-cagr",
                listOf(F("s", "Starting value", "100000"), F("e", "Ending value", "250000"), F("y", "Years", "5")),
                { v ->
                    val g = Finance.cagr(v.pos("s"), v.pos("e"), v.pos("y"))
                    val rows = arrayListOf(Out("CAGR", pct(g), true), Out("Total growth", pct((v.pos("e") / v.pos("s") - 1) * 100)))
                    if (g > 0) rows.add(Out("Years to double at this rate", Fmt.num(ln(2.0) / ln(1 + g / 100), 5)))
                    rows
                },
                summary = { v -> "CAGR from ${v.s("s")} to ${v.s("e")} in ${v.s("y")} years" },
            )
            7 -> Panel(
                vm, "finance-tax",
                listOf(
                    F("inc", "Yearly income", "1500000"), F("ded", "Deduction (e.g. standard)", "75000"),
                    F("slabs", "Tax slabs (upper limit:percent)", "400000:0;800000:5;1200000:10;1600000:15;2000000:20;2400000:25;inf:30", text = true, lines = 3),
                    F("reb", "No tax if taxable income is up to", "1200000"), F("cess", "Cess", "4", suffix = "%"),
                ),
                { v ->
                    val t = Finance.tax(v.nonNeg("inc"), v.nonNeg("ded"), Finance.parseSlabs(v.s("slabs")), v.nonNeg("reb"), v.nonNeg("cess"))
                    val rows = ArrayList<Out>()
                    rows.add(Out("Tax payable", money(t.total), true))
                    rows.add(Out("Taxable income", money(t.taxable)))
                    rows.add(Out("Tax by slab", ""))
                    t.rows.forEach { rows.add(Out("", it)) }
                    rows.add(Out("Tax before rebate", money(t.slabTax)))
                    if (t.rebateApplied) rows.add(Out("Rebate", "Tax waived (income within limit)"))
                    rows.add(Out("Cess", money(t.cess)))
                    if (v.nonNeg("inc") > 0) rows.add(Out("Effective rate", pct(t.total / v.nonNeg("inc") * 100)))
                    rows.add(Out("Income after tax", money(v.nonNeg("inc") - t.total)))
                    rows
                },
                summary = { v -> "Income tax on ${v.s("inc")}" },
                extra = { _, _ ->
                    Hint("Slabs and limits are editable because tax rules change. The defaults follow India's new tax regime for FY 2025–26 as I know it. Always check the current rules before relying on this.")
                },
            )
            else -> Panel(
                vm, "finance-gst",
                listOf(F("a", "Amount", "1000"), F("r", "GST / VAT rate", "18", suffix = "%"), F("m", "", "0", opts = listOf("Add tax", "Remove tax"))),
                { v ->
                    val a = v.pos("a"); val r = v.nonNeg("r")
                    val base = if (v.i("m") == 0) a else a / (1 + r / 100)
                    val tax = base * r / 100
                    listOf(
                        Out(if (v.i("m") == 0) "Total with tax" else "Price before tax", money(if (v.i("m") == 0) base + tax else base), true),
                        Out("Tax amount", money(tax)), Out("Split in two halves (e.g. CGST + SGST)", money(tax / 2) + " + " + money(tax / 2)),
                    )
                },
                summary = { v -> "${if (v.i("m") == 0) "Add" else "Remove"} ${v.s("r")}% tax on ${v.s("a")}" },
            )
        }
    }
}

// =============================================================== PERCENT

@Composable
fun PercentScreen(vm: AppViewModel) {
    TabbedTool(listOf("Percentage", "Discount", "Profit & loss", "Ratio", "Fractions"), "percent") { tab ->
        when (tab) {
            0 -> PercentageTab(vm)
            1 -> Panel(
                vm, "percent-discount",
                listOf(F("p", "Original price", "2499"), F("d", "Discount", "30", suffix = "%"), F("e", "Extra discount", "", suffix = "%", optional = true), F("t", "Tax added", "", suffix = "%", optional = true)),
                { v ->
                    val p = v.pos("p")
                    val d1 = p * (1 - v.nonNeg("d") / 100)
                    val e = v.dn("e") ?: 0.0
                    val d2 = d1 * (1 - e / 100)
                    val t = v.dn("t") ?: 0.0
                    val fin = d2 * (1 + t / 100)
                    val rows = arrayListOf(Out("You pay", money(fin), true), Out("After discount", money(d1)))
                    if (e > 0) rows.add(Out("After extra discount", money(d2)))
                    if (t > 0) rows.add(Out("Tax", money(d2 * t / 100)))
                    rows.add(Out("You save", money(p - d2) + "  (" + pct((p - d2) / p * 100) + ")"))
                    rows
                },
                summary = { v -> "${v.s("d")}% off ${v.s("p")}" },
            )
            2 -> ProfitTab(vm)
            3 -> Panel(
                vm, "percent-ratio",
                listOf(
                    F("a", "A", "3", optional = true), F("b", "B", "4", optional = true),
                    F("c", "C", "9", optional = true), F("d", "D", "", optional = true, hint = "leave blank to solve"),
                ),
                { v ->
                    val a = v.dn("a"); val b = v.dn("b"); val c = v.dn("c"); val d = v.dn("d")
                    val blanks = listOf(a, b, c, d).count { it == null }
                    if (blanks != 1) throw MathError("Leave exactly one box blank: A : B = C : D")
                    val solved: List<Double> = when {
                        d == null -> { val x = a!!; val y = b!!; val z = c!!; if (x == 0.0) throw MathError("A can't be 0"); listOf(x, y, z, y * z / x) }
                        c == null -> { val x = a!!; val y = b!!; if (y == 0.0) throw MathError("B can't be 0"); listOf(x, y, x * d / y, d) }
                        b == null -> { val x = a!!; if (c == 0.0) throw MathError("C can't be 0"); listOf(x, x * d / c, c, d) }
                        else -> { if (d == 0.0) throw MathError("D can't be 0"); listOf(b * c / d, b, c, d) }
                    }
                    val ra = solved[0]; val rb = solved[1]; val rc = solved[2]; val rd = solved[3]
                    val rows = arrayListOf(Out("Solved", "${num(ra)} : ${num(rb)} = ${num(rc)} : ${num(rd)}", true))
                    if (ra == floor(ra) && rb == floor(rb) && ra != 0.0 && rb != 0.0) {
                        val g = gcdL(ra.toLong(), rb.toLong())
                        rows.add(Out("Simplest form of A : B", "${ra.toLong() / g} : ${rb.toLong() / g}"))
                    }
                    rows.add(Out("Value of the ratio A/B", num(ra / rb)))
                    rows
                },
            )
            else -> Panel(
                vm, "percent-fraction",
                listOf(
                    F("a", "First fraction: numerator", "1"), F("b", "denominator", "2"),
                    F("op", "", "0", opts = listOf("+", "−", "×", "÷")),
                    F("c", "Second fraction: numerator", "1"), F("d", "denominator", "3"),
                ),
                { v ->
                    val a = v.int("a").toLong(); val b = v.int("b").toLong(); val c = v.int("c").toLong(); val d = v.int("d").toLong()
                    if (b == 0L || d == 0L) throw MathError("A denominator can't be 0")
                    var n: Long; var m: Long
                    when (v.i("op")) {
                        0 -> { n = a * d + c * b; m = b * d }
                        1 -> { n = a * d - c * b; m = b * d }
                        2 -> { n = a * c; m = b * d }
                        else -> { if (c == 0L) throw MathError("Can't divide by zero"); n = a * d; m = b * c }
                    }
                    if (m < 0) { n = -n; m = -m }
                    val g = gcdL(n, m).coerceAtLeast(1)
                    n /= g; m /= g
                    val whole = n / m; val rem = abs(n % m)
                    val rows = arrayListOf(Out("Answer", if (m == 1L) "$n" else "$n/$m", true), Out("Decimal", num(n.toDouble() / m)), Out("Percent", pct(n.toDouble() / m * 100)))
                    if (m != 1L && abs(whole) >= 1) rows.add(Out("Mixed number", "$whole and $rem/$m"))
                    rows
                },
            )
        }
    }
}

@Composable
private fun PercentageTab(vm: AppViewModel) {
    var mode by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val modes = listOf("X% of Y", "X is what % of Y", "% change", "Increase by %", "Decrease by %", "Find original")
    com.cartoniq.magnus.ui.components.Chips(modes, mode, { mode = it }, Modifier.padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "percent-of", listOf(F("p", "Percent", "15", suffix = "%"), F("y", "Of", "240")), { v -> listOf(Out("Result", num(v.d("p") * v.d("y") / 100), true)) }, { v -> "${v.s("p")}% of ${v.s("y")}" })
        1 -> Panel(vm, "percent-what", listOf(F("x", "Value", "30"), F("y", "Out of", "120")), { v ->
            if (v.d("y") == 0.0) throw MathError("Out of can't be 0")
            listOf(Out("Percentage", pct(v.d("x") / v.d("y") * 100), true))
        }, { v -> "${v.s("x")} out of ${v.s("y")}" })
        2 -> Panel(vm, "percent-change", listOf(F("a", "From", "80"), F("b", "To", "100")), { v ->
            if (v.d("a") == 0.0) throw MathError("Starting value can't be 0")
            val ch = (v.d("b") - v.d("a")) / abs(v.d("a")) * 100
            listOf(Out(if (ch >= 0) "Increase" else "Decrease", pct(abs(ch)), true), Out("Difference", num(v.d("b") - v.d("a"))))
        }, { v -> "Change from ${v.s("a")} to ${v.s("b")}" })
        3 -> Panel(vm, "percent-inc", listOf(F("v", "Value", "200"), F("p", "Increase by", "12", suffix = "%")), { v ->
            listOf(Out("New value", num(v.d("v") * (1 + v.d("p") / 100)), true), Out("Amount added", num(v.d("v") * v.d("p") / 100)))
        }, { v -> "${v.s("v")} + ${v.s("p")}%" })
        4 -> Panel(vm, "percent-dec", listOf(F("v", "Value", "200"), F("p", "Decrease by", "12", suffix = "%")), { v ->
            listOf(Out("New value", num(v.d("v") * (1 - v.d("p") / 100)), true), Out("Amount removed", num(v.d("v") * v.d("p") / 100)))
        }, { v -> "${v.s("v")} − ${v.s("p")}%" })
        else -> Panel(vm, "percent-orig", listOf(F("f", "Value after the change", "112"), F("p", "Change that was applied (− for a decrease)", "12", suffix = "%")), { v ->
            val k = 1 + v.d("p") / 100
            if (k == 0.0) throw MathError("A 100% decrease leaves nothing to work back from")
            listOf(Out("Original value", num(v.d("f") / k), true))
        }, { v -> "Original before ${v.s("p")}% gave ${v.s("f")}" })
    }
}

@Composable
private fun ProfitTab(vm: AppViewModel) {
    var mode by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    com.cartoniq.magnus.ui.components.Chips(listOf("Cost & selling", "Cost & margin", "Cost & markup", "Selling & margin"), mode, { mode = it }, Modifier.padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "profit-a", listOf(F("c", "Cost price", "800"), F("s", "Selling price", "1000")), { v ->
            val cst = v.pos("c"); val s = v.pos("s")
            val pl = s - cst
            listOf(
                Out(if (pl >= 0) "Profit" else "Loss", money(abs(pl)), true),
                Out(if (pl >= 0) "Profit on cost (markup)" else "Loss on cost", pct(abs(pl) / cst * 100)),
                Out("Margin on selling price", pct(abs(pl) / s * 100)),
            )
        }, { v -> "Cost ${v.s("c")}, sold for ${v.s("s")}" })
        1 -> Panel(vm, "profit-b", listOf(F("c", "Cost price", "800"), F("m", "Margin on selling price", "20", suffix = "%")), { v ->
            val m = v.d("m")
            if (m >= 100) throw MathError("Margin must be below 100%")
            val s = v.pos("c") / (1 - m / 100)
            listOf(Out("Selling price", money(s), true), Out("Profit", money(s - v.pos("c"))))
        }, { v -> "${v.s("m")}% margin on cost ${v.s("c")}" })
        2 -> Panel(vm, "profit-c", listOf(F("c", "Cost price", "800"), F("k", "Markup on cost", "25", suffix = "%")), { v ->
            val s = v.pos("c") * (1 + v.d("k") / 100)
            listOf(Out("Selling price", money(s), true), Out("Profit", money(s - v.pos("c"))), Out("Margin on selling price", pct((s - v.pos("c")) / s * 100)))
        }, { v -> "${v.s("k")}% markup on cost ${v.s("c")}" })
        else -> Panel(vm, "profit-d", listOf(F("s", "Selling price", "1000"), F("m", "Margin on selling price", "20", suffix = "%")), { v ->
            val cst = v.pos("s") * (1 - v.d("m") / 100)
            listOf(Out("Cost price", money(cst), true), Out("Profit", money(v.pos("s") - cst)))
        }, { v -> "Cost for ${v.s("m")}% margin at price ${v.s("s")}" })
    }
}

// =============================================================== EVERYDAY

@Composable
fun EverydayScreen(vm: AppViewModel) {
    TabbedTool(listOf("Tip & split", "Fuel & trip", "Unit price", "Speed · time · distance"), "everyday") { tab ->
        when (tab) {
            0 -> Panel(
                vm, "everyday-tip",
                listOf(F("b", "Bill", "1850"), F("t", "Tip", "10", suffix = "%"), F("n", "People", "4"), F("r", "", "0", opts = listOf("Exact", "Round each share up"))),
                { v ->
                    val bill = v.pos("b"); val n = v.int("n")
                    if (n < 1) throw MathError("People must be at least 1")
                    val tip = bill * v.nonNeg("t") / 100
                    val total = bill + tip
                    var each = total / n
                    if (v.i("r") == 1) each = Math.ceil(each)
                    listOf(Out("Each person pays", money(each), true), Out("Tip", money(tip)), Out("Total bill with tip", money(total)), Out("Collected", money(each * n)))
                },
                summary = { v -> "Split ${v.s("b")} between ${v.s("n")} with ${v.s("t")}% tip" },
            )
            1 -> Panel(
                vm, "everyday-fuel",
                listOf(F("d", "Distance", "320", suffix = "km"), F("e", "Efficiency", "16", suffix = "km per litre"), F("p", "Fuel price", "105", suffix = "per litre"), F("n", "Share between", "1", suffix = "people")),
                { v ->
                    val litres = v.pos("d") / v.pos("e")
                    val cost = litres * v.pos("p")
                    val n = max(1, v.int("n"))
                    val rows = arrayListOf(Out("Fuel cost", money(cost), true), Out("Fuel needed", Fmt.num(litres, 6) + " L"), Out("Cost per km", money(cost / v.pos("d"))))
                    if (n > 1) rows.add(Out("Each person", money(cost / n)))
                    rows
                },
                summary = { v -> "Trip ${v.s("d")} km at ${v.s("e")} km/L" },
            )
            2 -> Panel(
                vm, "everyday-unit",
                listOf(F("p1", "Product A: price", "249"), F("q1", "Product A: quantity", "500"), F("p2", "Product B: price", "450"), F("q2", "Product B: quantity", "1000")),
                { v ->
                    val a = v.pos("p1") / v.pos("q1"); val b = v.pos("p2") / v.pos("q2")
                    val better = if (a < b) "A" else if (b < a) "B" else "Same"
                    val save = abs(a - b) / max(a, b) * 100
                    listOf(
                        Out("Better value", if (better == "Same") "Both cost the same per unit" else "Product $better", true),
                        Out("A per unit", Fmt.num(a, 6)), Out("B per unit", Fmt.num(b, 6)),
                        Out("You save per unit with " + (if (better == "Same") "either" else better), pct(save)),
                    )
                },
                summary = { v -> "Compare ${v.s("p1")}/${v.s("q1")} with ${v.s("p2")}/${v.s("q2")}" },
                extra = { _, _ -> Hint("Use the same unit for both quantities (for example both in grams).") },
            )
            else -> Panel(
                vm, "everyday-speed",
                listOf(
                    F("d", "Distance", "", suffix = "km", optional = true), F("s", "Speed", "60", suffix = "km/h", optional = true),
                    F("t", "Time", "2.5", suffix = "hours", optional = true),
                ),
                { v ->
                    val d = v.dn("d"); val s = v.dn("s"); val t = v.dn("t")
                    if (listOf(d, s, t).count { it == null } != 1) throw MathError("Leave exactly one box blank and I'll work it out")
                    when {
                        d == null -> listOf(Out("Distance", Fmt.num(s!! * t!!, 8) + " km", true))
                        s == null -> { if (t == 0.0) throw MathError("Time can't be 0"); listOf(Out("Speed", Fmt.num(d / t!!, 8) + " km/h", true)) }
                        else -> {
                            if (s == 0.0) throw MathError("Speed can't be 0")
                            val h = d / s
                            val hh = floor(h).toInt(); val mm = round((h - hh) * 60).toInt()
                            listOf(Out("Time", Fmt.num(h, 8) + " hours", true), Out("As hours and minutes", "${hh}h ${mm}m"))
                        }
                    }
                },
            )
        }
    }
}

// =============================================================== DATA STORAGE

@Composable
fun DataStorageScreen(vm: AppViewModel) {
    val dec = Units.decimalData
    val bin = Units.binaryData
    TabbedTool(listOf("Decimal (KB)", "Binary (KiB)", "Transfer time", "How many fit?"), "datastore") { tab ->
        when (tab) {
            0, 1 -> {
                val list = if (tab == 0) dec else bin
                val key = if (tab == 0) "dec" else "bin"
                Panel(
                    vm, "datastore-convert-$key",
                    listOf(
                        F("v", "Value", "256"),
                        F("from", "From", "3", opts = list.map { it.symbol }),
                        F("to", "To", "2", opts = list.map { it.symbol }),
                    ),
                    { v ->
                        val a = list.getOrElse(v.i("from")) { list[0] }
                        val b = list.getOrElse(v.i("to")) { list[0] }
                        val bits = v.d("v") * a.bits
                        val rows = ArrayList<Out>()
                        rows.add(Out("${Fmt.num(v.d("v"), 10)} ${a.symbol} is", Fmt.num(bits / b.bits, 12) + " " + b.symbol, true))
                        rows.add(Out("In every unit", ""))
                        list.forEach { rows.add(Out(it.symbol, Fmt.num(bits / it.bits, 12))) }
                        rows
                    },
                    summary = { v -> "${v.s("v")} ${list.getOrNull(v.i("from"))?.symbol ?: ""} to ${list.getOrNull(v.i("to"))?.symbol ?: ""}" },
                    extra = { _, _ ->
                        Hint(if (tab == 0) "Decimal: 1 KB = 1000 bytes. Drive makers use this." else "Binary: 1 KiB = 1024 bytes. Many operating systems show sizes this way, which is why a 256 GB drive can show less space.")
                    },
                )
            }
            2 -> {
                val sizeUnits = listOf("MB", "GB", "TB")
                val sizeBits = doubleArrayOf(8e6, 8e9, 8e12)
                val speedUnits = listOf("Mbps", "Gbps", "MB/s", "GB/s", "kbps")
                val speedBits = doubleArrayOf(1e6, 1e9, 8e6, 8e9, 1e3)
                Panel(
                    vm, "datastore-transfer",
                    listOf(
                        F("s", "File size", "4.7"), F("su", "", "1", opts = sizeUnits),
                        F("v", "Connection speed", "100"), F("vu", "", "0", opts = speedUnits),
                    ),
                    { v ->
                        val bits = v.pos("s") * sizeBits[v.i("su").coerceIn(0, 2)]
                        val bps = v.pos("v") * speedBits[v.i("vu").coerceIn(0, 4)]
                        val secs = Units.transferSeconds(bits, bps)
                        listOf(Out("Time needed", Units.duration(secs), true), Out("In seconds", Fmt.num(secs, 8)))
                    },
                    summary = { v -> "Transfer ${v.s("s")} ${sizeUnits[v.i("su").coerceIn(0, 2)]} at ${v.s("v")} ${speedUnits[v.i("vu").coerceIn(0, 4)]}" },
                    extra = { _, _ -> Hint("Best case. Real downloads are usually a little slower because of network overhead.") },
                )
            }
            else -> {
                val bigUnits = listOf("GB", "TB", "MB")
                val bigBytes = doubleArrayOf(1e9, 1e12, 1e6)
                val smallUnits = listOf("KB", "MB", "GB")
                val smallBytes = doubleArrayOf(1e3, 1e6, 1e9)
                Panel(
                    vm, "datastore-fit",
                    listOf(
                        F("c", "Storage space", "128"), F("cu", "", "0", opts = bigUnits),
                        F("i", "Size of one file", "4.5"), F("iu", "", "1", opts = smallUnits),
                    ),
                    { v ->
                        val cap = v.pos("c") * bigBytes[v.i("cu").coerceIn(0, 2)]
                        val one = v.pos("i") * smallBytes[v.i("iu").coerceIn(0, 2)]
                        val n = floor(cap / one)
                        listOf(Out("Files that fit", Fmt.num(n, 15), true), Out("Space left over", Fmt.num((cap - n * one) / smallBytes[v.i("iu").coerceIn(0, 2)], 8) + " " + smallUnits[v.i("iu").coerceIn(0, 2)]))
                    },
                    summary = { v -> "Fit ${v.s("i")} ${smallUnits[v.i("iu").coerceIn(0, 2)]} files in ${v.s("c")} ${bigUnits[v.i("cu").coerceIn(0, 2)]}" },
                )
            }
        }
    }
}

