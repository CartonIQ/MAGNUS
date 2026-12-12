package com.cartoniq.magnus.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

typealias F1 = (Double) -> Double

object Numeric {
    /** Wraps an expression in variable [v] as a function; errors become NaN. */
    fun fn(node: Node, v: String, env: Env = Env()): F1 = { x ->
        env.vars[v] = x
        try { eval(node, env) } catch (e: MathError) { Double.NaN }
    }

    private val XGK = doubleArrayOf(
        0.991455371120812639206854697526329, 0.949107912342758524526189684047851,
        0.864864423359769072789712788640926, 0.741531185599394439863864773280788,
        0.586087235467691130294144838258730, 0.405845151377397166906606412076961,
        0.207784955007898467600689403773245, 0.0,
    )
    private val WGK = doubleArrayOf(
        0.022935322010529224963732008058970, 0.063092092629978553290700663189204,
        0.104790010322250183839876322541518, 0.140653259715525918745189590510238,
        0.169004726639267902826583426598550, 0.190350578064785409913256402421014,
        0.204432940075298892414161999234649, 0.209482141084727828012999174891714,
    )
    private val WG = doubleArrayOf(
        0.129484966168869693270611432679082, 0.279705391489276667901467771423780,
        0.381830050505118944950369775488975, 0.417959183673469387755102040816327,
    )

    private fun gk15(f: F1, a: Double, b: Double): Pair<Double, Double> {
        val c = (a + b) / 2; val h = (b - a) / 2
        val fc = f(c)
        var rk = fc * WGK[7]
        var rg = fc * WG[3]
        for (j in 0 until 7) {
            val dx = h * XGK[j]
            val s = f(c - dx) + f(c + dx)
            rk += WGK[j] * s
            if (j % 2 == 1) rg += WG[(j - 1) / 2] * s
        }
        return Pair(rk * h, abs(rk - rg) * abs(h))
    }

    private fun adapt(f: F1, a: Double, b: Double, tol: Double, depth: Int): Double {
        val (k, e) = gk15(f, a, b)
        if (k.isNaN() || k.isInfinite()) throw MathError("The function isn't defined on the whole interval")
        if (e <= tol || depth >= 45) return k
        val m = (a + b) / 2
        return adapt(f, a, m, tol / 2, depth + 1) + adapt(f, m, b, tol / 2, depth + 1)
    }

    fun integrate(f: F1, a: Double, b: Double): Double {
        if (a == b) return 0.0
        if (a > b) return -integrate(f, b, a)
        val ia = a.isInfinite(); val ib = b.isInfinite()
        val g: F1; val lo: Double; val hi: Double
        when {
            ia && ib -> { g = { t -> val d = 1 - t * t; f(t / d) * (1 + t * t) / (d * d) }; lo = -1.0; hi = 1.0 }
            ib -> { g = { t -> val d = 1 - t; f(a + t / d) / (d * d) }; lo = 0.0; hi = 1.0 }
            ia -> { g = { t -> val d = 1 - t; f(b - t / d) / (d * d) }; lo = 0.0; hi = 1.0 }
            else -> { g = f; lo = a; hi = b }
        }
        val parts = 8
        var total = 0.0
        for (i in 0 until parts) {
            val x0 = lo + (hi - lo) * i / parts
            val x1 = lo + (hi - lo) * (i + 1) / parts
            total += adapt(g, x0, x1, 1e-11 * max(1.0, abs(total)) / parts, 0)
        }
        return total
    }

    class LimitResult(val value: Double?, val text: String)

    private fun clean(x: Double): Double {
        val snap = round(x * 1e3) / 1e3
        if (abs(x - snap) < 1e-7 * max(1.0, abs(x))) return snap
        return java.math.BigDecimal(x).round(java.math.MathContext(9)).toDouble()
    }

    private fun side(f: F1, a: Double, dir: Int): LimitResult {
        // dir = +1 from the right, -1 from the left. a may be ±infinity.
        val xs = if (a.isInfinite()) {
            val sgn = if (a > 0) 1.0 else -1.0
            doubleArrayOf(sgn * 1e4, sgn * 1e6, sgn * 1e8)
        } else doubleArrayOf(a + dir * 1e-2, a + dir * 1e-3, a + dir * 1e-4)
        val y = DoubleArray(3) { f(xs[it]) }
        if (y.any { it.isNaN() }) return LimitResult(null, "undefined")
        val growing = abs(y[2]) > 1e3 && abs(y[2]) > 4 * abs(y[1]) && abs(y[1]) > 4 * abs(y[0]) * 0.5
        if (growing || y.any { it.isInfinite() }) {
            val sgn = if (y[2] > 0) 1.0 else -1.0
            return LimitResult(sgn * Double.POSITIVE_INFINITY, if (sgn > 0) "∞" else "-∞")
        }
        val d1 = abs(y[1] - y[0]); val d2 = abs(y[2] - y[1])
        val monotone = abs(y[2]) > abs(y[1]) && abs(y[1]) > abs(y[0]) && y[0] * y[2] > 0
        if (monotone && abs(y[2]) > 5 && d2 > 0.3 * d1) {
            val sgn = if (y[2] > 0) 1.0 else -1.0
            return LimitResult(sgn * Double.POSITIVE_INFINITY, if (sgn > 0) "∞" else "-∞")
        }
        val dd = y[2] - y[1]
        val r = if (dd == 0.0) 0.0 else (y[1] - y[0]) / dd
        val rho = when { r in 8.0..12.0 -> 10.0; r in 80.0..120.0 -> 100.0; r in 800.0..1200.0 -> 1000.0; else -> 0.0 }
        val est = if (rho > 0) y[2] - (y[1] - y[2]) / (rho - 1) else y[2]
        val stable = abs(y[2] - y[1]) <= 1e-3 * max(1.0, abs(y[2])) + abs(y[2] - est)
        if (!stable) return LimitResult(null, "does not settle")
        val c = clean(est)
        return LimitResult(c, Fmt.num(c, 10))
    }

    fun limit(f: F1, a: Double, dir: Int): String {
        if (a.isInfinite()) {
            val r = side(f, a, 0)
            return if (r.value == null) "Limit ${r.text}" else r.text
        }
        return when (dir) {
            1 -> side(f, a, 1).let { if (it.value == null) "Right-hand limit ${it.text}" else it.text }
            -1 -> side(f, a, -1).let { if (it.value == null) "Left-hand limit ${it.text}" else it.text }
            else -> {
                val l = side(f, a, -1); val r = side(f, a, 1)
                when {
                    l.value != null && r.value != null && (l.value == r.value || abs(l.value - r.value) <= 1e-6 * max(1.0, abs(l.value))) -> l.text
                    l.value != null && r.value != null -> "Does not exist (left → ${l.text}, right → ${r.text})"
                    l.value == null && r.value != null -> "Only the right side exists: ${r.text}"
                    l.value != null && r.value == null -> "Only the left side exists: ${l.text}"
                    else -> "Does not exist"
                }
            }
        }
    }

    fun roots(f: F1, lo: Double, hi: Double, samples: Int = 4000): List<Double> {
        val xs = DoubleArray(samples + 1) { lo + (hi - lo) * it / samples }
        val ys = DoubleArray(samples + 1) { f(xs[it]) }
        val found = ArrayList<Double>()
        fun add(r: Double) { if (found.none { abs(it - r) < 1e-7 * max(1.0, abs(r)) }) found.add(r) }
        for (i in 0 until samples) {
            val y0 = ys[i]; val y1 = ys[i + 1]
            if (y0.isNaN() || y1.isNaN()) continue
            if (y0 == 0.0) { add(xs[i]); continue }
            if (y0 * y1 < 0) {
                var a = xs[i]; var b = xs[i + 1]; var fa = y0
                for (k in 0 until 200) {
                    val m = (a + b) / 2; val fm = f(m)
                    if (fm.isNaN()) break
                    if (fm == 0.0) { a = m; b = m; break }
                    if (fa * fm < 0) b = m else { a = m; fa = fm }
                    if (abs(b - a) < 1e-14 * max(1.0, abs(a))) break
                }
                val r = (a + b) / 2
                if (abs(f(r)) < 1e-6) add(r)
            }
        }
        if (ys[samples] == 0.0) add(xs[samples])
        for (i in 1 until samples) {
            val y = ys[i]
            if (y.isNaN() || ys[i - 1].isNaN() || ys[i + 1].isNaN()) continue
            if (abs(y) < abs(ys[i - 1]) && abs(y) <= abs(ys[i + 1]) && ys[i - 1] * ys[i + 1] > 0) {
                var a = xs[i - 1]; var b = xs[i + 1]
                for (k in 0 until 120) {
                    val m1 = a + (b - a) / 3; val m2 = b - (b - a) / 3
                    if (abs(f(m1)) < abs(f(m2))) b = m2 else a = m1
                }
                val r = (a + b) / 2
                if (abs(f(r)) < 1e-10) add(r)
            }
        }
        return found.sorted()
    }

    fun derivNumeric(f: F1): F1 = { x ->
        val h = 1e-5 * max(1.0, abs(x))
        (-f(x + 2 * h) + 8 * f(x + h) - 8 * f(x - h) + f(x - 2 * h)) / (12 * h)
    }

    class Extremum(val x: Double, val y: Double, val isMax: Boolean)

    fun extrema(node: Node, v: String, lo: Double, hi: Double): List<Extremum> {
        val f = fn(node, v)
        val df: F1 = try { fn(Sym.diff(node, v), v) } catch (e: MathError) { derivNumeric(f) }
        val rs = roots(df, lo, hi, 3000)
        val out = ArrayList<Extremum>()
        for (r in rs) {
            val h = 1e-4 * max(1.0, abs(r))
            val l = df(r - h); val rr = df(r + h)
            if (l.isNaN() || rr.isNaN()) continue
            if (l > 0 && rr < 0) out.add(Extremum(r, f(r), true))
            else if (l < 0 && rr > 0) out.add(Extremum(r, f(r), false))
        }
        return out
    }

    fun taylor(node: Node, v: String, center: Double, order: Int): String {
        var d: Node = node
        val env = Env()
        val sb = StringBuilder()
        var fact = 1.0
        for (k in 0..order) {
            if (k > 0) { d = Sym.diff(d, v); fact *= k }
            env.vars[v] = center
            val c = eval(d, env) / fact
            if (c.isNaN() || c.isInfinite()) throw MathError("Not defined at x = ${Fmt.plain(center)}")
            if (abs(c) < 1e-12) continue
            val cs = Fmt.num(abs(c), 8)
            val base = if (center == 0.0) v else "($v - ${Fmt.plain(center)})"
            val pow = when (k) { 0 -> ""; 1 -> base; else -> "$base^$k" }
            val term = when {
                k == 0 -> cs
                abs(abs(c) - 1) < 1e-12 -> pow
                else -> "$cs·$pow"
            }
            if (sb.isEmpty()) sb.append(if (c < 0) "-$term" else term)
            else sb.append(if (c < 0) " - $term" else " + $term")
        }
        return if (sb.isEmpty()) "0" else sb.toString()
    }

    fun minMax(a: Double, b: Double) = min(a, b) to max(a, b)
}
