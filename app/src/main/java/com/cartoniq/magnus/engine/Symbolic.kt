package com.cartoniq.magnus.engine

import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor

private fun num(v: Double) = Num(if (v == 0.0) 0.0 else v)
private val ZERO = Num(0.0)
private val ONE = Num(1.0)
private fun isNum(n: Node, v: Double) = n is Num && n.v == v

object Sym {
    // ---------- simplify ----------
    fun simplify(n: Node): Node {
        var cur = n
        for (i in 0 until 8) {
            val nx = simp(cur)
            if (nx == cur) return nx
            cur = nx
        }
        return cur
    }

    private fun simp(n: Node): Node = when (n) {
        is Num, is Var -> n
        is Neg -> {
            val x = simp(n.x)
            when (x) {
                is Num -> num(-x.v)
                is Neg -> x.x
                else -> Neg(x)
            }
        }
        is Pct -> Pct(simp(n.x))
        is Deg -> Deg(simp(n.x))
        is Fn -> {
            val a = n.args.map { simp(it) }
            val x = a.firstOrNull()
            when {
                n.name == "ln" && x != null && isNum(x, 1.0) -> ZERO
                n.name == "exp" && x != null && isNum(x, 0.0) -> ONE
                n.name == "sin" && x != null && isNum(x, 0.0) -> ZERO
                n.name == "cos" && x != null && isNum(x, 0.0) -> ONE
                n.name == "tan" && x != null && isNum(x, 0.0) -> ZERO
                n.name == "sqrt" && x is Num && x.v >= 0 && floor(Math.sqrt(x.v)) == Math.sqrt(x.v) -> num(Math.sqrt(x.v))
                else -> Fn(n.name, a)
            }
        }
        is Bin -> simpBin(n.op, simp(n.l), simp(n.r))
    }

    private fun simpBin(op: Char, l: Node, r: Node): Node {
        when (op) {
            '+' -> {
                if (l is Num && r is Num) return num(l.v + r.v)
                if (isNum(l, 0.0)) return r
                if (isNum(r, 0.0)) return l
                if (r is Neg) return Bin('-', l, r.x)
                if (l is Neg) return Bin('-', r, l.x)
                if (l == r) return Bin('*', Num(2.0), l)
                return Bin('+', l, r)
            }
            '-' -> {
                if (l is Num && r is Num) return num(l.v - r.v)
                if (isNum(r, 0.0)) return l
                if (isNum(l, 0.0)) return Neg(r)
                if (l == r) return ZERO
                if (r is Neg) return Bin('+', l, r.x)
                return Bin('-', l, r)
            }
            '*' -> {
                if (l is Num && r is Num) return num(l.v * r.v)
                if (isNum(l, 0.0) || isNum(r, 0.0)) return ZERO
                if (isNum(l, 1.0)) return r
                if (isNum(r, 1.0)) return l
                if (isNum(l, -1.0)) return Neg(r)
                if (isNum(r, -1.0)) return Neg(l)
                if (l is Neg) return Neg(Bin('*', l.x, r))
                if (r is Neg) return Neg(Bin('*', l, r.x))
                if (r is Num) return Bin('*', r, l)
                if (l is Num && r is Bin && r.op == '*' && r.l is Num) return Bin('*', num(l.v * r.l.v), r.r)
                if (l is Num && r is Bin && r.op == '/' && r.l is Num && r.r is Num) return Bin('/', num(l.v * r.l.v), r.r)
                if (l is Num && r is Bin && r.op == '/' && r.r is Num) return Bin('/', Bin('*', l, r.l), r.r)
                if (l is Bin && l.op == '/' && l.r is Num && r is Num) return Bin('/', Bin('*', r, l.l), l.r)
                if (l == r) return Bin('^', l, Num(2.0))
                if (r is Bin && r.op == '/' && r.r is Num && r.l !is Num) return Bin('/', Bin('*', l, r.l), r.r)
                if (l is Bin && l.op == '^' && l.l == r && l.r is Num) return Bin('^', r, num(l.r.v + 1))
                if (r is Bin && r.op == '^' && r.l == l && r.r is Num) return Bin('^', l, num(r.r.v + 1))
                return Bin('*', l, r)
            }
            '/' -> {
                if (isNum(r, 1.0)) return l
                if (isNum(l, 0.0) && !isNum(r, 0.0)) return ZERO
                if (l is Num && r is Num && r.v != 0.0) {
                    val q = l.v / r.v
                    if (q == floor(q)) return num(q)
                    return Bin('/', l, r)
                }
                if (l == r) return ONE
                if (r is Num && r.v < 0) return Neg(Bin('/', l, num(-r.v)))
                if (l is Bin && l.op == '*' && l.l is Num && r is Num && r.v != 0.0) {
                    val q = l.l.v / r.v
                    return if (q == floor(q)) Bin('*', num(q), l.r) else Bin('/', l, r)
                }
                if (l is Bin && l.op == '/' && r is Num) return Bin('/', l.l, Bin('*', l.r, r))
                if (r is Neg) return Neg(Bin('/', l, r.x))
                if (l is Neg) return Neg(Bin('/', l.x, r))
                return Bin('/', l, r)
            }
            '^' -> {
                if (isNum(r, 0.0)) return ONE
                if (isNum(r, 1.0)) return l
                if (isNum(l, 1.0)) return ONE
                if (isNum(l, 0.0) && r is Num && r.v > 0) return ZERO
                if (l is Num && r is Num) {
                    val p = Math.pow(l.v, r.v)
                    if (!p.isNaN() && !p.isInfinite() && r.v == floor(r.v) && abs(p) < 1e12) return num(p)
                }
                if (l is Bin && l.op == '^' && l.r is Num && r is Num && r.v == floor(r.v)) return Bin('^', l.l, num(l.r.v * r.v))
                return Bin('^', l, r)
            }
        }
        return Bin(op, l, r)
    }

    // ---------- differentiate ----------
    fun diff(n: Node, v: String): Node = simplify(d(n, v))

    private fun d(n: Node, v: String): Node = when (n) {
        is Num -> ZERO
        is Var -> if (n.name == v) ONE else ZERO
        is Neg -> Neg(d(n.x, v))
        is Pct -> Bin('/', d(n.x, v), Num(100.0))
        is Deg -> Bin('*', d(n.x, v), Num(PI / 180.0))
        is Bin -> {
            val l = n.l; val r = n.r
            when (n.op) {
                '+', '-' -> Bin(n.op, d(l, v), d(r, v))
                '*' -> Bin('+', Bin('*', d(l, v), r), Bin('*', l, d(r, v)))
                '/' -> Bin('/', Bin('-', Bin('*', d(l, v), r), Bin('*', l, d(r, v))), Bin('^', r, Num(2.0)))
                else -> {
                    val lv = hasVar(l, v); val rv = hasVar(r, v)
                    when {
                        !lv && !rv -> ZERO
                        !rv -> Bin('*', Bin('*', r, Bin('^', l, Bin('-', r, ONE))), d(l, v))
                        !lv -> Bin('*', Bin('*', n, Fn("ln", listOf(l))), d(r, v))
                        else -> Bin('*', n, Bin('+', Bin('*', d(r, v), Fn("ln", listOf(l))), Bin('/', Bin('*', r, d(l, v)), l)))
                    }
                }
            }
        }
        is Fn -> {
            if (n.args.size != 1) throw MathError("Can't differentiate ${n.name}() with ${n.args.size} inputs")
            val u = n.args[0]
            if (!hasVar(u, v)) ZERO
            else {
                val outer: Node = when (n.name) {
                    "sin" -> Fn("cos", listOf(u))
                    "cos" -> Neg(Fn("sin", listOf(u)))
                    "tan" -> Bin('/', ONE, Bin('^', Fn("cos", listOf(u)), Num(2.0)))
                    "sec" -> Bin('*', Fn("sec", listOf(u)), Fn("tan", listOf(u)))
                    "csc" -> Neg(Bin('*', Fn("csc", listOf(u)), Fn("cot", listOf(u))))
                    "cot" -> Neg(Bin('/', ONE, Bin('^', Fn("sin", listOf(u)), Num(2.0))))
                    "asin" -> Bin('/', ONE, Fn("sqrt", listOf(Bin('-', ONE, Bin('^', u, Num(2.0))))))
                    "acos" -> Neg(Bin('/', ONE, Fn("sqrt", listOf(Bin('-', ONE, Bin('^', u, Num(2.0)))))))
                    "atan" -> Bin('/', ONE, Bin('+', ONE, Bin('^', u, Num(2.0))))
                    "sinh" -> Fn("cosh", listOf(u))
                    "cosh" -> Fn("sinh", listOf(u))
                    "tanh" -> Bin('-', ONE, Bin('^', Fn("tanh", listOf(u)), Num(2.0)))
                    "ln" -> Bin('/', ONE, u)
                    "log" -> Bin('/', ONE, Bin('*', u, Num(Math.log(10.0))))
                    "log2" -> Bin('/', ONE, Bin('*', u, Num(Math.log(2.0))))
                    "sqrt" -> Bin('/', ONE, Bin('*', Num(2.0), Fn("sqrt", listOf(u))))
                    "cbrt" -> Bin('/', ONE, Bin('*', Num(3.0), Bin('^', Fn("cbrt", listOf(u)), Num(2.0))))
                    "exp" -> Fn("exp", listOf(u))
                    "abs" -> Fn("sign", listOf(u))
                    else -> throw MathError("Can't differentiate ${n.name}()")
                }
                Bin('*', outer, d(u, v))
            }
        }
    }

    // ---------- printing (re-parseable) ----------
    fun show(n: Node, parent: Int = 0): String = when (n) {
        is Num -> {
            val s = Fmt.plain(n.v)
            if (n.v < 0 && parent >= 2) "($s)" else s
        }
        is Var -> n.name
        is Neg -> {
            val s = "-" + show(n.x, 2)
            if (parent >= 2) "($s)" else s
        }
        is Pct -> show(n.x, 5) + "%"
        is Deg -> show(n.x, 5) + "°"
        is Fn -> n.name + "(" + n.args.joinToString(", ") { show(it, 0) } + ")"
        is Bin -> {
            val prec = when (n.op) { '+', '-' -> 1; '*', '/' -> 2; else -> 4 }
            val s = when (n.op) {
                '+' -> show(n.l, 1) + " + " + show(n.r, 1)
                '-' -> show(n.l, 1) + " - " + show(n.r, 2)
                '*' -> {
                    val coefStyle = n.l is Num && (n.l.v >= 0) &&
                        (n.r is Var || n.r is Fn || (n.r is Bin && n.r.op == '^' && n.r.l is Var))
                    if (coefStyle) show(n.l, 2) + show(n.r, 2) else show(n.l, 2) + "·" + show(n.r, 3)
                }
                '/' -> show(n.l, 2) + "/" + show(n.r, 3)
                else -> show(n.l, 5) + "^" + show(n.r, 4)
            }
            if (prec < parent) "($s)" else s
        }
    }

    // ---------- polynomials ----------
    /** Coefficients low→high of [n] as a polynomial in [v], or null if it isn't one. */
    fun toPoly(n: Node, v: String): DoubleArray? {
        if (!hasVar(n, v) && freeVars(n).isEmpty()) {
            return try { doubleArrayOf(eval(n, Env())) } catch (e: MathError) { null }
        }
        return when (n) {
            is Num -> doubleArrayOf(n.v)
            is Var -> if (n.name == v) doubleArrayOf(0.0, 1.0) else null
            is Neg -> toPoly(n.x, v)?.map { -it }?.toDoubleArray()
            is Bin -> {
                val a = toPoly(n.l, v) ?: return null
                val b = toPoly(n.r, v) ?: return null
                when (n.op) {
                    '+' -> padd(a, b, 1.0)
                    '-' -> padd(a, b, -1.0)
                    '*' -> pmul(a, b)
                    '/' -> if (b.size == 1 && b[0] != 0.0) a.map { it / b[0] }.toDoubleArray() else null
                    else -> {
                        if (b.size == 1 && b[0] == floor(b[0]) && b[0] >= 0 && b[0] <= 20) {
                            var res = doubleArrayOf(1.0)
                            repeat(b[0].toInt()) { res = pmul(res, a) }
                            res
                        } else null
                    }
                }
            }
            else -> null
        }
    }

    private fun padd(a: DoubleArray, b: DoubleArray, s: Double): DoubleArray {
        val r = DoubleArray(maxOf(a.size, b.size))
        for (i in a.indices) r[i] += a[i]
        for (i in b.indices) r[i] += s * b[i]
        return r
    }

    private fun pmul(a: DoubleArray, b: DoubleArray): DoubleArray {
        val r = DoubleArray(a.size + b.size - 1)
        for (i in a.indices) for (j in b.indices) r[i + j] += a[i] * b[j]
        return r
    }

    // ---------- antiderivative (closed forms only) ----------
    fun antiderivative(n: Node, v: String): Node? = a(simplify(n), v)?.let { simplify(it) }


    private fun polyNode(c: DoubleArray, v: String): Node {
        var out: Node? = null
        for (i in c.indices) {
            if (c[i] == 0.0) continue
            val xp: Node = when (i) { 0 -> Num(1.0); 1 -> Var(v); else -> Bin('^', Var(v), Num(i.toDouble())) }
            val t: Node = Bin('*', Num(c[i]), xp)
            out = if (out == null) t else Bin('+', out, t)
        }
        return out ?: ZERO
    }

    private fun quadDen(num: Node, q: DoubleArray, v: String): Node? {
        val a = q[2]; val b = q[1]; val c = q[0]
        val disc = b * b - 4 * a * c
        val x: Node = Bin('+', Bin('*', Num(2 * a), Var(v)), Num(b))
        return when {
            disc < -1e-12 -> {
                val k = Math.sqrt(-disc)
                Bin('*', num, Bin('*', Num(2.0 / k), Fn("atan", listOf(Bin('/', x, Num(k))))))
            }
            disc > 1e-12 -> {
                val k = Math.sqrt(disc)
                Bin('*', num, Bin('*', Num(1.0 / k), Fn("ln", listOf(Fn("abs", listOf(Bin('/', Bin('-', x, Num(k)), Bin('+', x, Num(k)))))))))
            }
            else -> Bin('*', num, Bin('/', Num(-2.0), x))
        }
    }

    /** ∫ P(x)·f(ax+b) dx for sin, cos, exp via repeated integration by parts. */
    private fun byParts(p: DoubleArray, f: Node, v: String): Node? {
        var kind = ""; var u: Node? = null
        if (f is Fn && f.args.size == 1 && (f.name == "sin" || f.name == "cos" || f.name == "exp")) { kind = f.name; u = f.args[0] }
        else if (f is Bin && f.op == '^' && f.l is Num && abs(f.l.v - E) < 1e-12) { kind = "exp"; u = f.r }
        if (u == null) return null
        val aa = linear(u, v)?.first ?: return null
        var cur = p
        var out: Node? = null
        var k = 0
        while (cur.any { it != 0.0 } && k < 25) {
            val j = k + 1
            val scale = Math.pow(aa, j.toDouble())
            val fk: Node = when (kind) {
                "exp" -> Bin('/', Fn("exp", listOf(u)), Num(scale))
                "sin" -> when (j % 4) {
                    1 -> Neg(Bin('/', Fn("cos", listOf(u)), Num(scale)))
                    2 -> Neg(Bin('/', Fn("sin", listOf(u)), Num(scale)))
                    3 -> Bin('/', Fn("cos", listOf(u)), Num(scale))
                    else -> Bin('/', Fn("sin", listOf(u)), Num(scale))
                }
                else -> when (j % 4) {
                    1 -> Bin('/', Fn("sin", listOf(u)), Num(scale))
                    2 -> Neg(Bin('/', Fn("cos", listOf(u)), Num(scale)))
                    3 -> Neg(Bin('/', Fn("sin", listOf(u)), Num(scale)))
                    else -> Bin('/', Fn("cos", listOf(u)), Num(scale))
                }
            }
            val t: Node = Bin('*', polyNode(cur, v), fk)
            out = if (out == null) t else if (k % 2 == 0) Bin('+', out, t) else Bin('-', out, t)
            cur = if (cur.size <= 1) doubleArrayOf(0.0) else DoubleArray(cur.size - 1) { cur[it + 1] * (it + 1) }
            k++
        }
        return out
    }

    private fun linear(n: Node, v: String): Pair<Double, Double>? {
        val p = toPoly(n, v) ?: return null
        if (p.size == 2 && p[1] != 0.0) return p[1] to p[0]
        return null
    }

    private fun div(x: Node, a: Double): Node = if (a == 1.0) x else Bin('/', x, Num(a))

    private fun a(n: Node, v: String): Node? {
        if (!hasVar(n, v)) return Bin('*', n, Var(v))
        when (n) {
            is Var -> return Bin('/', Bin('^', n, Num(2.0)), Num(2.0))
            is Neg -> return a(n.x, v)?.let { Neg(it) }
            is Bin -> {
                val l = n.l; val r = n.r
                when (n.op) {
                    '+', '-' -> {
                        val x = a(l, v) ?: return null
                        val y = a(r, v) ?: return null
                        return Bin(n.op, x, y)
                    }
                    '*' -> {
                        if (!hasVar(l, v)) return a(r, v)?.let { Bin('*', l, it) }
                        if (!hasVar(r, v)) return a(l, v)?.let { Bin('*', r, it) }
                        val pl = toPoly(l, v); val pr = toPoly(r, v)
                        if (pl != null && pr != null) {
                            val p = pmul(pl, pr)
                            var out: Node? = null
                            for (k in p.indices) {
                                if (p[k] == 0.0) continue
                                val t = Bin('/', Bin('*', Num(p[k]), Bin('^', Var(v), Num(k + 1.0))), Num(k + 1.0))
                                out = if (out == null) t else Bin('+', out, t)
                            }
                            return out ?: ZERO
                        }
                        if (pl != null) return byParts(pl, r, v)
                        if (pr != null) return byParts(pr, l, v)
                        return null
                    }
                    '/' -> {
                        if (!hasVar(r, v)) return a(l, v)?.let { Bin('/', it, r) }
                        if (!hasVar(l, v)) {
                            val q = toPoly(r, v)
                            if (q != null && q.size == 3 && q[2] != 0.0) return quadDen(l, q, v)
                            val lin = linear(r, v) ?: return null
                            return div(Bin('*', l, Fn("ln", listOf(Fn("abs", listOf(r))))), lin.first)
                        }
                        return null
                    }
                    '^' -> {
                        if (hasVar(l, v) && !hasVar(r, v) && r is Num) {
                            val lin = linear(l, v)
                            if (lin == null && l != Var(v)) return null
                            val aa = lin?.first ?: 1.0
                            return if (r.v == -1.0) div(Fn("ln", listOf(Fn("abs", listOf(l)))), aa)
                            else div(Bin('/', Bin('^', l, Num(r.v + 1)), Num(r.v + 1)), aa)
                        }
                        if (!hasVar(l, v) && hasVar(r, v) && l is Num && l.v > 0 && l.v != 1.0) {
                            val lin = linear(r, v) ?: return null
                            return if (abs(l.v - E) < 1e-12) div(Fn("exp", listOf(r)), lin.first)
                            else div(Bin('/', n, Num(Math.log(l.v))), lin.first)
                        }
                        return null
                    }
                }
                return null
            }
            is Fn -> {
                if (n.args.size != 1) return null
                val u = n.args[0]
                val lin = linear(u, v) ?: (if (u == Var(v)) (1.0 to 0.0) else null) ?: return null
                val aa = lin.first
                val res: Node = when (n.name) {
                    "sin" -> Neg(Fn("cos", listOf(u)))
                    "cos" -> Fn("sin", listOf(u))
                    "exp" -> Fn("exp", listOf(u))
                    "sinh" -> Fn("cosh", listOf(u))
                    "cosh" -> Fn("sinh", listOf(u))
                    "tan" -> Neg(Fn("ln", listOf(Fn("abs", listOf(Fn("cos", listOf(u)))))))
                    "sqrt" -> Bin('/', Bin('*', Num(2.0), Bin('^', u, Num(1.5))), Num(3.0))
                    "ln" -> Bin('-', Bin('*', u, Fn("ln", listOf(u))), u)
                    else -> return null
                }
                return div(res, aa)
            }
            else -> return null
        }
    }
}
