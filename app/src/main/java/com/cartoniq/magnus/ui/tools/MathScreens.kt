package com.cartoniq.magnus.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.engine.AngleMode
import com.cartoniq.magnus.engine.Env
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.Mat
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.MatrixOps
import com.cartoniq.magnus.engine.Numeric
import com.cartoniq.magnus.engine.Stats
import com.cartoniq.magnus.engine.Sym
import com.cartoniq.magnus.engine.eval
import com.cartoniq.magnus.engine.evaluate
import com.cartoniq.magnus.engine.ncr
import com.cartoniq.magnus.engine.npr
import com.cartoniq.magnus.engine.parse
import com.cartoniq.magnus.ui.components.BlankInput
import com.cartoniq.magnus.ui.components.Chips
import com.cartoniq.magnus.ui.components.F
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Out
import com.cartoniq.magnus.ui.components.Panel
import com.cartoniq.magnus.ui.components.TabbedTool
import com.cartoniq.magnus.ui.components.V
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

private fun num(x: Double) = Fmt.num(x, 10)

// ====================================================================== MATRIX

private val MATRIX_OPS = listOf("A + B", "A − B", "A × B", "Aᵀ", "det A", "A⁻¹", "rank A", "trace A", "RREF A", "Eigen A", "Aⁿ", "Solve A·x = b")

private class MOut(val title: String, val matrix: Mat? = null, val lines: List<String> = emptyList())

private fun toMat(cells: List<String>, r: Int, c: Int, name: String): Mat = Array(r) { i ->
    DoubleArray(c) { j ->
        val t = cells.getOrElse(i * 5 + j) { "" }.trim()
        if (t.isEmpty()) 0.0 else try { evaluate(t) } catch (e: MathError) { throw MathError("Matrix $name, row ${i + 1}, column ${j + 1}: ${e.message}") }
    }
}

private fun matText(m: Mat) = m.joinToString("\n") { row -> row.joinToString("  ") { Fmt.num(it, 8) } }

@Composable
fun MatrixScreen(vm: AppViewModel) {
    TabbedTool(listOf("Matrices", "Vectors"), "matrix") { tab -> if (tab == 0) MatrixTab(vm) else VectorTab(vm) }
}

@Composable
private fun MatrixTab(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    var ra by rememberSaveable { mutableStateOf(2) }
    var ca by rememberSaveable { mutableStateOf(2) }
    var rb by rememberSaveable { mutableStateOf(2) }
    var cb by rememberSaveable { mutableStateOf(2) }
    var a by rememberSaveable { mutableStateOf(List(25) { when (it) { 0 -> "4"; 1 -> "7"; 5 -> "2"; 6 -> "6"; else -> "" } }) }
    var b by rememberSaveable { mutableStateOf(List(25) { when (it) { 0 -> "1"; 1 -> "2"; 5 -> "3"; 6 -> "4"; else -> "" } }) }
    var op by rememberSaveable { mutableStateOf(2) }
    var pw by rememberSaveable { mutableStateOf("2") }

    Chips(MATRIX_OPS, op, { op = it }, Modifier.fillMaxWidth())
    MatrixEditor("Matrix A", ra, ca, a, { ra = it }, { ca = it }) { i, t -> a = a.toMutableList().also { l -> l[i] = t } }
    val usesB = op == 0 || op == 1 || op == 2 || op == 11
    if (usesB) {
        MatrixEditor(if (op == 11) "Vector b (first column of B)" else "Matrix B", rb, cb, b, { rb = it }, { cb = it }) { i, t -> b = b.toMutableList().also { l -> l[i] = t } }
    }
    if (op == 10) KCard(Modifier.fillMaxWidth()) { KField("Power n (whole number, negative allowed)", pw, { pw = it }, keyboard = KeyboardType.Number) }

    var err: String? = null
    var out: MOut? = null
    try {
        val A = toMat(a, ra, ca, "A")
        out = when (op) {
            0 -> MOut("A + B", MatrixOps.add(A, toMat(b, rb, cb, "B"), 1.0))
            1 -> MOut("A − B", MatrixOps.add(A, toMat(b, rb, cb, "B"), -1.0))
            2 -> MOut("A × B", MatrixOps.mul(A, toMat(b, rb, cb, "B")))
            3 -> MOut("Transpose of A", MatrixOps.transpose(A))
            4 -> MOut("Determinant", lines = listOf("det(A) = " + num(MatrixOps.det(A))))
            5 -> MOut("Inverse of A", MatrixOps.inverse(A) ?: throw MathError("A isn't invertible (its determinant is 0)"))
            6 -> MOut("Rank", lines = listOf("rank(A) = ${MatrixOps.rank(A)}"))
            7 -> MOut("Trace", lines = listOf("trace(A) = " + num(MatrixOps.trace(A))))
            8 -> { val (m, piv) = MatrixOps.rref(A); MOut("Reduced row echelon form", m, listOf("Pivot columns: " + piv.joinToString { (it + 1).toString() })) }
            9 -> {
                val ev = MatrixOps.eigenvalues(A)
                val lines = ArrayList<String>()
                ev.forEachIndexed { i, z ->
                    var line = "λ${i + 1} = ${Fmt.cx(z.re, z.im, 9)}"
                    if (z.im == 0.0) {
                        MatrixOps.eigenvector(A, z.re)?.let { vec -> line += "   v = (" + vec.joinToString(", ") { Fmt.num(it, 6) } + ")" }
                    }
                    lines.add(line)
                }
                lines.add("Eigenvectors are shown for real eigenvalues, scaled to length 1.")
                MOut("Eigenvalues", lines = lines)
            }
            10 -> {
                val n = evaluate(pw).let { if (it != Math.floor(it)) throw MathError("Power must be a whole number") else it.toInt() }
                if (abs(n) > 1000) throw MathError("Keep the power between −1000 and 1000")
                MOut("A to the power $n", MatrixOps.pow(A, n))
            }
            else -> {
                val bm = toMat(b, rb, cb, "B")
                if (rb != ra) throw MathError("b needs ${ra} rows to match A")
                val x = MatrixOps.solve(A, DoubleArray(ra) { bm[it][0] }) ?: throw MathError("No single solution: A is singular or the system is inconsistent")
                MOut("Solution of A·x = b", lines = x.mapIndexed { i, v -> "x${i + 1} = " + num(v) })
            }
        }
    } catch (e: MathError) { err = e.message }
    catch (e: Exception) { err = "Check the numbers in the boxes" }
    val error = err
    val result = out

    if (error != null) MessageCard(error)
    if (result != null) {
        KCard(Modifier.fillMaxWidth(), tint = c.pastel[1]) {
            Text(result.title, style = T.small, color = c.muted)
            result.matrix?.let { MatrixView(it) }
            result.lines.forEach { Text(it, style = T.body, color = c.text) }
            val copy = (result.matrix?.let { matText(it) + "\n" } ?: "") + result.lines.joinToString("\n")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KButton("Copy", { Actions.copy(ctx, "MAGNUS matrix", copy) }, Modifier.weight(1f), KStyle.Soft)
                KButton("Save", { vm.addHistory("matrix", MATRIX_OPS[op], copy.replace("\n", " | ")); Actions.toast(ctx, "Saved to History") }, Modifier.weight(1f), KStyle.Soft)
            }
        }
    }
    Hint("Empty boxes count as 0. You can type expressions like 1/3 or sqrt(2).")
}

@Composable
private fun MatrixEditor(
    title: String, rows: Int, cols: Int, cells: List<String>,
    onRows: (Int) -> Unit, onCols: (Int) -> Unit, onCell: (Int, String) -> Unit,
) {
    val c = LocalMC.current
    KCard(Modifier.fillMaxWidth()) {
        Text(title, style = T.h2, color = c.text)
        Text("Rows", style = T.small, color = c.muted)
        Chips(listOf("1", "2", "3", "4", "5"), rows - 1, { onRows(it + 1) }, Modifier.fillMaxWidth())
        Text("Columns", style = T.small, color = c.muted)
        Chips(listOf("1", "2", "3", "4", "5"), cols - 1, { onCols(it + 1) }, Modifier.fillMaxWidth())
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (k in 0 until cols) {
                    val idx = r * 5 + k
                    BasicTextField(
                        value = cells.getOrElse(idx) { "" }, onValueChange = { onCell(idx, it) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        singleLine = true,
                        textStyle = T.body.copy(color = c.text, textAlign = TextAlign.Center, fontSize = 15.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions.Default,
                        cursorBrush = SolidColor(c.accentText),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).background(c.surface2, RoundedCornerShape(12.dp)).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) { inner() }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MatrixView(m: Mat) {
    val c = LocalMC.current
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Column(Modifier.background(c.surface, RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            m.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { v -> Text(Fmt.num(v, 8), style = T.mono.copy(color = c.text), textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 56.dp)) }
                }
            }
        }
    }
}


@Composable
private fun VectorTab(vm: AppViewModel) {
    Panel(
        vm, "matrix-vectors",
        listOf(
            F("a1", "Vector A: x", "1"), F("a2", "Vector A: y", "2"), F("a3", "Vector A: z", "3"),
            F("b1", "Vector B: x", "4"), F("b2", "Vector B: y", "-1"), F("b3", "Vector B: z", "2"),
        ),
        { v ->
            val a = doubleArrayOf(v.d("a1"), v.d("a2"), v.d("a3")); val b = doubleArrayOf(v.d("b1"), v.d("b2"), v.d("b3"))
            fun vec(x: DoubleArray) = "(" + x.joinToString(", ") { Fmt.num(it, 8) } + ")"
            val cr = MatrixOps.cross(a, b)
            val rows = arrayListOf(
                Out("Dot product A · B", num(MatrixOps.dot(a, b)), true),
                Out("Cross product A × B", vec(cr), wide = true),
                Out("|A|", num(MatrixOps.norm(a))), Out("|B|", num(MatrixOps.norm(b))),
                Out("Area of the parallelogram", num(MatrixOps.norm(cr))), Out("Area of the triangle", num(MatrixOps.norm(cr) / 2)),
            )
            if (MatrixOps.norm(a) > 0 && MatrixOps.norm(b) > 0) {
                val ang = MatrixOps.angleBetween(a, b)
                rows.add(Out("Angle between them", num(Math.toDegrees(ang)) + "°  (" + num(ang) + " rad)"))
                val k = MatrixOps.dot(a, b) / MatrixOps.dot(b, b)
                rows.add(Out("Projection of A onto B", vec(DoubleArray(3) { b[it] * k }), wide = true))
                rows.add(Out("Unit vector of A", vec(DoubleArray(3) { a[it] / MatrixOps.norm(a) }), wide = true))
                if (abs(MatrixOps.dot(a, b)) < 1e-9 * MatrixOps.norm(a) * MatrixOps.norm(b)) rows.add(Out("Relationship", "A and B are perpendicular"))
                else if (MatrixOps.norm(cr) < 1e-9 * MatrixOps.norm(a) * MatrixOps.norm(b)) rows.add(Out("Relationship", "A and B are parallel"))
            }
            rows
        },
        summary = { v -> "Vectors (${v.s("a1")}, ${v.s("a2")}, ${v.s("a3")}) and (${v.s("b1")}, ${v.s("b2")}, ${v.s("b3")})" },
        extra = { _, _ -> Hint("For 2D vectors, set z to 0.") },
    )
}

// ====================================================================== CALCULUS

private fun primes(k: Int) = when (k) { 1 -> "′"; 2 -> "″"; 3 -> "‴"; else -> "⁽$k⁾" }

@Composable
fun CalculusScreen(vm: AppViewModel) {
    TabbedTool(listOf("Derivative", "Integral", "Limit", "Taylor series", "Roots & extrema", "Sums & products"), "calculus") { tab ->
        when (tab) {
            0 -> Panel(
                vm, "calculus-derivative",
                listOf(
                    F("f", "f(x)", "x^3*sin(x)", text = true), F("v", "Differentiate with respect to", "x", text = true),
                    F("o", "Order (1 to 5)", "1"), F("at", "Evaluate at (optional)", "", optional = true),
                ),
                { v ->
                    val src = v.s("f"); if (src.isBlank()) throw BlankInput()
                    val vr = v.s("v").trim().ifEmpty { "x" }
                    val order = v.int("o"); if (order < 1 || order > 5) throw MathError("Order must be from 1 to 5")
                    var cur = parse(src)
                    val rows = ArrayList<Out>()
                    for (k in 1..order) {
                        cur = Sym.diff(cur, vr)
                        rows.add(Out("f${primes(k)}($vr)", Sym.show(cur), wide = true))
                    }
                    v.dn("at")?.let { p ->
                        val env = Env(mutableMapOf(vr to p), AngleMode.RAD)
                        rows.add(Out("Value at $vr = ${num(p)}", num(eval(cur, env)), true))
                    }
                    rows
                },
                summary = { v -> "d/d${v.s("v").ifBlank { "x" }} of ${v.s("f")}" },
                extra = { _, _ -> Hint("Exact symbolic rules (product, quotient, chain). Trig functions use radians.") },
            )
            1 -> IntegralTab(vm)
            2 -> LimitTab(vm)
            3 -> Panel(
                vm, "calculus-taylor",
                listOf(F("f", "f(x)", "exp(x)*cos(x)", text = true), F("v", "Variable", "x", text = true), F("a", "Expand around", "0"), F("n", "Highest power", "5")),
                { v ->
                    val src = v.s("f"); if (src.isBlank()) throw BlankInput()
                    val n = v.int("n"); if (n < 0 || n > 12) throw MathError("Highest power must be 0 to 12")
                    val vr = v.s("v").trim().ifEmpty { "x" }
                    listOf(Out("Taylor polynomial", Numeric.taylor(parse(src), vr, v.d("a"), n), wide = true))
                },
                summary = { v -> "Taylor of ${v.s("f")} around ${v.s("a")}" },
                extra = { _, _ -> Hint("Coefficients are f⁽ⁿ⁾(a)/n! worked out exactly, then shown to 8 digits. Radians.") },
            )
            4 -> Panel(
                vm, "calculus-roots",
                listOf(F("f", "f(x)", "x^3 - 3x", text = true), F("lo", "Search from x =", "-10"), F("hi", "to x =", "10")),
                { v ->
                    val src = v.s("f"); if (src.isBlank()) throw BlankInput()
                    val lo = v.d("lo"); val hi = v.d("hi")
                    if (lo >= hi) throw MathError("'From' must be smaller than 'to'")
                    val node = parse(src)
                    val f = Numeric.fn(node, "x", Env(angle = AngleMode.RAD))
                    val roots = Numeric.roots(f, lo, hi, 8000)
                    val rows = ArrayList<Out>()
                    rows.add(Out("Zeros (f = 0)", if (roots.isEmpty()) "none found" else roots.take(25).joinToString("\n") { "x = " + Fmt.num(it, 10) }, wide = true))
                    val ex = Numeric.extrema(node, "x", lo, hi)
                    rows.add(Out("Local maxima and minima", if (ex.isEmpty()) "none found" else ex.take(25).joinToString("\n") { (if (it.isMax) "max" else "min") + " at (" + Fmt.num(it.x, 8) + ", " + Fmt.num(it.y, 8) + ")" }, wide = true))
                    val y0 = f(0.0)
                    if (!y0.isNaN() && !y0.isInfinite() && 0.0 in lo..hi) rows.add(Out("y-intercept", "(0, " + Fmt.num(y0, 10) + ")"))
                    rows
                },
                summary = { v -> "Roots of ${v.s("f")}" },
                extra = { _, _ -> Hint("Numeric search between your limits. Widen the range to look further.") },
            )
            else -> Panel(
                vm, "calculus-sums",
                listOf(F("f", "Term f(n)", "1/n^2", text = true), F("a", "From n =", "1"), F("b", "To n =", "1000")),
                { v ->
                    val src = v.s("f"); if (src.isBlank()) throw BlankInput()
                    val a = v.int("a"); val b = v.int("b")
                    if (b < a) throw MathError("'To' must not be smaller than 'From'")
                    if (b - a > 200_000) throw MathError("Please keep it under 200,000 terms")
                    val node = parse(src)
                    val env = Env(angle = AngleMode.RAD)
                    var sum = 0.0; var prod = 1.0
                    for (n in a..b) { env.vars["n"] = n.toDouble(); val t = eval(node, env); sum += t; prod *= t }
                    listOf(Out("Sum  Σ f(n)", num(sum), true), Out("Product  Π f(n)", if (prod.isNaN() || prod.isInfinite()) "too large or undefined" else num(prod)), Out("Terms", (b - a + 1).toString()))
                },
                summary = { v -> "Σ ${v.s("f")} for n = ${v.s("a")}..${v.s("b")}" },
            )
        }
    }
}

@Composable
private fun IntegralTab(vm: AppViewModel) {
    Panel(
        vm, "calculus-integral",
        listOf(
            F("f", "f(x)", "x*sin(x)", text = true), F("mode", "", "0", opts = listOf("Indefinite (find F)", "Definite (a to b)")),
            F("a", "Lower limit a", "0"), F("b", "Upper limit b", "pi"),
        ),
        { v ->
            val src = v.s("f"); if (src.isBlank()) throw BlankInput()
            val node = parse(src)
            val rows = ArrayList<Out>()
            val anti = Sym.antiderivative(node, "x")
            if (v.i("mode") == 0) {
                if (anti == null) throw MathError("I couldn't find a closed form for this one. Use the Definite tab for a numeric value.")
                rows.add(Out("Antiderivative", Sym.show(anti) + " + C", wide = true))
            } else {
                val a = v.d("a"); val b = v.d("b")
                val value = Numeric.integrate(Numeric.fn(node, "x", Env(angle = AngleMode.RAD)), a, b)
                if (value.isNaN() || value.isInfinite()) throw MathError("The area doesn't settle to a finite number here")
                rows.add(Out("Definite integral", num(value), true))
                if (anti != null) rows.add(Out("Antiderivative F(x)", Sym.show(anti) + " + C", wide = true))
                rows.add(Out("Method", "Adaptive Gauss–Kronrod numeric integration"))
            }
            rows
        },
        summary = { v -> "∫ ${v.s("f")} dx" + if (v.i("mode") == 1) " from ${v.s("a")} to ${v.s("b")}" else "" },
        extra = { _, _ -> Hint("You can use inf and -inf as limits. Trig functions use radians.") },
    )
}

@Composable
private fun LimitTab(vm: AppViewModel) {
    Panel(
        vm, "calculus-limit",
        listOf(
            F("f", "f(x)", "sin(x)/x", text = true), F("a", "x approaches", "0", hint = "a number, inf or -inf"),
            F("d", "", "0", opts = listOf("Both sides", "From the left", "From the right")),
        ),
        { v ->
            val src = v.s("f"); if (src.isBlank()) throw BlankInput()
            val a = v.d("a")
            val dir = when (v.i("d")) { 1 -> -1; 2 -> 1; else -> 0 }
            val res = Numeric.limit(Numeric.fn(parse(src), "x", Env(angle = AngleMode.RAD)), a, dir)
            listOf(Out("Limit", res, true), Out("Method", "Numeric: the function is sampled close to the point and the trend is extrapolated"))
        },
        summary = { v -> "lim x→${v.s("a")} of ${v.s("f")}" },
    )
}

// ====================================================================== STATISTICS

@Composable
fun StatsScreen(vm: AppViewModel) {
    TabbedTool(listOf("Describe data", "Regression", "Binomial", "Poisson", "Normal", "Bayes", "Counting", "Expected value"), "stats") { tab ->
        when (tab) {
            0 -> DescribeTab(vm)
            1 -> RegressionTab(vm)
            2 -> Panel(
                vm, "stats-binomial",
                listOf(F("n", "Number of trials n", "10"), F("p", "Chance of success each time p (0 to 1)", "0.5"), F("k", "Successes k", "3")),
                { v ->
                    val n = v.int("n"); val k = v.int("k"); val p = v.d("p")
                    if (n < 0 || n > 100000) throw MathError("n must be from 0 to 100000")
                    if (p < 0 || p > 1) throw MathError("p must be between 0 and 1")
                    if (k < 0 || k > n) throw MathError("k must be from 0 to n")
                    val eq = Stats.binomPmf(n, k, p); val le = Stats.binomCdf(n, k, p); val lt = if (k > 0) Stats.binomCdf(n, k - 1, p) else 0.0
                    listOf(
                        Out("P(X = $k)", num(eq), true), Out("P(X ≤ $k)", num(le)), Out("P(X < $k)", num(lt)),
                        Out("P(X ≥ $k)", num(1 - lt)), Out("P(X > $k)", num(1 - le)),
                        Out("Mean", num(n * p)), Out("Variance", num(n * p * (1 - p))), Out("Standard deviation", num(sqrt(n * p * (1 - p)))),
                    )
                },
                summary = { v -> "Binomial n=${v.s("n")}, p=${v.s("p")}, k=${v.s("k")}" },
            )
            3 -> Panel(
                vm, "stats-poisson",
                listOf(F("l", "Average rate λ", "4"), F("k", "Events k", "2")),
                { v ->
                    val l = v.d("l"); val k = v.int("k")
                    if (l < 0) throw MathError("λ can't be negative")
                    if (k < 0 || k > 100000) throw MathError("k must be from 0 to 100000")
                    val le = Stats.poissonCdf(k, l); val lt = if (k > 0) Stats.poissonCdf(k - 1, l) else 0.0
                    listOf(Out("P(X = $k)", num(Stats.poissonPmf(k, l)), true), Out("P(X ≤ $k)", num(le)), Out("P(X ≥ $k)", num(1 - lt)), Out("P(X > $k)", num(1 - le)), Out("Mean and variance", num(l)))
                },
                summary = { v -> "Poisson λ=${v.s("l")}, k=${v.s("k")}" },
            )
            4 -> Panel(
                vm, "stats-normal",
                listOf(
                    F("mu", "Mean μ", "0"), F("sd", "Standard deviation σ", "1"), F("x", "Value x", "1.96"),
                    F("x2", "Second value (for a range, optional)", "", optional = true),
                    F("p", "Find x for this probability (optional)", "", optional = true, hint = "e.g. 0.975"),
                ),
                { v ->
                    val mu = v.d("mu"); val sd = v.pos("sd"); val x = v.d("x")
                    val rows = arrayListOf(
                        Out("P(X ≤ ${num(x)})", num(Stats.normCdf(x, mu, sd)), true), Out("P(X ≥ ${num(x)})", num(1 - Stats.normCdf(x, mu, sd))),
                        Out("z-score", num((x - mu) / sd)), Out("Density at x", num(Stats.normPdf(x, mu, sd))),
                    )
                    v.dn("x2")?.let { x2 ->
                        rows.add(Out("P(${num(min(x, x2))} ≤ X ≤ ${num(max(x, x2))})", num(abs(Stats.normCdf(x2, mu, sd) - Stats.normCdf(x, mu, sd)))))
                    }
                    v.dn("p")?.let { p -> rows.add(Out("x where P(X ≤ x) = ${num(p)}", num(Stats.normInv(p, mu, sd)))) }
                    rows
                },
                summary = { v -> "Normal μ=${v.s("mu")}, σ=${v.s("sd")}, x=${v.s("x")}" },
            )
            5 -> Panel(
                vm, "stats-bayes",
                listOf(
                    F("pa", "Prior: P(A), how common A is", "1", suffix = "%"),
                    F("pba", "P(B | A), chance of B when A is true", "99", suffix = "%"),
                    F("pbn", "P(B | not A), chance of B when A is false", "5", suffix = "%"),
                ),
                { v ->
                    val pa = v.d("pa") / 100; val pba = v.d("pba") / 100; val pbn = v.d("pbn") / 100
                    if (listOf(pa, pba, pbn).any { it < 0 || it > 1 }) throw MathError("Percentages must be between 0 and 100")
                    val pb = pba * pa + pbn * (1 - pa)
                    if (pb == 0.0) throw MathError("B can never happen with these numbers")
                    val post = pba * pa / pb
                    listOf(Out("P(A | B) after seeing B", Fmt.num(post * 100, 8) + "%", true), Out("P(B) overall", Fmt.num(pb * 100, 8) + "%"), Out("P(not A | B)", Fmt.num((1 - post) * 100, 8) + "%"))
                },
                summary = { v -> "Bayes prior ${v.s("pa")}%" },
                extra = { _, _ -> Hint("Example: a test that is 99% sensitive with a 5% false-alarm rate, for something that affects 1% of people. A positive result means only about 17% chance. That surprises many people.") },
            )
            6 -> Panel(
                vm, "stats-counting",
                listOf(F("n", "Items n", "10"), F("r", "Chosen r", "3")),
                { v ->
                    val n = v.d("n"); val r = v.d("r")
                    listOf(
                        Out("Combinations C(n, r)", num(ncr(n, r)), true), Out("Permutations P(n, r)", num(npr(n, r))),
                        Out("n factorial", num(com.cartoniq.magnus.engine.factorial(n))), Out("Arrangements with repeats  nʳ", num(n.pow(r))),
                        Out("Combinations with repeats", num(ncr(n + r - 1, r))),
                    )
                },
                summary = { v -> "Counting n=${v.s("n")}, r=${v.s("r")}" },
            )
            else -> Panel(
                vm, "stats-expected",
                listOf(F("x", "Values (separated by commas)", "1, 2, 3, 4, 5, 6", text = true), F("p", "Probabilities (same order)", "1/6, 1/6, 1/6, 1/6, 1/6, 1/6", text = true)),
                { v ->
                    val xs = Stats.parseList(v.s("x").ifBlank { throw BlankInput() }); val ps = Stats.parseList(v.s("p").ifBlank { throw BlankInput() })
                    if (xs.size != ps.size) throw MathError("${xs.size} values but ${ps.size} probabilities")
                    if (ps.any { it < 0 }) throw MathError("Probabilities can't be negative")
                    val total = ps.sum()
                    if (abs(total - 1) > 1e-9) throw MathError("Probabilities add up to ${num(total)}, not 1")
                    val e = xs.indices.sumOf { xs[it] * ps[it] }
                    val varr = xs.indices.sumOf { (xs[it] - e).pow(2) * ps[it] }
                    listOf(Out("Expected value E[X]", num(e), true), Out("Variance", num(varr)), Out("Standard deviation", num(sqrt(varr))))
                },
                summary = { v -> "Expected value of ${v.s("x")}" },
            )
        }
    }
}

@Composable
private fun DescribeTab(vm: AppViewModel) {
    Panel(
        vm, "stats-describe",
        listOf(F("data", "Your numbers (commas, spaces or new lines)", "12, 15, 11, 18, 20, 15, 22, 9, 15, 30", text = true, lines = 4)),
        { v ->
            val xs = Stats.parseList(v.s("data").ifBlank { throw BlankInput() })
            val d = Stats.describe(xs)
            val rows = arrayListOf(
                Out("Mean", num(d.mean), true), Out("Count", d.n.toString()), Out("Sum", num(d.sum)), Out("Median", num(d.median)),
                Out("Mode", if (d.modes.isEmpty()) "no repeated value" else d.modes.joinToString(", ") { num(it) } + "  (×${d.modeCount})"),
                Out("Minimum", num(d.min)), Out("Maximum", num(d.max)), Out("Range", num(d.range)),
                Out("Lower quartile Q1", num(d.q1)), Out("Upper quartile Q3", num(d.q3)), Out("Interquartile range", num(d.iqr)),
                Out("Variance (population)", num(d.varPop)), Out("Std deviation (population)", num(d.sdPop)),
            )
            if (d.n > 1) {
                rows.add(Out("Variance (sample)", num(d.varSample))); rows.add(Out("Std deviation (sample)", num(d.sdSample))); rows.add(Out("Standard error of the mean", num(d.sem)))
            }
            if (!d.skew.isNaN()) { rows.add(Out("Skewness", num(d.skew))); rows.add(Out("Excess kurtosis", num(d.excessKurtosis))) }
            d.gmean?.let { rows.add(Out("Geometric mean", num(it))) }
            d.hmean?.let { rows.add(Out("Harmonic mean", num(it))) }
            rows.add(Out("Outliers (1.5 × IQR rule)", if (d.outliers.isEmpty()) "none" else d.outliers.joinToString(", ") { num(it) }))
            rows
        },
        summary = { v -> "Statistics of ${v.s("data").replace("\n", " ").take(60)}" },
        extra = { _, v ->
            val xs = try { Stats.parseList(v.s("data")) } catch (e: MathError) { null }
            if (xs != null && xs.size >= 2) {
                val bins = min(12, max(4, ceil(sqrt(xs.size.toDouble())).toInt()))
                val (starts, counts) = Stats.histogram(xs, bins)
                Histogram(counts)
                Hint("Histogram: ${counts.size} equal bins from ${num(starts.first())} to ${num(xs.max())}.")
            }
            Hint("Quartiles use linear interpolation (the same as Excel's QUARTILE.INC).")
        },
    )
}

@Composable
private fun Histogram(counts: IntArray) {
    val c = LocalMC.current
    val top = max(1, counts.max())
    Canvas(Modifier.fillMaxWidth().height(140.dp).background(c.surface, RoundedCornerShape(18.dp)).padding(12.dp)) {
        val bw = size.width / counts.size
        counts.forEachIndexed { i, n ->
            val h = size.height * n / top
            drawRoundRect(c.primary, Offset(i * bw + bw * 0.08f, size.height - h), Size(bw * 0.84f, h), CornerRadius(8f, 8f))
        }
    }
}

@Composable
private fun RegressionTab(vm: AppViewModel) {
    val c = LocalMC.current
    Panel(
        vm, "stats-regression",
        listOf(
            F("x", "X values", "1, 2, 3, 4, 5, 6", text = true), F("y", "Y values", "2.1, 3.9, 6.2, 7.8, 10.1, 12.2", text = true),
            F("px", "Predict y for x = (optional)", "", optional = true),
        ),
        { v ->
            val xs = Stats.parseList(v.s("x").ifBlank { throw BlankInput() }); val ys = Stats.parseList(v.s("y").ifBlank { throw BlankInput() })
            val r = Stats.regression(xs, ys)
            val sign = if (r.intercept < 0) "−" else "+"
            val rows = arrayListOf(
                Out("Best-fit line", "y = ${num(r.slope)}·x $sign ${num(abs(r.intercept))}", true),
                Out("Slope", num(r.slope)), Out("Intercept", num(r.intercept)),
                Out("Correlation r", num(r.r)), Out("R²", num(r.r2)), Out("Points", r.n.toString()),
            )
            v.dn("px")?.let { rows.add(Out("Predicted y at x = ${num(it)}", num(r.intercept + r.slope * it))) }
            rows
        },
        summary = { v -> "Regression of ${v.s("y").take(30)} on ${v.s("x").take(30)}" },
        extra = { _, v ->
            val pts = try {
                val xs = Stats.parseList(v.s("x")); val ys = Stats.parseList(v.s("y"))
                if (xs.size == ys.size && xs.size >= 2) Pair(xs, ys) else null
            } catch (e: MathError) { null }
            if (pts != null) {
                val (xs, ys) = pts
                val reg = try { Stats.regression(xs, ys) } catch (e: MathError) { null }
                Canvas(Modifier.fillMaxWidth().height(180.dp).background(c.surface, RoundedCornerShape(18.dp)).padding(14.dp)) {
                    val x0 = xs.min(); val x1 = xs.max(); val y0 = min(ys.min(), reg?.let { it.intercept + it.slope * x0 } ?: ys.min()); val y1 = max(ys.max(), reg?.let { it.intercept + it.slope * x1 } ?: ys.max())
                    val sx = if (x1 == x0) 1.0 else (x1 - x0); val sy = if (y1 == y0) 1.0 else (y1 - y0)
                    fun px(x: Double) = ((x - x0) / sx * size.width).toFloat()
                    fun py(y: Double) = (size.height - (y - y0) / sy * size.height).toFloat()
                    if (reg != null) drawLine(c.muted, Offset(px(x0), py(reg.intercept + reg.slope * x0)), Offset(px(x1), py(reg.intercept + reg.slope * x1)), 4f)
                    for (i in xs.indices) drawCircle(c.primary, 9f, Offset(px(xs[i]), py(ys[i])))
                }
                Hint("Dots are your points, the grey line is the best fit.")
            }
        },
    )
}
