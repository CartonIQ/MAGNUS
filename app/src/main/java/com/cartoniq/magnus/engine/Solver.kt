package com.cartoniq.magnus.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

class SolveResult(val title: String, val steps: List<String>, val answer: String)

object PolyRoots {
    /** All complex roots of a polynomial (coefficients low→high) via Durand–Kerner. */
    fun all(coef: DoubleArray): List<Cx> {
        var n = coef.size - 1
        while (n > 0 && abs(coef[n]) < 1e-14) n--
        if (n < 1) return emptyList()
        val c = DoubleArray(n + 1) { coef[it] / coef[n] }
        val r = Array(n) { k ->
            var z = Cx(1.0, 0.0)
            val seed = Cx(0.4, 0.9)
            repeat(k + 1) { z = z * seed }
            z
        }
        fun p(z: Cx): Cx {
            var acc = Cx(c[n], 0.0)
            for (i in n - 1 downTo 0) acc = acc * z + Cx(c[i], 0.0)
            return acc
        }
        for (iter in 0 until 800) {
            var delta = 0.0
            for (i in 0 until n) {
                var den = Cx(1.0, 0.0)
                for (j in 0 until n) if (j != i) den = den * (r[i] - r[j])
                if (den.abs() == 0.0) den = Cx(1e-12, 0.0)
                val step = p(r[i]) / den
                r[i] = r[i] - step
                delta = max(delta, step.abs())
            }
            if (delta < 1e-15) break
        }
        // polish real roots with Newton
        val out = ArrayList<Cx>()
        for (z in r) {
            if (abs(z.im) < 1e-7 * max(1.0, abs(z.re))) {
                var x = z.re
                for (k in 0 until 6) {
                    var f = c[n]; var d = 0.0
                    for (i in n - 1 downTo 0) { d = d * x + f; f = f * x + c[i] }
                    if (d == 0.0) break
                    val nx = x - f / d
                    if (nx.isNaN()) break
                    x = nx
                }
                out.add(Cx(x, 0.0))
            } else out.add(z)
        }
        return out.sortedWith(compareBy({ -it.re }, { -it.im }))
    }
}

object Solver {
    private val NATURAL_PREFIX = Regex("""^(?:what is|what's|calculate|find|compute)\s+""", RegexOption.IGNORE_CASE)
    private val DISCOUNT = Regex("""^([0-9]*\.?[0-9]+)\s*%\s*(?:off|discount on)\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val ADD_PERCENT = Regex("""^(.+?)\s*([+-])\s*([0-9]*\.?[0-9]+)\s*%$""")
    private val WHAT_PERCENT = Regex("""^([0-9]*\.?[0-9]+)\s+is\s+what\s+(?:percent|%)\s+of\s+([0-9]*\.?[0-9]+)$""", RegexOption.IGNORE_CASE)
    private val PERCENT_OF = Regex("""^([0-9]*\.?[0-9]+)\s*%\s*of\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val EQ = Regex("""(?<![<>!])=(?!=)""")

    fun solve(input: String, angle: AngleMode = AngleMode.RAD): SolveResult {
        val text = input.trim()
        if (text.isEmpty()) throw MathError("Type an expression or an equation")
        // "10% of 200" in plain words
        // everyday percentage questions
        val plain = NATURAL_PREFIX.replace(text, "").trim()
        DISCOUNT.find(plain)?.let { return evaluateExpr("(${it.groupValues[2]})*(1-${it.groupValues[1]}/100)", angle) }
        ADD_PERCENT.find(plain)?.let { return evaluateExpr("(${it.groupValues[1]})*(1${it.groupValues[2]}${it.groupValues[3]}/100)", angle) }
        WHAT_PERCENT.find(plain)?.let { return evaluateExpr("(${it.groupValues[1]})/(${it.groupValues[2]})*100", angle) }
        PERCENT_OF.find(plain)?.let { return evaluateExpr("(${it.groupValues[1]}/100)*(${it.groupValues[2]})", angle) }
        PERCENT_OF.find(text)?.let { return evaluateExpr("(${it.groupValues[1]}/100)*(${it.groupValues[2]})", angle) }
        val parts = text.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) throw MathError("Type an expression or an equation")
        if (parts.size > 1) return linearSystem(parts, angle)
        val p = parts[0]
        val sides = p.split(EQ)
        if (sides.size == 1) return evaluateExpr(p, angle)
        if (sides.size != 2) throw MathError("Use a single '=' in an equation")
        return oneEquation(sides[0], sides[1], angle)
    }

    private fun evaluateExpr(s: String, angle: AngleMode): SolveResult {
        val node = parse(s)
        val vars = freeVars(node)
        if (vars.isNotEmpty()) {
            val simp = Sym.simplify(node)
            return SolveResult(
                "Simplify", listOf("Expression has the unknown(s): ${vars.joinToString(", ")}", "Tidied form: ${Sym.show(simp)}"),
                Sym.show(simp),
            )
        }
        val v = eval(node, Env(angle = angle))
        if (v.isNaN()) throw MathError("Undefined")
        val steps = mutableListOf("Evaluate ${Sym.show(node)}")
        Fmt.frac(v)?.let { steps.add("As a fraction: $it") }
        return SolveResult("Evaluate", steps, Fmt.num(v))
    }

    private fun oneEquation(l: String, r: String, angle: AngleMode): SolveResult {
        val ln = parse(l); val rn = parse(r)
        val node = Bin('-', ln, rn)
        val vars = freeVars(node).filter { it != "ans" }
        if (vars.isEmpty()) {
            val d = eval(node, Env(angle = angle))
            return SolveResult("Check", listOf("Left side − right side = ${Fmt.num(d)}"), if (abs(d) < 1e-9) "True" else "False")
        }
        if (vars.size > 1) throw MathError("One equation can't pin down ${vars.size} unknowns (${vars.joinToString(", ")}). Add more equations separated by ';'.")
        val v = vars[0]
        val steps = mutableListOf<String>()
        steps.add("Solve ${Sym.show(ln)} = ${Sym.show(rn)} for $v")
        val poly = Sym.toPoly(Sym.simplify(node), v)
        if (poly != null) {
            var deg = poly.size - 1
            while (deg > 0 && abs(poly[deg]) < 1e-12) deg--
            if (deg == 0) {
                return if (abs(poly[0]) < 1e-12) SolveResult("Identity", steps + "Both sides are always equal", "Every value of $v works")
                else SolveResult("No solution", steps + "Simplifies to ${Fmt.plain(poly[0])} = 0", "No solution")
            }
            val c = poly.copyOf(deg + 1)
            when (deg) {
                1 -> {
                    val a = c[1]; val b = c[0]
                    steps.add("Collect terms: ${Fmt.plain(a)}$v + ${Fmt.plain(b)} = 0")
                    steps.add("$v = ${Fmt.plain(-b)} / ${Fmt.plain(a)}")
                    val x = -b / a
                    return SolveResult("Linear equation", steps, "$v = ${Fmt.num(x)}" + (Fmt.frac(x)?.let { "  ($it)" } ?: ""))
                }
                2 -> {
                    val a = c[2]; val b = c[1]; val cc = c[0]
                    steps.add("Standard form: ${Fmt.plain(a)}$v² + ${Fmt.plain(b)}$v + ${Fmt.plain(cc)} = 0")
                    val disc = b * b - 4 * a * cc
                    steps.add("Discriminant Δ = b² − 4ac = ${Fmt.plain(disc)}")
                    return when {
                        abs(disc) < 1e-12 -> {
                            val x = -b / (2 * a)
                            steps.add("Δ = 0, one repeated root: $v = −b / 2a")
                            SolveResult("Quadratic equation", steps, "$v = ${Fmt.num(x)}")
                        }
                        disc > 0 -> {
                            val s = sqrt(disc)
                            val x1 = (-b + s) / (2 * a); val x2 = (-b - s) / (2 * a)
                            steps.add("Δ > 0, two real roots: $v = (−b ± √Δ) / 2a")
                            SolveResult("Quadratic equation", steps, "$v = ${Fmt.num(x1)}  or  $v = ${Fmt.num(x2)}")
                        }
                        else -> {
                            val re = -b / (2 * a); val im = sqrt(-disc) / (2 * abs(a))
                            steps.add("Δ < 0, two complex roots: $v = (−b ± i√|Δ|) / 2a")
                            SolveResult("Quadratic equation", steps, "$v = ${Fmt.cx(re, im)}  or  $v = ${Fmt.cx(re, -im)}")
                        }
                    }
                }
                else -> {
                    steps.add("Degree $deg polynomial: solved numerically (Durand–Kerner, polished with Newton)")
                    val rs = PolyRoots.all(c)
                    val reals = rs.filter { it.im == 0.0 }
                    val cplx = rs.filter { it.im != 0.0 }
                    steps.add("Found ${reals.size} real and ${cplx.size} complex root(s)")
                    val ans = rs.joinToString("\n") { "$v = ${Fmt.cx(it.re, it.im)}" }
                    return SolveResult("Polynomial equation", steps, ans)
                }
            }
        }
        // Not a polynomial: numeric scan for real roots
        steps.add("Not a polynomial, so MAGNUS scans for real roots between −100 and 100 (numeric)")
        val env = Env(angle = angle)
        val f = Numeric.fn(node, v, env)
        val rs = Numeric.roots(f, -100.0, 100.0, 20000)
        if (rs.isEmpty()) return SolveResult("No real roots found", steps, "No real solution found in [−100, 100]")
        steps.add("Each root is refined to about 12 digits")
        val near = rs.sortedBy { abs(it) }.take(10).sorted()
        if (rs.size > near.size) steps.add("Found ${rs.size} solutions in that range. Showing the ${near.size} closest to 0")
        return SolveResult("Numeric solution", steps, near.joinToString("\n") { "$v ≈ ${Fmt.num(it, 10)}" })
    }

    private fun linearSystem(eqs: List<String>, angle: AngleMode): SolveResult {
        val nodes = eqs.map {
            val s = it.split(EQ)
            if (s.size != 2) throw MathError("Each equation needs one '=' (got \"$it\")")
            Bin('-', parse(s[0]), parse(s[1])) as Node
        }
        val vars = nodes.flatMap { freeVars(it) }.filter { it != "ans" }.distinct().sorted()
        if (vars.size != nodes.size) throw MathError("${nodes.size} equations but ${vars.size} unknown${if (vars.size == 1) "" else "s"} (${vars.joinToString(", ")}). They must match.")
        val n = vars.size
        val env = Env(angle = angle)
        fun f(i: Int, x: DoubleArray): Double {
            for (k in 0 until n) env.vars[vars[k]] = x[k]
            return eval(nodes[i], env)
        }
        val zero = DoubleArray(n)
        val m = Array(n) { DoubleArray(n + 1) }
        for (i in 0 until n) {
            val c0 = f(i, zero)
            for (j in 0 until n) {
                val e = DoubleArray(n); e[j] = 1.0
                m[i][j] = f(i, e) - c0
            }
            m[i][n] = -c0
            val probe = DoubleArray(n) { 0.37 + 0.91 * it }
            var lin = c0
            for (j in 0 until n) lin += m[i][j] * probe[j]
            if (abs(f(i, probe) - lin) > 1e-8 * max(1.0, abs(lin))) {
                throw MathError("Offline system solving supports linear equations only. Try Ask AI for nonlinear systems.")
            }
        }
        val x = MatrixOps.solveAugmented(m) ?: throw MathError("No single solution (the equations are dependent or inconsistent)")
        val steps = mutableListOf("Unknowns: ${vars.joinToString(", ")}", "Built the coefficient matrix and solved it by Gaussian elimination with pivoting")
        val ans = vars.indices.joinToString("\n") { "${vars[it]} = ${Fmt.num(x[it])}" + (Fmt.frac(x[it])?.let { s -> "  ($s)" } ?: "") }
        return SolveResult("Linear system", steps, ans)
    }
}
