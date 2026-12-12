package com.cartoniq.magnus.engine

import java.math.BigDecimal
import java.math.MathContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

object Fmt {
    /** Main display format: [digits] significant digits, trailing zeros trimmed. */
    fun num(d: Double, digits: Int = 12, group: Boolean = false): String {
        if (d.isNaN()) return "Undefined"
        if (d.isInfinite()) return if (d > 0) "∞" else "-∞"
        if (d == 0.0) return "0"
        val a = abs(d)
        if (a >= 1e15 || a < 1e-9) {
            val s = String.format(Locale.ROOT, "%." + (digits - 1) + "e", d)
            val idx = s.indexOf('e')
            var mant = s.substring(0, idx)
            if (mant.contains('.')) mant = mant.trimEnd('0').trimEnd('.')
            val exp = s.substring(idx + 1).toInt()
            return mant + "E" + exp
        }
        var s = BigDecimal(d).round(MathContext(digits)).stripTrailingZeros().toPlainString()
        if (s == "-0") s = "0"
        if (group) {
            val neg = s.startsWith("-")
            val body = if (neg) s.substring(1) else s
            val dot = body.indexOf('.')
            val ip = if (dot >= 0) body.substring(0, dot) else body
            val fp = if (dot >= 0) body.substring(dot) else ""
            val sb = StringBuilder()
            for ((k, ch) in ip.withIndex()) {
                if (k > 0 && (ip.length - k) % 3 == 0) sb.append(',')
                sb.append(ch)
            }
            s = (if (neg) "-" else "") + sb + fp
        }
        return s
    }

    fun plain(d: Double): String = num(d, 10)

    /** Fixed number of decimals (money etc.), with grouping. */
    fun money(d: Double, decimals: Int = 2): String {
        if (d.isNaN() || d.isInfinite()) return num(d)
        val bd = BigDecimal(d).setScale(decimals, java.math.RoundingMode.HALF_UP)
        val s = bd.abs().toPlainString()
        val dot = s.indexOf('.')
        val ip = if (dot >= 0) s.substring(0, dot) else s
        val fp = if (dot >= 0) s.substring(dot) else ""
        val sb = StringBuilder()
        for ((k, ch) in ip.withIndex()) {
            if (k > 0 && (ip.length - k) % 3 == 0) sb.append(',')
            sb.append(ch)
        }
        val neg = bd.signum() < 0
        return (if (neg) "-" else "") + sb + fp
    }

    /** "3/4" if the value is a clean fraction, else null. */
    fun frac(d: Double, maxDen: Long = 10000): String? {
        if (d.isNaN() || d.isInfinite() || d == floor(d) || abs(d) > 1e9) return null
        val neg = d < 0
        val x = abs(d)
        var h1 = 1L; var h0 = 0L; var k1 = 0L; var k0 = 1L
        var y = x
        for (i in 0 until 40) {
            val a = floor(y).toLong()
            val h2 = a * h1 + h0
            val k2 = a * k1 + k0
            if (k2 > maxDen) return null
            h0 = h1; h1 = h2; k0 = k1; k1 = k2
            if (abs(x - h1.toDouble() / k1) < 1e-11 * maxOf(1.0, x)) {
                return if (k1 == 1L) null else (if (neg) "-" else "") + h1 + "/" + k1
            }
            val rem = y - a
            if (rem < 1e-12) break
            y = 1 / rem
        }
        return null
    }

    private val PREFIX = listOf(
        -24 to "y", -21 to "z", -18 to "a", -15 to "f", -12 to "p", -9 to "n", -6 to "µ", -3 to "m",
        0 to "", 3 to "k", 6 to "M", 9 to "G", 12 to "T", 15 to "P",
    )

    /** Engineering notation with SI prefix, e.g. 4700 Ω -> "4.7 kΩ". */
    fun eng(d: Double, unit: String = "", digits: Int = 4): String {
        if (d.isNaN() || d.isInfinite()) return num(d)
        if (d == 0.0) return "0 $unit".trim()
        val e = floor(ln(abs(d)) / ln(10.0)).toInt()
        var g = Math.floorDiv(e, 3) * 3
        g = g.coerceIn(-24, 15)
        val p = PREFIX.first { it.first == g }.second
        val v = d / 10.0.pow(g)
        return num(v, digits) + " " + p + unit
    }

    fun cx(re: Double, im: Double, digits: Int = 10): String {
        val r = if (abs(re) < 1e-12 * maxOf(1.0, abs(im))) 0.0 else re
        val i = if (abs(im) < 1e-12 * maxOf(1.0, abs(re))) 0.0 else im
        if (i == 0.0) return num(r, digits)
        val imS = (if (abs(i) == 1.0) "" else num(abs(i), digits)) + "i"
        if (r == 0.0) return (if (i < 0) "-" else "") + imS
        return num(r, digits) + (if (i < 0) " − " else " + ") + imS
    }

    fun percent(d: Double, digits: Int = 6) = num(d, digits) + "%"

    fun sqrtOrNull(x: Double) = if (x < 0) null else sqrt(x)
    fun roundTo(x: Double, dec: Int): Double { val m = 10.0.pow(dec); return round(x * m) / m }
}

class Cx(val re: Double, val im: Double) {
    operator fun plus(o: Cx) = Cx(re + o.re, im + o.im)
    operator fun minus(o: Cx) = Cx(re - o.re, im - o.im)
    operator fun times(o: Cx) = Cx(re * o.re - im * o.im, re * o.im + im * o.re)
    operator fun div(o: Cx): Cx {
        val d = o.re * o.re + o.im * o.im
        return Cx((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
    }
    fun abs() = Math.hypot(re, im)
    override fun toString() = Fmt.cx(re, im)
}
