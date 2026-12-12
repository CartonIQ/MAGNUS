package com.cartoniq.magnus.engine

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.sqrt

typealias Mat = Array<DoubleArray>

object MatrixOps {
    fun identity(n: Int): Mat = Array(n) { i -> DoubleArray(n) { j -> if (i == j) 1.0 else 0.0 } }
    fun copy(a: Mat): Mat = Array(a.size) { a[it].copyOf() }
    fun rows(a: Mat) = a.size
    fun cols(a: Mat) = if (a.isEmpty()) 0 else a[0].size

    fun add(a: Mat, b: Mat, s: Double = 1.0): Mat {
        if (rows(a) != rows(b) || cols(a) != cols(b)) throw MathError("Matrices must be the same size")
        return Array(rows(a)) { i -> DoubleArray(cols(a)) { j -> a[i][j] + s * b[i][j] } }
    }

    fun scale(a: Mat, s: Double): Mat = Array(rows(a)) { i -> DoubleArray(cols(a)) { j -> a[i][j] * s } }

    fun mul(a: Mat, b: Mat): Mat {
        if (cols(a) != rows(b)) throw MathError("A has ${cols(a)} columns but B has ${rows(b)} rows")
        return Array(rows(a)) { i -> DoubleArray(cols(b)) { j -> var s = 0.0; for (k in 0 until cols(a)) s += a[i][k] * b[k][j]; s } }
    }

    fun transpose(a: Mat): Mat = Array(cols(a)) { j -> DoubleArray(rows(a)) { i -> a[i][j] } }

    fun trace(a: Mat): Double { square(a); var s = 0.0; for (i in a.indices) s += a[i][i]; return s }

    private fun square(a: Mat) { if (rows(a) != cols(a)) throw MathError("This needs a square matrix") }

    fun det(a: Mat): Double {
        square(a)
        val n = rows(a)
        val m = copy(a)
        var d = 1.0
        for (c in 0 until n) {
            var p = c
            for (r in c + 1 until n) if (abs(m[r][c]) > abs(m[p][c])) p = r
            if (abs(m[p][c]) < 1e-14) return 0.0
            if (p != c) { val t = m[p]; m[p] = m[c]; m[c] = t; d = -d }
            d *= m[c][c]
            for (r in c + 1 until n) {
                val f = m[r][c] / m[c][c]
                for (k in c until n) m[r][k] -= f * m[c][k]
            }
        }
        return d
    }

    fun inverse(a: Mat): Mat? {
        square(a)
        val n = rows(a)
        val m = Array(n) { i -> DoubleArray(2 * n) { j -> if (j < n) a[i][j] else if (j - n == i) 1.0 else 0.0 } }
        for (c in 0 until n) {
            var p = c
            for (r in c + 1 until n) if (abs(m[r][c]) > abs(m[p][c])) p = r
            if (abs(m[p][c]) < 1e-13) return null
            val t = m[p]; m[p] = m[c]; m[c] = t
            val pv = m[c][c]
            for (k in 0 until 2 * n) m[c][k] /= pv
            for (r in 0 until n) if (r != c) {
                val f = m[r][c]
                if (f != 0.0) for (k in 0 until 2 * n) m[r][k] -= f * m[c][k]
            }
        }
        return Array(n) { i -> DoubleArray(n) { j -> m[i][n + j] } }
    }

    /** Reduced row echelon form; returns the matrix and pivot columns. */
    fun rref(a: Mat, tol: Double = 1e-10): Pair<Mat, List<Int>> {
        val m = copy(a)
        val rn = rows(m); val cn = cols(m)
        val scaleRef = max(1.0, m.maxOfOrNull { row -> row.maxOfOrNull { abs(it) } ?: 0.0 } ?: 0.0)
        var r = 0
        val pivots = ArrayList<Int>()
        for (c in 0 until cn) {
            if (r >= rn) break
            var p = r
            for (i in r + 1 until rn) if (abs(m[i][c]) > abs(m[p][c])) p = i
            if (abs(m[p][c]) < tol * scaleRef) { for (i in r until rn) m[i][c] = 0.0; continue }
            val t = m[p]; m[p] = m[r]; m[r] = t
            val pv = m[r][c]
            for (k in 0 until cn) m[r][k] /= pv
            for (i in 0 until rn) if (i != r) {
                val f = m[i][c]
                if (f != 0.0) for (k in 0 until cn) m[i][k] -= f * m[r][k]
            }
            pivots.add(c); r++
        }
        for (row in m) for (k in row.indices) if (abs(row[k]) < 1e-12) row[k] = 0.0
        return Pair(m, pivots)
    }

    fun rank(a: Mat): Int = rref(a).second.size

    fun pow(a: Mat, n: Int): Mat {
        square(a)
        if (n < 0) { val inv = inverse(a) ?: throw MathError("Not invertible, so negative powers don't exist"); return pow(inv, -n) }
        var res = identity(rows(a)); var base = a; var e = n
        while (e > 0) { if (e and 1 == 1) res = mul(res, base); base = mul(base, base); e = e shr 1 }
        return res
    }

    /** Solve for x in a system given as an n×(n+1) augmented matrix. */
    fun solveAugmented(aug: Mat): DoubleArray? {
        val n = rows(aug)
        val (r, piv) = rref(aug, 1e-11)
        if (piv.size != n || piv.any { it >= n }) return null
        return DoubleArray(n) { r[it][n] }
    }

    fun solve(a: Mat, b: DoubleArray): DoubleArray? {
        square(a)
        val aug = Array(rows(a)) { i -> DoubleArray(cols(a) + 1) { j -> if (j < cols(a)) a[i][j] else b[i] } }
        return solveAugmented(aug)
    }

    /** Characteristic polynomial coefficients low→high (Faddeev–LeVerrier). */
    fun charPoly(a: Mat): DoubleArray {
        square(a)
        val n = rows(a)
        val c = DoubleArray(n + 1)
        c[n] = 1.0
        var m: Mat = Array(n) { DoubleArray(n) }
        for (k in 1..n) {
            val am = mul(a, m)
            for (i in 0 until n) am[i][i] += c[n - k + 1]
            m = am
            c[n - k] = -trace(mul(a, m)) / k
        }
        return c
    }

    fun eigenvalues(a: Mat): List<Cx> = PolyRoots.all(charPoly(a))

    fun eigenvector(a: Mat, lambda: Double): DoubleArray? {
        val n = rows(a)
        val b = Array(n) { i -> DoubleArray(n) { j -> a[i][j] - if (i == j) lambda else 0.0 } }
        val (r, piv) = rref(b, 1e-7)
        val free = (0 until n).firstOrNull { it !in piv } ?: return null
        val v = DoubleArray(n)
        v[free] = 1.0
        for ((row, pc) in piv.withIndex()) v[pc] = -r[row][free]
        val len = sqrt(v.sumOf { it * it })
        return DoubleArray(n) { v[it] / len }
    }

    // ---- vectors ----
    fun dot(a: DoubleArray, b: DoubleArray) = a.indices.sumOf { a[it] * b[it] }
    fun norm(a: DoubleArray) = sqrt(dot(a, a))
    fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
        a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0],
    )
    fun angleBetween(a: DoubleArray, b: DoubleArray): Double {
        val d = norm(a) * norm(b)
        if (d == 0.0) throw MathError("Angle with a zero vector is undefined")
        return acos((dot(a, b) / d).coerceIn(-1.0, 1.0))
    }
}
