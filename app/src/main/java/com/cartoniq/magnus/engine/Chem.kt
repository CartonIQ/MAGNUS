package com.cartoniq.magnus.engine

import java.math.BigInteger
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

class Element(val z: Int, val symbol: String, val name: String, val mass: Double, val massIsMassNumber: Boolean) {
    val category: String get() = Chem.category(z)
    val period: Int get() = Chem.position(z).first
    val group: Int? get() = Chem.position(z).second.takeIf { z !in 57..71 && z !in 89..103 }
}

object Chem {
    private const val DATA = "H,Hydrogen,1.008;He,Helium,4.0026;Li,Lithium,6.94;Be,Beryllium,9.0122;B,Boron,10.81;C,Carbon,12.011;" +
        "N,Nitrogen,14.007;O,Oxygen,15.999;F,Fluorine,18.998;Ne,Neon,20.180;Na,Sodium,22.990;Mg,Magnesium,24.305;" +
        "Al,Aluminium,26.982;Si,Silicon,28.085;P,Phosphorus,30.974;S,Sulfur,32.06;Cl,Chlorine,35.45;Ar,Argon,39.948;" +
        "K,Potassium,39.098;Ca,Calcium,40.078;Sc,Scandium,44.956;Ti,Titanium,47.867;V,Vanadium,50.942;Cr,Chromium,51.996;" +
        "Mn,Manganese,54.938;Fe,Iron,55.845;Co,Cobalt,58.933;Ni,Nickel,58.693;Cu,Copper,63.546;Zn,Zinc,65.38;" +
        "Ga,Gallium,69.723;Ge,Germanium,72.630;As,Arsenic,74.922;Se,Selenium,78.971;Br,Bromine,79.904;Kr,Krypton,83.798;" +
        "Rb,Rubidium,85.468;Sr,Strontium,87.62;Y,Yttrium,88.906;Zr,Zirconium,91.224;Nb,Niobium,92.906;Mo,Molybdenum,95.95;" +
        "Tc,Technetium,[98];Ru,Ruthenium,101.07;Rh,Rhodium,102.91;Pd,Palladium,106.42;Ag,Silver,107.87;Cd,Cadmium,112.41;" +
        "In,Indium,114.82;Sn,Tin,118.71;Sb,Antimony,121.76;Te,Tellurium,127.60;I,Iodine,126.90;Xe,Xenon,131.29;" +
        "Cs,Caesium,132.91;Ba,Barium,137.33;La,Lanthanum,138.91;Ce,Cerium,140.12;Pr,Praseodymium,140.91;Nd,Neodymium,144.24;" +
        "Pm,Promethium,[145];Sm,Samarium,150.36;Eu,Europium,151.96;Gd,Gadolinium,157.25;Tb,Terbium,158.93;Dy,Dysprosium,162.50;" +
        "Ho,Holmium,164.93;Er,Erbium,167.26;Tm,Thulium,168.93;Yb,Ytterbium,173.05;Lu,Lutetium,174.97;Hf,Hafnium,178.49;" +
        "Ta,Tantalum,180.95;W,Tungsten,183.84;Re,Rhenium,186.21;Os,Osmium,190.23;Ir,Iridium,192.22;Pt,Platinum,195.08;" +
        "Au,Gold,196.97;Hg,Mercury,200.59;Tl,Thallium,204.38;Pb,Lead,207.2;Bi,Bismuth,208.98;Po,Polonium,[209];" +
        "At,Astatine,[210];Rn,Radon,[222];Fr,Francium,[223];Ra,Radium,[226];Ac,Actinium,[227];Th,Thorium,232.04;" +
        "Pa,Protactinium,231.04;U,Uranium,238.03;Np,Neptunium,[237];Pu,Plutonium,[244];Am,Americium,[243];Cm,Curium,[247];" +
        "Bk,Berkelium,[247];Cf,Californium,[251];Es,Einsteinium,[252];Fm,Fermium,[257];Md,Mendelevium,[258];No,Nobelium,[259];" +
        "Lr,Lawrencium,[266];Rf,Rutherfordium,[267];Db,Dubnium,[268];Sg,Seaborgium,[269];Bh,Bohrium,[270];Hs,Hassium,[277];" +
        "Mt,Meitnerium,[278];Ds,Darmstadtium,[281];Rg,Roentgenium,[282];Cn,Copernicium,[285];Nh,Nihonium,[286];" +
        "Fl,Flerovium,[289];Mc,Moscovium,[290];Lv,Livermorium,[293];Ts,Tennessine,[294];Og,Oganesson,[294]"

    val elements: List<Element> = DATA.split(';').mapIndexed { i, s ->
        val p = s.split(',')
        val raw = p[2]
        val isMn = raw.startsWith("[")
        Element(i + 1, p[0], p[1], raw.trim('[', ']').toDouble(), isMn)
    }

    private val bySymbol = elements.associateBy { it.symbol }
    fun bySym(s: String): Element? = bySymbol[s]

    fun category(z: Int): String = when (z) {
        1, 6, 7, 8, 15, 16, 34 -> "Nonmetal"
        2, 10, 18, 36, 54, 86, 118 -> "Noble gas"
        3, 11, 19, 37, 55, 87 -> "Alkali metal"
        4, 12, 20, 38, 56, 88 -> "Alkaline earth metal"
        9, 17, 35, 53, 85, 117 -> "Halogen"
        5, 14, 32, 33, 51, 52 -> "Metalloid"
        13, 31, 49, 50, 81, 82, 83, 84, 113, 114, 115, 116 -> "Post-transition metal"
        in 57..71 -> "Lanthanide"
        in 89..103 -> "Actinide"
        else -> "Transition metal"
    }

    /** (row, column) in the periodic table drawing; lanthanides on row 8, actinides on row 9. */
    fun position(z: Int): Pair<Int, Int> = when {
        z == 1 -> 1 to 1
        z == 2 -> 1 to 18
        z in 3..4 -> 2 to z - 2
        z in 5..10 -> 2 to z + 8
        z in 11..12 -> 3 to z - 10
        z in 13..18 -> 3 to z
        z in 19..36 -> 4 to z - 18
        z in 37..54 -> 5 to z - 36
        z in 55..56 -> 6 to z - 54
        z in 57..71 -> 8 to z - 54
        z in 72..86 -> 6 to z - 68
        z in 87..88 -> 7 to z - 86
        z in 89..103 -> 9 to z - 86
        else -> 7 to z - 100
    }

    // ---------- formulas ----------
    fun parseFormula(f: String): Map<String, Double> {
        val s = f.trim().replace('·', '.').replace('•', '.').replace('*', '.').replace(" ", "")
        if (s.isEmpty()) throw MathError("Type a formula like H2SO4 or CuSO4.5H2O")
        val total = LinkedHashMap<String, Double>()
        for (part in s.split('.')) {
            if (part.isEmpty()) continue
            var i = 0
            var mult = 1.0
            val digits = StringBuilder()
            while (i < part.length && (part[i].isDigit())) { digits.append(part[i]); i++ }
            if (digits.isNotEmpty() && i < part.length) mult = digits.toString().toDouble() else i = 0
            val m = parseGroup(part.substring(i))
            for ((k, v) in m) total[k] = (total[k] ?: 0.0) + v * mult
        }
        return total
    }

    private fun parseGroup(s: String): Map<String, Double> {
        var pos = 0
        fun readInt(): Double? {
            val st = pos
            while (pos < s.length && s[pos].isDigit()) pos++
            return if (pos > st) s.substring(st, pos).toDouble() else null
        }
        fun group(close: Char?): Map<String, Double> {
            val m = LinkedHashMap<String, Double>()
            while (pos < s.length) {
                val c = s[pos]
                when {
                    c == '(' || c == '[' -> {
                        pos++
                        val inner = group(if (c == '(') ')' else ']')
                        val k = readInt() ?: 1.0
                        for ((e, n) in inner) m[e] = (m[e] ?: 0.0) + n * k
                    }
                    c == ')' || c == ']' -> {
                        if (close == null) throw MathError("Unmatched $c")
                        pos++
                        return m
                    }
                    c.isUpperCase() -> {
                        val st = pos
                        pos++
                        while (pos < s.length && s[pos].isLowerCase()) pos++
                        val sym = s.substring(st, pos)
                        if (bySymbol[sym] == null) {
                            // try just the first letter (e.g. "Co" vs "CO" handled by case; "Hx" -> error)
                            throw MathError("'$sym' isn't an element symbol")
                        }
                        val k = readInt() ?: 1.0
                        m[sym] = (m[sym] ?: 0.0) + k
                    }
                    else -> throw MathError("Unexpected '$c' in formula")
                }
            }
            if (close != null) throw MathError("Missing $close")
            return m
        }
        return group(null)
    }

    fun molarMass(counts: Map<String, Double>): Double = counts.entries.sumOf { (bySymbol[it.key]!!.mass) * it.value }

    // ---------- electron configuration ----------
    private val ORDER = listOf("1s", "2s", "2p", "3s", "3p", "4s", "3d", "4p", "5s", "4d", "5p", "6s", "4f", "5d", "6p", "7s", "5f", "6d", "7p")
    private fun cap(o: String) = when (o[1]) { 's' -> 2; 'p' -> 6; 'd' -> 10; else -> 14 }
    private val EXC = mapOf(
        24 to mapOf("4s" to 1, "3d" to 5), 29 to mapOf("4s" to 1, "3d" to 10), 41 to mapOf("5s" to 1, "4d" to 4),
        42 to mapOf("5s" to 1, "4d" to 5), 44 to mapOf("5s" to 1, "4d" to 7), 45 to mapOf("5s" to 1, "4d" to 8),
        46 to mapOf("5s" to 0, "4d" to 10), 47 to mapOf("5s" to 1, "4d" to 10), 57 to mapOf("6s" to 2, "5d" to 1, "4f" to 0),
        58 to mapOf("6s" to 2, "4f" to 1, "5d" to 1), 64 to mapOf("6s" to 2, "4f" to 7, "5d" to 1),
        78 to mapOf("6s" to 1, "5d" to 9), 79 to mapOf("6s" to 1, "5d" to 10), 89 to mapOf("7s" to 2, "6d" to 1, "5f" to 0),
        90 to mapOf("7s" to 2, "6d" to 2, "5f" to 0), 91 to mapOf("7s" to 2, "5f" to 2, "6d" to 1),
        92 to mapOf("7s" to 2, "5f" to 3, "6d" to 1), 93 to mapOf("7s" to 2, "5f" to 4, "6d" to 1),
        96 to mapOf("7s" to 2, "5f" to 7, "6d" to 1), 103 to mapOf("7s" to 2, "5f" to 14, "7p" to 1, "6d" to 0),
    )

    private fun occupancy(z: Int): Map<String, Int> {
        val occ = LinkedHashMap<String, Int>()
        var left = z
        for (o in ORDER) { val e = minOf(left, cap(o)); occ[o] = e; left -= e; if (left == 0) break }
        EXC[z]?.forEach { (o, n) -> occ[o] = n }
        return occ
    }

    fun electronConfig(z: Int): String {
        val occ = occupancy(z)
        val nobles = listOf(2 to "He", 10 to "Ne", 18 to "Ar", 36 to "Kr", 54 to "Xe", 86 to "Rn")
        val core = nobles.lastOrNull { it.first < z }
        val coreOcc = core?.let { occupancy(it.first) } ?: emptyMap()
        val keys = occ.keys.filter { (occ[it] ?: 0) > 0 && (coreOcc[it] ?: 0) == 0 }
            .sortedWith(compareBy({ it[0].digitToInt() }, { "spdf".indexOf(it[1]) }))
        val body = keys.joinToString(" ") { it + "^" + occ[it] }
        val pretty = body.replace(Regex("\\^(\\d+)")) { m -> m.groupValues[1].map { d -> "⁰¹²³⁴⁵⁶⁷⁸⁹"[d - '0'] }.joinToString("") }
        return if (core != null) "[${core.second}] $pretty" else pretty
    }

    // ---------- equation balancer ----------
    private class Q(val n: BigInteger, val d: BigInteger = BigInteger.ONE) {
        companion object { fun of(n: Long) = Q(BigInteger.valueOf(n)) }
        fun norm(): Q {
            var nn = n; var dd = d
            if (dd.signum() < 0) { nn = nn.negate(); dd = dd.negate() }
            val g = nn.gcd(dd)
            return if (g.signum() == 0 || g == BigInteger.ONE) Q(nn, dd) else Q(nn / g, dd / g)
        }
        operator fun minus(o: Q) = Q(n * o.d - o.n * d, d * o.d).norm()
        operator fun times(o: Q) = Q(n * o.n, d * o.d).norm()
        operator fun div(o: Q) = Q(n * o.d, d * o.n).norm()
        fun isZero() = n.signum() == 0
    }

    fun balance(equation: String): String {
        val sides = equation.replace("→", "->").replace("=", "->").replace("⇌", "->").split("->")
        if (sides.size != 2) throw MathError("Write it like: Fe + O2 -> Fe2O3")
        fun species(s: String) = s.split('+').map { it.trim() }.filter { it.isNotEmpty() }
        val left = species(sides[0]); val right = species(sides[1])
        if (left.isEmpty() || right.isEmpty()) throw MathError("Both sides need at least one substance")
        val all = left + right
        val comps = all.map { parseFormula(it) }
        val elems = comps.flatMap { it.keys }.distinct()
        val rows = elems.size; val cols = all.size
        val m = Array(rows) { r -> Array(cols) { c ->
            val cnt = comps[c][elems[r]] ?: 0.0
            Q.of(Math.round(cnt) * (if (c < left.size) 1 else -1))
        } }
        // reduced row echelon over rationals
        var row = 0
        val pivots = ArrayList<Int>()
        for (c in 0 until cols) {
            if (row >= rows) break
            var p = -1
            for (r in row until rows) if (!m[r][c].isZero()) { p = r; break }
            if (p < 0) continue
            val t = m[p]; m[p] = m[row]; m[row] = t
            val pv = m[row][c]
            for (k in 0 until cols) m[row][k] = m[row][k] / pv
            for (r in 0 until rows) if (r != row && !m[r][c].isZero()) {
                val f = m[r][c]
                for (k in 0 until cols) m[r][k] = m[r][k] - f * m[row][k]
            }
            pivots.add(c); row++
        }
        val free = (0 until cols).filter { it !in pivots }
        if (free.isEmpty()) throw MathError("These can't be balanced. Check the formulas.")
        if (free.size > 1) throw MathError("More than one balanced answer exists (the substances can react in independent ways).")
        val f = free[0]
        val sol = Array(cols) { Q.of(0) }
        sol[f] = Q.of(1)
        for ((r, pc) in pivots.withIndex()) sol[pc] = Q.of(0) - m[r][f]
        var lcm = BigInteger.ONE
        for (q in sol) lcm = lcm / lcm.gcd(q.d) * q.d
        val ints = sol.map { (it.n * lcm / it.d) }
        if (ints.all { it.signum() <= 0 }) { /* flip */ }
        val sign = if (ints.any { it.signum() < 0 } && ints.all { it.signum() <= 0 }) -1 else 1
        val fin = ints.map { it.multiply(BigInteger.valueOf(sign.toLong())) }
        if (fin.any { it.signum() <= 0 }) throw MathError("These can't be balanced with whole positive numbers. Check the formulas.")
        var g = BigInteger.ZERO
        for (x in fin) g = g.gcd(x)
        val res = fin.map { it / g }
        fun term(i: Int) = (if (res[i] == BigInteger.ONE) "" else res[i].toString() + " ") + all[i]
        return left.indices.joinToString(" + ") { term(it) } + " → " + right.indices.joinToString(" + ") { term(left.size + it) }
    }

    // ---------- solutions & acids ----------
    fun pH(hConc: Double): Double { if (hConc <= 0) throw MathError("Concentration must be above 0"); return -log10(hConc) }

    /** Weak acid HA with initial concentration c and Ka: [H+] from x² / (c − x) = Ka. */
    fun weakAcidH(c: Double, ka: Double): Double {
        if (c <= 0 || ka <= 0) throw MathError("Concentration and Ka must be above 0")
        return (-ka + sqrt(ka * ka + 4 * ka * c)) / 2
    }

    fun hendersonHasselbalch(pKa: Double, base: Double, acid: Double): Double {
        if (base <= 0 || acid <= 0) throw MathError("Both concentrations must be above 0")
        return pKa + log10(base / acid)
    }

    const val R_GAS = 8.314462618
    fun kelvin(c: Double) = c + 273.15
    fun pow10(x: Double) = 10.0.pow(x)
    fun nearly(a: Double, b: Double) = abs(a - b) < 1e-9
}
