package com.cartoniq.magnus.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

class Desc(
    val n: Int, val sum: Double, val mean: Double, val median: Double, val modes: List<Double>, val modeCount: Int,
    val min: Double, val max: Double, val range: Double,
    val q1: Double, val q3: Double, val iqr: Double,
    val varPop: Double, val varSample: Double, val sdPop: Double, val sdSample: Double,
    val skew: Double, val excessKurtosis: Double, val gmean: Double?, val hmean: Double?,
    val sem: Double, val outliers: List<Double>,
)

class Regression(val n: Int, val slope: Double, val intercept: Double, val r: Double, val r2: Double)

object Stats {
    /** Parse numbers separated by commas, spaces, semicolons or new lines. Each item may be an expression. */
    fun parseList(s: String): DoubleArray {
        val items = s.split(',', ';', '\n', '\t', ' ').map { it.trim() }.filter { it.isNotEmpty() }
        if (items.isEmpty()) throw MathError("Enter some numbers first")
        return DoubleArray(items.size) {
            try { evaluate(items[it]) } catch (e: MathError) { throw MathError("'${items[it]}' isn't a number") }
        }
    }

    /** Linear-interpolation percentile (same as Excel PERCENTILE.INC). */
    fun percentile(sorted: DoubleArray, p: Double): Double {
        if (sorted.size == 1) return sorted[0]
        val pos = p * (sorted.size - 1)
        val lo = floor(pos).toInt()
        val hi = minOf(lo + 1, sorted.size - 1)
        return sorted[lo] + (pos - lo) * (sorted[hi] - sorted[lo])
    }

    fun describe(xs: DoubleArray): Desc {
        val n = xs.size
        val s = xs.sorted().toDoubleArray()
        val sum = xs.sum()
        val mean = sum / n
        val median = percentile(s, 0.5)
        val counts = s.toList().groupingBy { it }.eachCount()
        val mc = counts.values.max()
        val modes = if (mc == 1) emptyList() else counts.filter { it.value == mc }.keys.sorted()
        val ss = xs.sumOf { (it - mean).pow(2) }
        val varPop = ss / n
        val varS = if (n > 1) ss / (n - 1) else Double.NaN
        val sdPop = sqrt(varPop)
        val q1 = percentile(s, 0.25); val q3 = percentile(s, 0.75)
        val iqr = q3 - q1
        val skew = if (sdPop > 0) xs.sumOf { ((it - mean) / sdPop).pow(3) } / n else Double.NaN
        val kurt = if (sdPop > 0) xs.sumOf { ((it - mean) / sdPop).pow(4) } / n - 3 else Double.NaN
        val gm = if (xs.all { it > 0 }) exp(xs.sumOf { ln(it) } / n) else null
        val hm = if (xs.all { it > 0 }) n / xs.sumOf { 1 / it } else null
        val sdS = sqrt(varS)
        val lo = q1 - 1.5 * iqr; val hi = q3 + 1.5 * iqr
        return Desc(
            n, sum, mean, median, modes, if (mc == 1) 0 else mc, s.first(), s.last(), s.last() - s.first(),
            q1, q3, iqr, varPop, varS, sdPop, sdS, skew, kurt, gm, hm, sdS / sqrt(n.toDouble()),
            s.filter { it < lo || it > hi },
        )
    }

    fun regression(x: DoubleArray, y: DoubleArray): Regression {
        if (x.size != y.size) throw MathError("X has ${x.size} values but Y has ${y.size}")
        val n = x.size
        if (n < 2) throw MathError("Need at least 2 points")
        val mx = x.average(); val my = y.average()
        var sxx = 0.0; var syy = 0.0; var sxy = 0.0
        for (i in 0 until n) { sxx += (x[i] - mx).pow(2); syy += (y[i] - my).pow(2); sxy += (x[i] - mx) * (y[i] - my) }
        if (sxx == 0.0) throw MathError("All X values are the same, so no line can be fitted")
        val b = sxy / sxx
        val r = if (syy == 0.0) Double.NaN else sxy / sqrt(sxx * syy)
        return Regression(n, b, my - b * mx, r, r * r)
    }

    // ---- distributions ----
    fun erf(x: Double): Double {
        if (x.isNaN()) return x
        val a = abs(x)
        if (a >= 3.0) { val e = erfcPos(a); return if (x > 0) 1 - e else e - 1 }
        var sum = 0.0; var term = a; var n = 0
        while (n < 200) {
            sum += term / (2 * n + 1)
            n++
            term *= -a * a / n
            if (abs(term) < 1e-18) break
        }
        val v = 2 / sqrt(PI) * sum
        return if (x < 0) -v else v
    }

    private fun erfcPos(x: Double): Double {
        var t = x
        for (k in 80 downTo 1) t = x + (k / 2.0) / t
        return exp(-x * x) / (sqrt(PI) * t)
    }

    fun erfc(x: Double): Double = if (x >= 3.0) erfcPos(x) else 1 - erf(x)

    fun normPdf(x: Double, mu: Double = 0.0, sd: Double = 1.0): Double {
        val z = (x - mu) / sd
        return exp(-0.5 * z * z) / (sd * sqrt(2 * PI))
    }

    fun normCdf(x: Double, mu: Double = 0.0, sd: Double = 1.0): Double = 0.5 * erfc(-(x - mu) / (sd * sqrt(2.0)))

    fun normInv(p: Double, mu: Double = 0.0, sd: Double = 1.0): Double {
        if (p <= 0.0 || p >= 1.0) throw MathError("Probability must be between 0 and 1 (not including 0 and 1)")
        val a = doubleArrayOf(-3.969683028665376e+01, 2.209460984245205e+02, -2.759285104469687e+02, 1.383577518672690e+02, -3.066479806614716e+01, 2.506628277459239e+00)
        val b = doubleArrayOf(-5.447609879822406e+01, 1.615858368580409e+02, -1.556989798598866e+02, 6.680131188771972e+01, -1.328068155288572e+01)
        val c = doubleArrayOf(-7.784894002430293e-03, -3.223964580411365e-01, -2.400758277161838e+00, -2.549732539343734e+00, 4.374664141464968e+00, 2.938163982698783e+00)
        val d = doubleArrayOf(7.784695709041462e-03, 3.224671290700398e-01, 2.445134137142996e+00, 3.754408661907416e+00)
        val plow = 0.02425
        var x: Double
        if (p < plow) {
            val q = sqrt(-2 * ln(p))
            x = (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1)
        } else if (p > 1 - plow) {
            val q = sqrt(-2 * ln(1 - p))
            x = -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1)
        } else {
            val q = p - 0.5; val r = q * q
            x = (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q / (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1)
        }
        val e = 0.5 * erfc(-x / sqrt(2.0)) - p
        val u = e * sqrt(2 * PI) * exp(x * x / 2)
        x -= u / (1 + x * u / 2)
        return mu + sd * x
    }

    /** ln(n!) accurate to ~1e-15. */
    fun lnFact(n: Int): Double {
        if (n < 2) return 0.0
        if (n <= 170) { var f = 1.0; for (i in 2..n) f *= i; return ln(f) }
        return lgamma(n + 1.0)
    }

    fun binomPmf(n: Int, k: Int, p: Double): Double {
        if (k < 0 || k > n) return 0.0
        if (p == 0.0) return if (k == 0) 1.0 else 0.0
        if (p == 1.0) return if (k == n) 1.0 else 0.0
        if (n <= 1000) {
            val direct = ncr(n.toDouble(), k.toDouble()) * p.pow(k) * (1 - p).pow(n - k)
            if (!direct.isNaN() && !direct.isInfinite() && direct > 1e-290) return direct
        }
        val lg = lnFact(n) - lnFact(k) - lnFact(n - k)
        return exp(lg + k * ln(p) + (n - k) * ln(1 - p))
    }

    fun binomCdf(n: Int, k: Int, p: Double): Double {
        if (k < 0) return 0.0
        var s = 0.0
        for (i in 0..minOf(k, n)) s += binomPmf(n, i, p)
        return minOf(1.0, s)
    }

    fun poissonPmf(k: Int, lambda: Double): Double {
        if (k < 0) return 0.0
        if (lambda == 0.0) return if (k == 0) 1.0 else 0.0
        return exp(-lambda + k * ln(lambda) - lnFact(k))
    }

    fun poissonCdf(k: Int, lambda: Double): Double {
        var s = 0.0
        for (i in 0..k) s += poissonPmf(i, lambda)
        return minOf(1.0, s)
    }

    /** Histogram bin counts: returns (binStart list, counts). */
    fun histogram(xs: DoubleArray, bins: Int): Pair<DoubleArray, IntArray> {
        val lo = xs.min(); val hi = xs.max()
        val w = if (hi == lo) 1.0 else (hi - lo) / bins
        val counts = IntArray(bins)
        for (x in xs) { val i = if (hi == lo) 0 else minOf(bins - 1, ((x - lo) / w).toInt()); counts[i]++ }
        return Pair(DoubleArray(bins) { lo + it * w }, counts)
    }
}
