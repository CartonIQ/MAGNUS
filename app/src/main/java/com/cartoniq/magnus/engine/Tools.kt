package com.cartoniq.magnus.engine

import java.math.BigInteger
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.CRC32
import kotlin.math.acos
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.sqrt

// ===================== Programmer =====================
object Prog {
    fun parseBase(text: String, base: Int): BigInteger {
        val t = text.trim().replace("_", "").replace(" ", "")
        if (t.isEmpty()) throw MathError("Enter a number")
        val clean = when (base) {
            16 -> t.removePrefix("0x").removePrefix("0X")
            2 -> t.removePrefix("0b").removePrefix("0B")
            8 -> t.removePrefix("0o")
            else -> t
        }
        return try { BigInteger(clean, base) } catch (e: NumberFormatException) {
            throw MathError("'$text' isn't a valid base-$base number")
        }
    }

    fun mask(bits: Int): BigInteger = BigInteger.ONE.shiftLeft(bits).subtract(BigInteger.ONE)

    /** Reinterpret as unsigned value within [bits]. */
    fun unsigned(v: BigInteger, bits: Int): BigInteger = v.and(mask(bits))

    fun signed(v: BigInteger, bits: Int): BigInteger {
        val u = unsigned(v, bits)
        return if (u.testBit(bits - 1)) u.subtract(BigInteger.ONE.shiftLeft(bits)) else u
    }

    fun binary(v: BigInteger, bits: Int): String = unsigned(v, bits).toString(2).padStart(bits, '0').chunked(4).joinToString(" ")

    fun apply(op: String, a: BigInteger, b: BigInteger, bits: Int): BigInteger {
        val m = mask(bits)
        return when (op) {
            "AND" -> a.and(b)
            "OR" -> a.or(b)
            "XOR" -> a.xor(b)
            "NAND" -> a.and(b).not().and(m)
            "NOR" -> a.or(b).not().and(m)
            "NOT A" -> a.not().and(m)
            "A << B" -> a.shiftLeft(b.toInt().coerceIn(0, 256)).and(m)
            "A >> B" -> signed(a, bits).shiftRight(b.toInt().coerceIn(0, 256)).and(m)
            "A >>> B" -> unsigned(a, bits).shiftRight(b.toInt().coerceIn(0, 256))
            "A + B" -> a.add(b).and(m)
            "A − B" -> a.subtract(b).and(m)
            "A × B" -> a.multiply(b).and(m)
            "A ÷ B" -> { if (b.signum() == 0) throw MathError("Can't divide by zero"); a.divide(b) }
            "A mod B" -> { if (b.signum() == 0) throw MathError("Can't divide by zero"); a.mod(b) }
            else -> throw MathError("Unknown operation")
        }
    }

    class FloatParts(val sign: Int, val exponentBits: String, val mantissaBits: String, val exponent: Int, val kind: String, val hex: String)

    fun inspectDouble(d: Double): FloatParts {
        val bits = java.lang.Double.doubleToRawLongBits(d)
        val s = (bits ushr 63).toInt()
        val e = ((bits ushr 52) and 0x7FF).toInt()
        val mnt = bits and 0xFFFFFFFFFFFFFL
        val kind = when {
            e == 0x7FF && mnt != 0L -> "NaN"
            e == 0x7FF -> if (s == 0) "+Infinity" else "−Infinity"
            e == 0 && mnt == 0L -> "Zero"
            e == 0 -> "Subnormal"
            else -> "Normal"
        }
        return FloatParts(s, e.toString(2).padStart(11, '0'), mnt.toString(2).padStart(52, '0'), e - 1023, kind, "0x" + java.lang.Long.toHexString(bits).padStart(16, '0'))
    }

    fun inspectFloat(f: Float): FloatParts {
        val bits = java.lang.Float.floatToRawIntBits(f)
        val s = bits ushr 31
        val e = (bits ushr 23) and 0xFF
        val mnt = bits and 0x7FFFFF
        val kind = when {
            e == 0xFF && mnt != 0 -> "NaN"
            e == 0xFF -> if (s == 0) "+Infinity" else "−Infinity"
            e == 0 && mnt == 0 -> "Zero"
            e == 0 -> "Subnormal"
            else -> "Normal"
        }
        return FloatParts(s, e.toString(2).padStart(8, '0'), mnt.toString(2).padStart(23, '0'), e - 127, kind, "0x" + Integer.toHexString(bits).padStart(8, '0'))
    }

    fun hash(alg: String, text: String): String {
        val md = MessageDigest.getInstance(alg)
        return md.digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun crc32(text: String): String { val c = CRC32(); c.update(text.toByteArray(Charsets.UTF_8)); return "%08x".format(c.value) }
    fun toHex(text: String) = text.toByteArray(Charsets.UTF_8).joinToString(" ") { "%02x".format(it) }
    fun toBin(text: String) = text.toByteArray(Charsets.UTF_8).joinToString(" ") { (it.toInt() and 0xFF).toString(2).padStart(8, '0') }
    fun toBase64(text: String): String = Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8))
    fun fromBase64(s: String): String = try {
        String(Base64.getDecoder().decode(s.trim()), Charsets.UTF_8)
    } catch (e: IllegalArgumentException) { throw MathError("That isn't valid Base64") }
    fun fromHex(s: String): String {
        val t = s.replace(Regex("[\\s,]|0x"), "")
        if (t.length % 2 != 0 || !t.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) throw MathError("That isn't valid hex")
        return String(ByteArray(t.length / 2) { t.substring(it * 2, it * 2 + 2).toInt(16).toByte() }, Charsets.UTF_8)
    }
}

// ===================== Number theory =====================
object NumTheory {
    fun factorize(n: BigInteger): List<Pair<BigInteger, Int>> {
        if (n < BigInteger.valueOf(2)) throw MathError("Enter a whole number of 2 or more")
        var x = n
        val res = ArrayList<Pair<BigInteger, Int>>()
        var p = 2L
        fun take(prime: BigInteger) {
            var c = 0
            while (x.mod(prime).signum() == 0) { x = x.divide(prime); c++ }
            if (c > 0) res.add(prime to c)
        }
        while (p < 200000L && BigInteger.valueOf(p * p) <= x) {
            take(BigInteger.valueOf(p))
            p += if (p == 2L) 1 else 2
        }
        if (x > BigInteger.ONE) {
            val rest = ArrayList<BigInteger>()
            split(x, rest)
            for (q in rest.sorted()) { if (res.isNotEmpty() && res.last().first == q) res[res.size - 1] = q to (res.last().second + 1) else res.add(q to 1) }
        }
        return res.sortedBy { it.first }.fold(ArrayList<Pair<BigInteger, Int>>()) { acc, pr ->
            if (acc.isNotEmpty() && acc.last().first == pr.first) acc[acc.size - 1] = pr.first to (acc.last().second + pr.second) else acc.add(pr); acc
        }
    }

    private fun split(n: BigInteger, out: MutableList<BigInteger>) {
        if (n == BigInteger.ONE) return
        if (n.isProbablePrime(40)) { out.add(n); return }
        val d = rho(n)
        split(d, out); split(n.divide(d), out)
    }

    private fun rho(n: BigInteger): BigInteger {
        if (!n.testBit(0)) return BigInteger.valueOf(2)
        var c = 1L
        while (true) {
            var x = BigInteger.valueOf(2); var y = BigInteger.valueOf(2); var d = BigInteger.ONE
            val cc = BigInteger.valueOf(c)
            var steps = 0
            while (d == BigInteger.ONE && steps < 400_000) {
                x = x.multiply(x).add(cc).mod(n)
                y = y.multiply(y).add(cc).mod(n); y = y.multiply(y).add(cc).mod(n)
                d = x.subtract(y).abs().gcd(n)
                steps++
            }
            if (d != n && d != BigInteger.ONE) return d
            c++
            if (c > 50) throw MathError("That number is too hard to factor quickly")
        }
    }

    fun primesUpTo(n: Int): BooleanArray {
        val comp = BooleanArray(n + 1)
        var i = 2
        while (i.toLong() * i <= n) { if (!comp[i]) { var j = i * i; while (j <= n) { comp[j] = true; j += i } }; i++ }
        return comp
    }

    fun divisors(n: BigInteger): List<BigInteger> {
        val f = factorize(n)
        var ds = listOf(BigInteger.ONE)
        for ((p, e) in f) {
            val next = ArrayList<BigInteger>()
            var pw = BigInteger.ONE
            for (k in 0..e) { for (d in ds) next.add(d.multiply(pw)); pw = pw.multiply(p) }
            ds = next
        }
        return ds.sorted()
    }

    fun totient(n: BigInteger): BigInteger {
        var r = n
        for ((p, _) in factorize(n)) r = r.divide(p).multiply(p.subtract(BigInteger.ONE))
        return r
    }

    fun fib(n: Int): BigInteger {
        if (n < 0 || n > 20000) throw MathError("Use 0 to 20000")
        var a = BigInteger.ZERO; var b = BigInteger.ONE
        repeat(n) { val t = a.add(b); a = b; b = t }
        return a
    }

    fun extGcd(a: Long, b: Long): Triple<Long, Long, Long> {
        if (b == 0L) return Triple(a, 1L, 0L)
        val (g, x, y) = extGcd(b, a % b)
        return Triple(g, y, x - (a / b) * y)
    }
}

// ===================== Physics: kinematics =====================
object Physics {
    const val G = 6.67430e-11
    const val C = 299792458.0
    const val H = 6.62607015e-34
    const val KB = 1.380649e-23
    const val NA = 6.02214076e23
    const val QE = 1.602176634e-19
    const val EPS0 = 8.8541878128e-12
    const val G0 = 9.80665
    const val R = 8.314462618
    const val K_COULOMB = 8.9875517923e9

    /** Solve s, u, v, a, t given exactly three of them (null = unknown). Returns all five. */
    fun suvat(s0: Double?, u0: Double?, v0: Double?, a0: Double?, t0: Double?): Map<String, Double> {
        val known = listOf(s0, u0, v0, a0, t0).count { it != null }
        if (known != 3) throw MathError("Fill in exactly three values and leave two blank (you gave $known)")
        var s = s0; var u = u0; var v = v0; var a = a0; var t = t0
        fun z(x: Double) = if (x == 0.0) throw MathError("That combination has no unique answer (division by zero)") else x
        when {
            u != null && v != null && t != null -> { a = (v - u) / z(t); s = (u + v) * t / 2 }
            u != null && a != null && t != null -> { v = u + a * t; s = u * t + 0.5 * a * t * t }
            v != null && a != null && t != null -> { u = v - a * t; s = v * t - 0.5 * a * t * t }
            s != null && t != null && u != null -> { a = 2 * (s - u * t) / z(t * t); v = u + a * t }
            s != null && t != null && v != null -> { a = 2 * (v * t - s) / z(t * t); u = v - a * t }
            s != null && t != null && a != null -> { u = s / z(t) - 0.5 * a * t; v = u + a * t }
            u != null && v != null && a != null -> { t = (v - u) / z(a); s = (v * v - u * u) / (2 * a) }
            u != null && v != null && s != null -> { a = (v * v - u * u) / (2 * z(s)); t = 2 * s / z(u + v) }
            u != null && a != null && s != null -> {
                val d = u * u + 2 * a * s
                if (d < 0) throw MathError("No real solution: the object never reaches that displacement")
                v = sqrt(d); t = (v - u) / z(a)
            }
            v != null && a != null && s != null -> {
                val d = v * v - 2 * a * s
                if (d < 0) throw MathError("No real solution for those values")
                u = sqrt(d); t = (v - u) / z(a)
            }
        }
        return mapOf("s" to s!!, "u" to u!!, "v" to v!!, "a" to a!!, "t" to t!!)
    }
}

// ===================== Geometry: triangle solver =====================
object Triangle {
    class Sol(val a: Double, val b: Double, val c: Double, val angA: Double, val angB: Double, val angC: Double) {
        val area: Double get() { val s = (a + b + c) / 2; return sqrt(maxOf(0.0, s * (s - a) * (s - b) * (s - c))) }
    }

    private fun deg(r: Double) = Math.toDegrees(r)

    fun sss(a: Double, b: Double, c: Double): Sol {
        if (a <= 0 || b <= 0 || c <= 0) throw MathError("Sides must be above 0")
        if (a + b <= c || a + c <= b || b + c <= a) throw MathError("These sides can't form a triangle")
        val A = acos(((b * b + c * c - a * a) / (2 * b * c)).coerceIn(-1.0, 1.0))
        val B = acos(((a * a + c * c - b * b) / (2 * a * c)).coerceIn(-1.0, 1.0))
        return Sol(a, b, c, deg(A), deg(B), 180.0 - deg(A) - deg(B))
    }

    /** Two sides a, b and the angle C (degrees) between them. */
    fun sas(a: Double, b: Double, cAng: Double): Sol {
        if (a <= 0 || b <= 0) throw MathError("Sides must be above 0")
        if (cAng <= 0 || cAng >= 180) throw MathError("The angle must be between 0° and 180°")
        val c = sqrt(a * a + b * b - 2 * a * b * cos(Math.toRadians(cAng)))
        return sss(a, b, c)
    }

    /** Two angles A, B (degrees) and side c opposite angle C (the third angle). */
    fun asa(aAng: Double, bAng: Double, c: Double): Sol {
        if (aAng <= 0 || bAng <= 0 || aAng + bAng >= 180) throw MathError("Angles must be above 0 and add to less than 180°")
        if (c <= 0) throw MathError("The side must be above 0")
        val cAng = 180 - aAng - bAng
        val k = c / sin(Math.toRadians(cAng))
        return Sol(k * sin(Math.toRadians(aAng)), k * sin(Math.toRadians(bAng)), c, aAng, bAng, cAng)
    }

}

// ===================== Notebook =====================
class NbLine(val text: String, val result: String?, val error: String?, val isComment: Boolean)

object NotebookEngine {
    private val ASSIGN = Regex("""^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.+)$""")
    private val OF = Regex("""([0-9.]+)\s*%\s+of\s+""", RegexOption.IGNORE_CASE)
    private val PREV = Regex("""\bprev\b""")
    private val OFF = Regex("""^(.+?)\s*%\s+off\s+(.+)$""", RegexOption.IGNORE_CASE)

    fun evaluate(lines: List<String>, angle: AngleMode, digits: Int = 12, group: Boolean = false): List<NbLine> {
        val env = Env(angle = angle)
        val out = ArrayList<NbLine>()
        var runSum = 0.0
        var runCount = 0
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) { runSum = 0.0; runCount = 0; out.add(NbLine(raw, null, null, false)); continue }
            if (line.startsWith("#") || line.startsWith("//")) { out.add(NbLine(raw, null, null, true)); continue }
            try {
                var name: String? = null
                var expr = line
                val m = ASSIGN.matchEntire(line)
                if (m != null && m.groupValues[1].lowercase() !in Names.FUNCS) { name = m.groupValues[1]; expr = m.groupValues[2] }
                val low = expr.trim().lowercase()
                val v: Double = when {
                    low == "sum" || low == "total" -> runSum
                    low == "avg" || low == "average" -> if (runCount == 0) throw MathError("Nothing to average yet") else runSum / runCount
                    else -> {
                        var e = expr
                        val off = OFF.matchEntire(e)
                        if (off != null) e = "(${off.groupValues[2]})*(1-(${off.groupValues[1]})/100)"
                        e = OF.replace(e) { "(${it.groupValues[1]}/100)*" }
                        eval(parse(PREV.replace(e, "ans"), env.vars.keys), env)
                    }
                }
                if (v.isNaN()) throw MathError("Undefined")
                if (name != null) env.vars[name] = v
                env.vars["ans"] = v
                if (low != "sum" && low != "total" && low != "avg" && low != "average") { runSum += v; runCount++ }
                val shown = Fmt.num(v, digits, group)
                out.add(NbLine(raw, if (name != null) "$name = $shown" else shown, null, false))
            } catch (e: MathError) {
                out.add(NbLine(raw, null, e.message, false))
            }
        }
        return out
    }
}
