package com.cartoniq.magnus.engine

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.*

/** A user-facing math problem (bad input, domain error...). Message is safe to show. */
class MathError(message: String) : Exception(message)

sealed class Node
data class Num(val v: Double) : Node()
data class Var(val name: String) : Node()
data class Bin(val op: Char, val l: Node, val r: Node) : Node()
data class Neg(val x: Node) : Node()
data class Pct(val x: Node) : Node()
data class Deg(val x: Node) : Node()
data class Fn(val name: String, val args: List<Node>) : Node()

enum class AngleMode { DEG, RAD }

class Env(
    val vars: MutableMap<String, Double> = mutableMapOf(),
    var angle: AngleMode = AngleMode.RAD,
)

internal sealed class Tok {
    data class N(val v: Double) : Tok()
    data class Id(val s: String) : Tok()
    data class Op(val c: Char) : Tok()
    object End : Tok()
}

internal object Lexer {
    private val COMB = Regex("(\\d+)\\s*([CP])\\s*(\\d+)")
    /** "10C3" and "5P2" (capital letters only) mean nCr(10,3) and nPr(5,2). */
    fun lex(s0: String): List<Tok> {
        val s = COMB.replace(s0) { m -> (if (m.groupValues[2] == "C") "nCr(" else "nPr(") + m.groupValues[1] + "," + m.groupValues[3] + ")" }
        val out = ArrayList<Tok>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || (c == '.' && i + 1 < s.length && s[i + 1].isDigit()) -> {
                    val st = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    if (i + 1 < s.length && (s[i] == 'E' || s[i] == 'e') &&
                        (s[i + 1].isDigit() || ((s[i + 1] == '+' || s[i + 1] == '-') && i + 2 < s.length && s[i + 2].isDigit()))
                    ) {
                        i += 2
                        while (i < s.length && s[i].isDigit()) i++
                    }
                    val t = s.substring(st, i)
                    out.add(Tok.N(t.toDoubleOrNull() ?: throw MathError("Bad number '$t'")))
                }
                c.isLetter() -> {
                    val st = i
                    while (i < s.length && s[i].isLetter()) i++
                    // names that end in a digit (log2, atan2) must stay one word
                    var k = i
                    while (k < s.length && s[k].isDigit()) k++
                    if (k > i && s.substring(st, k).lowercase() in Names.FUNCS) i = k
                    out.add(Tok.Id(s.substring(st, i)))
                }
                else -> {
                    i++
                    when (c) {
                        '+' -> out.add(Tok.Op('+'))
                        '-', '\u2212', '\u2013' -> out.add(Tok.Op('-'))
                        '*', '\u00D7', '\u00B7', '\u2219', '\u22C5' -> {
                            if (c == '*' && i < s.length && s[i] == '*') { i++; out.add(Tok.Op('^')) } else out.add(Tok.Op('*'))
                        }
                        '/', '\u00F7' -> out.add(Tok.Op('/'))
                        '^' -> out.add(Tok.Op('^'))
                        '(', '[', '{' -> out.add(Tok.Op('('))
                        ')', ']', '}' -> out.add(Tok.Op(')'))
                        ',', ';' -> out.add(Tok.Op(','))
                        '!', '%', '\u00B0', '\u221A', '=' -> out.add(Tok.Op(c))
                        '\u00B2' -> { out.add(Tok.Op('^')); out.add(Tok.N(2.0)) }
                        '\u00B3' -> { out.add(Tok.Op('^')); out.add(Tok.N(3.0)) }
                        '\u221E' -> out.add(Tok.Id("inf"))
                        '\u221B' -> out.add(Tok.Id("cbrt"))
                        else -> throw MathError("Unexpected '$c'")
                    }
                }
            }
        }
        out.add(Tok.End)
        return out
    }
}

object Names {
    val FUNCS = setOf(
        "sin", "cos", "tan", "asin", "acos", "atan", "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "asinh", "acosh", "atanh", "sec", "csc", "cot", "ln", "log", "log2", "logb", "sqrt", "cbrt", "root",
        "abs", "exp", "floor", "ceil", "round", "trunc", "sign", "sgn", "fact", "gamma", "ncr", "npr", "gcd",
        "lcm", "mod", "min", "max", "sum", "avg", "mean", "rand", "deg", "rad", "hypot", "pow", "atan2", "frac",
    )
    private val ALIAS = mapOf("arcsin" to "asin", "arccos" to "acos", "arctan" to "atan", "sgn" to "sign", "mean" to "avg")
    fun canon(n: String) = ALIAS[n] ?: n
}

internal class Parser(private val t: List<Tok>, private val known: Set<String> = emptySet()) {
    private var i = 0
    private var depth = 0
    private fun enter() { if (++depth > 100) throw MathError("Too many nested brackets") }
    private fun peek(): Tok = if (i < t.size) t[i] else Tok.End
    private fun next(): Tok { val x = peek(); i++; return x }
    private fun isOp(c: Char): Boolean { val p = peek(); return p is Tok.Op && p.c == c }

    fun parseAll(): Node {
        val n = expr()
        val p = peek()
        if (p !is Tok.End) {
            throw MathError(
                when {
                    p is Tok.Op && p.c == ')' -> "Unmatched )"
                    p is Tok.Op && p.c == '=' -> "Unexpected '='"
                    p is Tok.Op && p.c == ',' -> "Commas aren't used inside numbers. Type 1000, not 1,000."
                    else -> "Unexpected input"
                },
            )
        }
        return n
    }

    private fun expr(): Node {
        enter()
        try { return exprBody() } finally { depth-- }
    }

    private fun exprBody(): Node {
        var l = term()
        while (true) {
            val p = peek()
            if (p is Tok.Op && (p.c == '+' || p.c == '-')) { next(); l = Bin(p.c, l, term()) } else break
        }
        return l
    }

    private fun startsPrimary(p: Tok) = p is Tok.N || p is Tok.Id || (p is Tok.Op && (p.c == '(' || p.c == '\u221A'))

    private fun term(): Node {
        var l = unary()
        while (true) {
            val p = peek()
            if (p is Tok.Op && (p.c == '*' || p.c == '/')) { next(); l = Bin(p.c, l, unary()) }
            else if (p is Tok.Id && p.s.lowercase() == "mod" && !(i + 1 < t.size && (t[i + 1] as? Tok.Op)?.c == '(')) {
                next(); l = Fn("mod", listOf(l, unary()))
            }
            else if (startsPrimary(p)) {
                if (p is Tok.N && i > 0 && t[i - 1] is Tok.N) throw MathError("There's a missing operator between two numbers")
                l = Bin('*', l, unary())
            }
            else break
        }
        return l
    }

    private fun unary(): Node {
        enter()
        try {
            if (isOp('-')) { next(); return Neg(unary()) }
            if (isOp('+')) { next(); return unary() }
            return power()
        } finally { depth-- }
    }

    private fun power(): Node {
        val b = postfix()
        if (isOp('^')) { next(); return Bin('^', b, unary()) }
        return b
    }

    private fun postfix(): Node {
        var n = primary()
        while (true) {
            val p = peek()
            if (p is Tok.Op && p.c == '!') { next(); n = Fn("fact", listOf(n)) }
            else if (p is Tok.Op && p.c == '%') { next(); n = Pct(n) }
            else if (p is Tok.Op && p.c == '\u00B0') { next(); n = Deg(n) }
            else break
        }
        return n
    }

    private fun args(): List<Node> {
        val a = ArrayList<Node>()
        if (isOp(')')) { next(); return a }
        while (true) {
            a.add(expr())
            if (isOp(',')) { next(); continue }
            if (isOp(')')) { next(); break }
            if (peek() is Tok.End) break
            throw MathError("Expected , or )")
        }
        return a
    }

    private fun primary(): Node {
        when (val p = next()) {
            is Tok.N -> return Num(p.v)
            is Tok.Op -> {
                if (p.c == '(') {
                    if (isOp(')')) throw MathError("Empty brackets")
                    val e = expr()
                    if (isOp(')')) next() else if (peek() !is Tok.End) throw MathError("Expected )")
                    return e
                }
                if (p.c == '\u221A') return Fn("sqrt", listOf(postfix()))
                throw MathError(if (p.c == ')') "Unmatched )" else "Unexpected '${p.c}'")
            }
            is Tok.Id -> {
                val name = p.s
                val low = name.lowercase()
                if (name in known) return Var(name)
                if (low in Names.FUNCS) {
                    val canon = Names.canon(low)
                    if (isOp('(')) { next(); return Fn(canon, args()) }
                    if (canon == "rand") return Fn(canon, emptyList())
                    return Fn(canon, listOf(unary()))
                }
                when {
                    name == "e" || name == "\u212F" -> return Num(E)
                    low == "pi" || name == "\u03C0" -> return Num(PI)
                    low == "tau" -> return Num(2 * PI)
                    low == "phi" || name == "\u03C6" -> return Num((1 + sqrt(5.0)) / 2)
                    low == "inf" || low == "infinity" -> return Num(Double.POSITIVE_INFINITY)
                    low == "ans" -> return Var("ans")
                }
                if (name.length == 1 || name.length > 3) return Var(name)
                var node: Node = Var(name[0].toString())
                for (k in 1 until name.length) node = Bin('*', node, Var(name[k].toString()))
                return node
            }
            is Tok.End -> throw MathError("Incomplete expression")
        }
    }
}

const val MAX_EXPR_LENGTH = 3000

fun parse(src: String, known: Set<String> = emptySet()): Node {
    if (src.length > MAX_EXPR_LENGTH) throw MathError("That expression is too long")
    return Parser(Lexer.lex(src), known).parseAll()
}

fun freeVars(n: Node, out: MutableSet<String> = linkedSetOf()): Set<String> {
    when (n) {
        is Var -> out.add(n.name)
        is Bin -> { freeVars(n.l, out); freeVars(n.r, out) }
        is Neg -> freeVars(n.x, out)
        is Pct -> freeVars(n.x, out)
        is Deg -> freeVars(n.x, out)
        is Fn -> n.args.forEach { freeVars(it, out) }
        is Num -> {}
    }
    return out
}

fun hasVar(n: Node, v: String): Boolean = v in freeVars(n)

private fun snap(x: Double) = if (abs(x) < 1e-15) 0.0 else x

fun evaluate(src: String, env: Env = Env()): Double {
    val r = eval(parse(src, env.vars.keys), env)
    if (r.isNaN()) throw MathError("Undefined")
    return r
}

fun eval(n: Node, env: Env): Double = when (n) {
    is Num -> n.v
    is Var -> env.vars[n.name] ?: throw MathError("Unknown name '${n.name}'")
    is Neg -> -eval(n.x, env)
    is Pct -> eval(n.x, env) / 100.0
    is Deg -> if (env.angle == AngleMode.DEG) eval(n.x, env) else eval(n.x, env) * PI / 180.0
    is Bin -> evalBin(n, env)
    is Fn -> evalFn(n, env)
}

private fun evalBin(n: Bin, env: Env): Double {
    val a = eval(n.l, env)
    if ((n.op == '+' || n.op == '-') && n.r is Pct) {
        val p = eval(n.r.x, env)
        return if (n.op == '+') a * (1 + p / 100.0) else a * (1 - p / 100.0)
    }
    val b = eval(n.r, env)
    return when (n.op) {
        '+' -> a + b
        '-' -> a - b
        '*' -> a * b
        '/' -> { if (b == 0.0) throw MathError("Can't divide by zero"); a / b }
        '^' -> powSafe(a, b)
        else -> throw MathError("Unknown operator")
    }
}

fun powSafe(a: Double, b: Double): Double {
    if (a < 0 && b != floor(b)) {
        val k = 1.0 / b
        if (abs(k - round(k)) < 1e-12 && round(k).toLong() % 2L != 0L) return -(-a).pow(b)
        throw MathError("Result isn't a real number")
    }
    if (a == 0.0 && b < 0) throw MathError("Can't divide by zero")
    return a.pow(b)
}

private val LANCZOS = doubleArrayOf(
    0.99999999999980993, 676.5203681218851, -1259.1392167224028, 771.32342877765313,
    -176.61502916214059, 12.507343278686905, -0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7,
)

fun gamma(x: Double): Double {
    if (x < 0.5) return PI / (sin(PI * x) * gamma(1 - x))
    val xx = x - 1
    var a = LANCZOS[0]
    val t = xx + 7.5
    for (i in 1..8) a += LANCZOS[i] / (xx + i)
    return sqrt(2 * PI) * t.pow(xx + 0.5) * exp(-t) * a
}

fun lgamma(x: Double): Double {
    if (x < 10) return ln(abs(gamma(x)))
    return (x - 0.5) * ln(x) - x + 0.5 * ln(2 * PI) + 1 / (12 * x) - 1 / (360 * x.pow(3)) + 1 / (1260 * x.pow(5))
}

fun factorial(x: Double): Double {
    if (x.isNaN() || x.isInfinite()) throw MathError("Undefined")
    if (x < 0 && x == floor(x)) throw MathError("Factorial of a negative integer is undefined")
    if (x == floor(x)) {
        if (x > 170) throw MathError("Result too large")
        var r = 1.0
        for (k in 2..x.toInt()) r *= k
        return r
    }
    return gamma(x + 1)
}

private fun asInt(x: Double, what: String): Long {
    if (x != floor(x) || abs(x) > 9e15) throw MathError("$what needs whole numbers")
    return x.toLong()
}

fun ncr(n: Double, k: Double): Double {
    val nn = asInt(n, "nCr"); val kk = asInt(k, "nCr")
    if (kk < 0 || kk > nn || nn < 0) throw MathError("nCr needs 0 ≤ r ≤ n")
    val r = min(kk, nn - kk)
    var res = 1.0
    for (i in 1..r) res = res * (nn - r + i) / i
    return round(res)
}

fun npr(n: Double, k: Double): Double {
    val nn = asInt(n, "nPr"); val kk = asInt(k, "nPr")
    if (kk < 0 || kk > nn || nn < 0) throw MathError("nPr needs 0 ≤ r ≤ n")
    var res = 1.0
    for (i in 0 until kk) res *= (nn - i)
    return res
}

fun gcdL(a: Long, b: Long): Long { var x = abs(a); var y = abs(b); while (y != 0L) { val t = x % y; x = y; y = t }; return x }

private fun evalFn(n: Fn, env: Env): Double {
    val a = n.args.map { eval(it, env) }
    val deg = env.angle == AngleMode.DEG
    fun toR(x: Double) = if (deg) Math.toRadians(x) else x
    fun fromR(x: Double) = if (deg) Math.toDegrees(x) else x
    fun need(k: Int) { if (a.size != k) throw MathError("${n.name}() needs $k value${if (k == 1) "" else "s"}") }
    fun needAtLeast(k: Int) { if (a.size < k) throw MathError("${n.name}() needs at least $k value${if (k == 1) "" else "s"}") }
    fun pos(x: Double, what: String) { if (x <= 0) throw MathError("$what needs a positive number") }
    return when (n.name) {
        "sin" -> { need(1); snap(sin(toR(a[0]))) }
        "cos" -> { need(1); snap(cos(toR(a[0]))) }
        "tan" -> { need(1); val r = toR(a[0]); if (abs(cos(r)) < 1e-15) throw MathError("tan is undefined here"); snap(tan(r)) }
        "sec" -> { need(1); val c = cos(toR(a[0])); if (abs(c) < 1e-15) throw MathError("sec is undefined here"); 1 / c }
        "csc" -> { need(1); val s = sin(toR(a[0])); if (abs(s) < 1e-15) throw MathError("csc is undefined here"); 1 / s }
        "cot" -> { need(1); val s = sin(toR(a[0])); if (abs(s) < 1e-15) throw MathError("cot is undefined here"); cos(toR(a[0])) / s }
        "asin" -> { need(1); if (abs(a[0]) > 1) throw MathError("asin needs a value from −1 to 1"); snap(fromR(asin(a[0]))) }
        "acos" -> { need(1); if (abs(a[0]) > 1) throw MathError("acos needs a value from −1 to 1"); snap(fromR(acos(a[0]))) }
        "atan" -> { need(1); snap(fromR(atan(a[0]))) }
        "atan2" -> { need(2); snap(fromR(atan2(a[0], a[1]))) }
        "sinh" -> { need(1); sinh(a[0]) }
        "cosh" -> { need(1); cosh(a[0]) }
        "tanh" -> { need(1); tanh(a[0]) }
        "asinh" -> { need(1); ln(a[0] + sqrt(a[0] * a[0] + 1)) }
        "acosh" -> { need(1); if (a[0] < 1) throw MathError("acosh needs a value ≥ 1"); ln(a[0] + sqrt(a[0] * a[0] - 1)) }
        "atanh" -> { need(1); if (abs(a[0]) >= 1) throw MathError("atanh needs a value between −1 and 1"); 0.5 * ln((1 + a[0]) / (1 - a[0])) }
        "ln" -> { need(1); pos(a[0], "ln"); ln(a[0]) }
        "log" -> {
            if (a.size == 1) { pos(a[0], "log"); log10(a[0]) }
            else { need(2); pos(a[0], "log"); pos(a[1], "log base"); ln(a[0]) / ln(a[1]) }
        }
        "log2" -> { need(1); pos(a[0], "log2"); log2(a[0]) }
        "logb" -> { need(2); pos(a[0], "log"); pos(a[1], "log base"); ln(a[0]) / ln(a[1]) }
        "sqrt" -> { need(1); if (a[0] < 0) throw MathError("√ of a negative number isn't real"); sqrt(a[0]) }
        "cbrt" -> { need(1); cbrt(a[0]) }
        "root" -> { need(2); if (a[1] == 0.0) throw MathError("Root index can't be 0"); powSafe(a[0], 1.0 / a[1]) }
        "abs" -> { need(1); abs(a[0]) }
        "exp" -> { need(1); exp(a[0]) }
        "floor" -> { need(1); floor(a[0]) }
        "ceil" -> { need(1); ceil(a[0]) }
        "trunc" -> { need(1); truncate(a[0]) }
        "frac" -> { need(1); a[0] - truncate(a[0]) }
        "sign" -> { need(1); sign(a[0]) }
        "round" -> {
            if (a.size == 1) BigDecimal(java.lang.Double.toString(a[0])).setScale(0, RoundingMode.HALF_UP).toDouble()
            else { need(2); BigDecimal(java.lang.Double.toString(a[0])).setScale(a[1].toInt(), RoundingMode.HALF_UP).toDouble() }
        }
        "fact" -> { need(1); factorial(a[0]) }
        "gamma" -> { need(1); if (a[0] <= 0 && a[0] == floor(a[0])) throw MathError("Gamma is undefined here"); gamma(a[0]) }
        "ncr" -> { need(2); ncr(a[0], a[1]) }
        "npr" -> { need(2); npr(a[0], a[1]) }
        "gcd" -> { needAtLeast(2); a.map { asInt(it, "gcd") }.reduce { x, y -> gcdL(x, y) }.toDouble() }
        "lcm" -> {
            needAtLeast(2)
            a.map { asInt(it, "lcm") }.reduce { x, y -> if (x == 0L || y == 0L) 0L else abs(x / gcdL(x, y) * y) }.toDouble()
        }
        "mod" -> { need(2); if (a[1] == 0.0) throw MathError("Can't divide by zero"); a[0] - a[1] * floor(a[0] / a[1]) }
        "min" -> { needAtLeast(1); a.min() }
        "max" -> { needAtLeast(1); a.max() }
        "sum" -> { needAtLeast(1); a.sum() }
        "avg" -> { needAtLeast(1); a.sum() / a.size }
        "rand" -> { Math.random() }
        "deg" -> { need(1); Math.toDegrees(a[0]) }
        "rad" -> { need(1); Math.toRadians(a[0]) }
        "hypot" -> { need(2); hypot(a[0], a[1]) }
        "pow" -> { need(2); powSafe(a[0], a[1]) }
        else -> throw MathError("Unknown function '${n.name}'")
    }
}
