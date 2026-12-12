package com.cartoniq.magnus.ui.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.Physics
import com.cartoniq.magnus.engine.Triangle
import com.cartoniq.magnus.ui.components.BlankInput
import com.cartoniq.magnus.ui.components.Chips
import com.cartoniq.magnus.ui.components.F
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.Out
import com.cartoniq.magnus.ui.components.Panel
import com.cartoniq.magnus.ui.components.TabbedTool
import com.cartoniq.magnus.ui.components.V
import com.cartoniq.magnus.viewmodel.AppViewModel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private fun num(x: Double) = Fmt.num(x, 10)
private fun eng(x: Double, unit: String) = Fmt.eng(x, unit, 5)

// ====================================================================== ENGINEERING

@Composable
fun EngineeringScreen(vm: AppViewModel) {
    TabbedTool(listOf("Ohm & power", "Series / parallel", "Voltage divider", "Reactance & resonance", "Filter time constant", "Decibels", "3-phase power"), "engineering") { tab ->
        when (tab) {
            0 -> Panel(
                vm, "engineering-ohm",
                listOf(
                    F("v", "Voltage V", "12", suffix = "V", optional = true), F("i", "Current I", "", suffix = "A", optional = true),
                    F("r", "Resistance R", "470", suffix = "Ω", optional = true), F("p", "Power P", "", suffix = "W", optional = true),
                ),
                { v ->
                    val volt = v.dn("v"); val cur = v.dn("i"); val res = v.dn("r"); val pow = v.dn("p")
                    if (listOf(volt, cur, res, pow).count { it != null } != 2) throw MathError("Fill in exactly two boxes and leave two blank")
                    val (vv, ii, rr, pp) = when {
                        volt != null && cur != null -> { if (cur == 0.0) throw MathError("Current can't be 0"); listOf(volt, cur, volt / cur, volt * cur) }
                        volt != null && res != null -> { if (res == 0.0) throw MathError("Resistance can't be 0"); listOf(volt, volt / res, res, volt * volt / res) }
                        volt != null && pow != null -> { if (volt == 0.0) throw MathError("Voltage can't be 0"); listOf(volt, pow / volt, volt * volt / pow, pow) }
                        cur != null && res != null -> listOf(cur * res, cur, res, cur * cur * res)
                        cur != null && pow != null -> { if (cur == 0.0) throw MathError("Current can't be 0"); listOf(pow / cur, cur, pow / (cur * cur), pow) }
                        else -> { if (res!! <= 0 || pow!! < 0) throw MathError("Resistance must be above 0 and power can't be negative"); listOf(sqrt(pow * res), sqrt(pow / res), res, pow) }
                    }
                    listOf(Out("Voltage", eng(vv, "V"), true), Out("Current", eng(ii, "A")), Out("Resistance", eng(rr, "Ω")), Out("Power", eng(pp, "W")))
                },
                summary = { v -> "Ohm's law with ${listOf("v", "i", "r", "p").filter { v.dn(it) != null }.joinToString(" and ")}" },
            )
            1 -> Panel(
                vm, "engineering-combine",
                listOf(
                    F("t", "", "0", opts = listOf("Resistors (Ω)", "Capacitors (F)", "Inductors (H)")),
                    F("list", "Values (commas, or write 4.7k, 100n …)", "100, 220, 330", text = true),
                ),
                { v ->
                    val vals = parseEng(v.s("list").ifBlank { throw BlankInput() })
                    val cap = v.i("t") == 1
                    val unit = arrayOf("Ω", "F", "H")[v.i("t").coerceIn(0, 2)]
                    if (vals.any { it <= 0 }) throw MathError("Values must be above 0")
                    val ser = vals.sum(); val par = 1 / vals.sumOf { 1 / it }
                    if (cap) listOf(Out("Series", eng(par, unit), true), Out("Parallel", eng(ser, unit)), Out("Values used", vals.size.toString()))
                    else listOf(Out("Series", eng(ser, unit), true), Out("Parallel", eng(par, unit)), Out("Values used", vals.size.toString()))
                },
                summary = { v -> "Combine ${v.s("list")}" },
                extra = { _, _ -> Hint("Suffixes: p n µ(u) m k M G, for example 4.7k = 4700. Capacitors in parallel add up, in series they combine like resistors in parallel.") },
            )
            2 -> Panel(
                vm, "engineering-divider",
                listOf(F("vin", "Input voltage", "5", suffix = "V"), F("r1", "R1 (top)", "10k", suffix = "Ω", text = true), F("r2", "R2 (bottom)", "10k", suffix = "Ω", text = true)),
                { v ->
                    val vin = v.d("vin"); val r1 = parseEng(v.s("r1").ifBlank { throw BlankInput() }).first(); val r2 = parseEng(v.s("r2").ifBlank { throw BlankInput() }).first()
                    if (r1 + r2 <= 0) throw MathError("Resistors must add up to more than 0")
                    val vout = vin * r2 / (r1 + r2); val i = vin / (r1 + r2)
                    listOf(Out("Output voltage", eng(vout, "V"), true), Out("Current through both", eng(i, "A")), Out("Power in R1", eng(i * i * r1, "W")), Out("Power in R2", eng(i * i * r2, "W")), Out("Ratio Vout / Vin", num(r2 / (r1 + r2))))
                },
                summary = { v -> "Divider ${v.s("vin")} V, ${v.s("r1")} and ${v.s("r2")}" },
            )
            3 -> Panel(
                vm, "engineering-rlc",
                listOf(
                    F("f", "Frequency", "1000", suffix = "Hz"), F("r", "Resistance R", "100", suffix = "Ω", text = true),
                    F("l", "Inductance L", "10m", suffix = "H", text = true), F("c", "Capacitance C", "1u", suffix = "F", text = true),
                ),
                { v ->
                    val f = v.pos("f"); val r = parseEng(v.s("r").ifBlank { throw BlankInput() }).first()
                    val l = parseEng(v.s("l").ifBlank { throw BlankInput() }).first(); val c = parseEng(v.s("c").ifBlank { throw BlankInput() }).first()
                    if (r < 0 || l <= 0 || c <= 0) throw MathError("R can't be negative, and L and C must be above 0")
                    val w = 2 * PI * f
                    val xl = w * l; val xc = 1 / (w * c); val x = xl - xc
                    val z = sqrt(r * r + x * x)
                    val f0 = 1 / (2 * PI * sqrt(l * c))
                    val rows = arrayListOf(
                        Out("Series RLC impedance |Z|", eng(z, "Ω"), true), Out("Phase angle", num(Math.toDegrees(atan2(x, r))) + "°"),
                        Out("Inductive reactance XL", eng(xl, "Ω")), Out("Capacitive reactance XC", eng(xc, "Ω")), Out("Resonant frequency f₀", eng(f0, "Hz")),
                    )
                    if (r > 0) rows.add(Out("Quality factor Q (series)", num(sqrt(l / c) / r)))
                    rows
                },
                summary = { v -> "RLC at ${v.s("f")} Hz" },
            )
            4 -> Panel(
                vm, "engineering-rc",
                listOf(F("r", "Resistance R", "10k", suffix = "Ω", text = true), F("c", "Capacitance C", "100n", suffix = "F", text = true)),
                { v ->
                    val r = parseEng(v.s("r").ifBlank { throw BlankInput() }).first(); val c = parseEng(v.s("c").ifBlank { throw BlankInput() }).first()
                    if (r <= 0 || c <= 0) throw MathError("R and C must be above 0")
                    val tau = r * c
                    listOf(
                        Out("Time constant τ = RC", eng(tau, "s"), true), Out("Cut-off frequency 1/(2πRC)", eng(1 / (2 * PI * tau), "Hz")),
                        Out("Time to 63% charge", eng(tau, "s")), Out("Time to 95% (3τ)", eng(3 * tau, "s")), Out("Time to 99% (5τ)", eng(5 * tau, "s")),
                    )
                },
                summary = { v -> "RC ${v.s("r")} Ω and ${v.s("c")} F" },
            )
            5 -> Panel(
                vm, "engineering-db",
                listOf(
                    F("m", "", "0", opts = listOf("Power ratio → dB", "Voltage ratio → dB", "dB → power ratio", "dB → voltage ratio", "mW → dBm", "dBm → mW")),
                    F("x", "Value", "2"),
                ),
                { v ->
                    val x = v.d("x")
                    when (v.i("m")) {
                        0 -> { if (x <= 0) throw MathError("Ratio must be above 0"); listOf(Out("Decibels", num(10 * log10(x)) + " dB", true)) }
                        1 -> { if (x <= 0) throw MathError("Ratio must be above 0"); listOf(Out("Decibels", num(20 * log10(x)) + " dB", true)) }
                        2 -> listOf(Out("Power ratio", num(10.0.pow(x / 10)), true))
                        3 -> listOf(Out("Voltage ratio", num(10.0.pow(x / 20)), true))
                        4 -> { if (x <= 0) throw MathError("Power must be above 0"); listOf(Out("dBm", num(10 * log10(x)) + " dBm", true)) }
                        else -> listOf(Out("Power", num(10.0.pow(x / 10)) + " mW", true))
                    }
                },
                summary = { v -> "Decibel conversion of ${v.s("x")}" },
            )
            else -> Panel(
                vm, "engineering-3phase",
                listOf(F("v", "Line-to-line voltage", "415", suffix = "V"), F("i", "Line current", "20", suffix = "A"), F("pf", "Power factor (0 to 1)", "0.85")),
                { v ->
                    val pf = v.d("pf"); if (pf < 0 || pf > 1) throw MathError("Power factor must be between 0 and 1")
                    val s = sqrt(3.0) * v.pos("v") * v.pos("i"); val p = s * pf
                    listOf(Out("Real power P", eng(p, "W"), true), Out("Apparent power S", eng(s, "VA")), Out("Reactive power Q", eng(sqrt(maxOf(0.0, s * s - p * p)), "var")))
                },
                summary = { v -> "3-phase ${v.s("v")} V, ${v.s("i")} A" },
            )
        }
    }
}

/** Parses "100, 4.7k, 22n" into numbers. Suffixes: p n u µ m k M G (M is mega). */
private fun parseEng(text: String): List<Double> {
    val items = text.split(',', ';', ' ', '\n').map { it.trim() }.filter { it.isNotEmpty() }
    if (items.isEmpty()) throw BlankInput()
    return items.map { raw ->
        val last = raw.last()
        val mult = when (last) { 'p' -> 1e-12; 'n' -> 1e-9; 'u', 'µ' -> 1e-6; 'm' -> 1e-3; 'k', 'K' -> 1e3; 'M' -> 1e6; 'G' -> 1e9; else -> 1.0 }
        val body = if (mult != 1.0) raw.dropLast(1) else raw
        val n = try { com.cartoniq.magnus.engine.evaluate(body.ifEmpty { "1" }) } catch (e: MathError) { throw MathError("'$raw' isn't a value") }
        n * mult
    }
}

// ====================================================================== GEOMETRY

private class Spec(val fields: List<F>, val calc: (V) -> List<Out>)

private fun shape2d(name: String): Spec = when (name) {
    "Circle" -> Spec(listOf(F("r", "Radius", "5"))) { v -> val r = v.pos("r"); listOf(Out("Area", num(PI * r * r), true), Out("Circumference", num(2 * PI * r)), Out("Diameter", num(2 * r))) }
    "Rectangle" -> Spec(listOf(F("w", "Width", "8"), F("h", "Height", "5"))) { v ->
        val w = v.pos("w"); val h = v.pos("h"); listOf(Out("Area", num(w * h), true), Out("Perimeter", num(2 * (w + h))), Out("Diagonal", num(sqrt(w * w + h * h))))
    }
    "Square" -> Spec(listOf(F("a", "Side", "6"))) { v -> val a = v.pos("a"); listOf(Out("Area", num(a * a), true), Out("Perimeter", num(4 * a)), Out("Diagonal", num(a * sqrt(2.0)))) }
    "Triangle" -> Spec(listOf(F("b", "Base", "10"), F("h", "Height", "6"))) { v -> listOf(Out("Area", num(0.5 * v.pos("b") * v.pos("h")), true)) }
    "Parallelogram" -> Spec(listOf(F("b", "Base", "9"), F("h", "Height", "4"), F("s", "Slanted side (optional)", "", optional = true))) { v ->
        val rows = arrayListOf(Out("Area", num(v.pos("b") * v.pos("h")), true))
        v.dn("s")?.let { rows.add(Out("Perimeter", num(2 * (v.pos("b") + it)))) }
        rows
    }
    "Trapezoid" -> Spec(listOf(F("a", "Parallel side a", "6"), F("b", "Parallel side b", "10"), F("h", "Height", "4"))) { v ->
        listOf(Out("Area", num((v.pos("a") + v.pos("b")) / 2 * v.pos("h")), true), Out("Mid-segment", num((v.pos("a") + v.pos("b")) / 2)))
    }
    "Rhombus" -> Spec(listOf(F("p", "Diagonal 1", "8"), F("q", "Diagonal 2", "6"))) { v ->
        val p = v.pos("p"); val q = v.pos("q"); val s = sqrt(p * p + q * q) / 2
        listOf(Out("Area", num(p * q / 2), true), Out("Side", num(s)), Out("Perimeter", num(4 * s)))
    }
    "Ellipse" -> Spec(listOf(F("a", "Semi-axis a", "6"), F("b", "Semi-axis b", "4"))) { v ->
        val a = v.pos("a"); val b = v.pos("b"); val h = ((a - b) / (a + b)).pow(2)
        listOf(Out("Area", num(PI * a * b), true), Out("Perimeter (Ramanujan approximation)", num(PI * (a + b) * (1 + 3 * h / (10 + sqrt(4 - 3 * h))))))
    }
    "Regular polygon" -> Spec(listOf(F("n", "Number of sides", "6"), F("s", "Side length", "4"))) { v ->
        val n = v.int("n"); val s = v.pos("s"); if (n < 3) throw MathError("A polygon needs at least 3 sides")
        val ap = s / (2 * tan(PI / n))
        listOf(Out("Area", num(n * s * ap / 2), true), Out("Perimeter", num(n * s)), Out("Apothem", num(ap)), Out("Circumradius", num(s / (2 * sin(PI / n)))), Out("Each interior angle", num((n - 2) * 180.0 / n) + "°"))
    }
    "Sector" -> Spec(listOf(F("r", "Radius", "6"), F("a", "Angle (degrees)", "60"))) { v ->
        val r = v.pos("r"); val a = v.pos("a"); if (a > 360) throw MathError("Angle must be 360° or less")
        listOf(Out("Sector area", num(PI * r * r * a / 360), true), Out("Arc length", num(2 * PI * r * a / 360)), Out("Perimeter", num(2 * r + 2 * PI * r * a / 360)))
    }
    else -> Spec(listOf(F("R", "Outer radius", "8"), F("r", "Inner radius", "5"))) { v ->
        val big = v.pos("R"); val small = v.pos("r"); if (small >= big) throw MathError("Inner radius must be smaller")
        listOf(Out("Ring area", num(PI * (big * big - small * small)), true), Out("Outer circumference", num(2 * PI * big)), Out("Inner circumference", num(2 * PI * small)))
    }
}

private fun shape3d(name: String): Spec = when (name) {
    "Sphere" -> Spec(listOf(F("r", "Radius", "5"))) { v -> val r = v.pos("r"); listOf(Out("Volume", num(4.0 / 3 * PI * r.pow(3)), true), Out("Surface area", num(4 * PI * r * r))) }
    "Hemisphere" -> Spec(listOf(F("r", "Radius", "5"))) { v -> val r = v.pos("r"); listOf(Out("Volume", num(2.0 / 3 * PI * r.pow(3)), true), Out("Curved surface", num(2 * PI * r * r)), Out("Total surface", num(3 * PI * r * r))) }
    "Cylinder" -> Spec(listOf(F("r", "Radius", "3"), F("h", "Height", "10"))) { v ->
        val r = v.pos("r"); val h = v.pos("h"); listOf(Out("Volume", num(PI * r * r * h), true), Out("Curved surface", num(2 * PI * r * h)), Out("Total surface", num(2 * PI * r * (r + h))))
    }
    "Cone" -> Spec(listOf(F("r", "Radius", "3"), F("h", "Height", "4"))) { v ->
        val r = v.pos("r"); val h = v.pos("h"); val l = sqrt(r * r + h * h)
        listOf(Out("Volume", num(PI * r * r * h / 3), true), Out("Slant height", num(l)), Out("Curved surface", num(PI * r * l)), Out("Total surface", num(PI * r * (r + l))))
    }
    "Cube" -> Spec(listOf(F("a", "Side", "4"))) { v -> val a = v.pos("a"); listOf(Out("Volume", num(a.pow(3)), true), Out("Surface area", num(6 * a * a)), Out("Space diagonal", num(a * sqrt(3.0)))) }
    "Cuboid" -> Spec(listOf(F("l", "Length", "5"), F("w", "Width", "4"), F("h", "Height", "3"))) { v ->
        val l = v.pos("l"); val w = v.pos("w"); val h = v.pos("h")
        listOf(Out("Volume", num(l * w * h), true), Out("Surface area", num(2 * (l * w + w * h + l * h))), Out("Space diagonal", num(sqrt(l * l + w * w + h * h))))
    }
    "Square pyramid" -> Spec(listOf(F("a", "Base side", "6"), F("h", "Height", "4"))) { v ->
        val a = v.pos("a"); val h = v.pos("h"); val sl = sqrt(h * h + a * a / 4)
        listOf(Out("Volume", num(a * a * h / 3), true), Out("Slant height", num(sl)), Out("Surface area", num(a * a + 2 * a * sl)))
    }
    "Torus" -> Spec(listOf(F("R", "Distance to tube centre R", "6"), F("r", "Tube radius r", "2"))) { v ->
        val big = v.pos("R"); val small = v.pos("r")
        listOf(Out("Volume", num(2 * PI * PI * big * small * small), true), Out("Surface area", num(4 * PI * PI * big * small)))
    }
    else -> Spec(listOf(F("a", "Semi-axis a", "5"), F("b", "Semi-axis b", "3"), F("c", "Semi-axis c", "2"))) { v -> listOf(Out("Volume", num(4.0 / 3 * PI * v.pos("a") * v.pos("b") * v.pos("c")), true)) }
}

@Composable
fun GeometryScreen(vm: AppViewModel) {
    TabbedTool(listOf("2D shapes", "3D solids", "Triangle solver", "Coordinates"), "geometry") { tab ->
        when (tab) {
            0 -> {
                val names = listOf("Circle", "Rectangle", "Square", "Triangle", "Parallelogram", "Trapezoid", "Rhombus", "Ellipse", "Regular polygon", "Sector", "Ring")
                var sel by rememberSaveable { mutableStateOf(0) }
                Chips(names, sel, { sel = it }, Modifier.fillMaxWidth())
                val s = shape2d(names[sel])
                Panel(vm, "geometry-2d-${names[sel]}", s.fields, s.calc, summary = { v -> names[sel] + " " + s.fields.joinToString(", ") { f -> v.s(f.key) } })
            }
            1 -> {
                val names = listOf("Sphere", "Hemisphere", "Cylinder", "Cone", "Cube", "Cuboid", "Square pyramid", "Torus", "Ellipsoid")
                var sel by rememberSaveable { mutableStateOf(0) }
                Chips(names, sel, { sel = it }, Modifier.fillMaxWidth())
                val s = shape3d(names[sel])
                Panel(vm, "geometry-3d-${names[sel]}", s.fields, s.calc, summary = { v -> names[sel] + " " + s.fields.joinToString(", ") { f -> v.s(f.key) } })
            }
            2 -> TriangleTab(vm)
            else -> Panel(
                vm, "geometry-coords",
                listOf(
                    F("x1", "Point 1: x", "1"), F("y1", "Point 1: y", "2"), F("x2", "Point 2: x", "7"), F("y2", "Point 2: y", "10"),
                    F("x3", "Point 3: x (optional)", "", optional = true), F("y3", "Point 3: y (optional)", "", optional = true),
                ),
                { v ->
                    val x1 = v.d("x1"); val y1 = v.d("y1"); val x2 = v.d("x2"); val y2 = v.d("y2")
                    val rows = arrayListOf(Out("Distance", num(sqrt((x2 - x1).pow(2) + (y2 - y1).pow(2))), true), Out("Midpoint", "(${num((x1 + x2) / 2)}, ${num((y1 + y2) / 2)})"))
                    if (x1 == x2) {
                        rows.add(Out("Slope", "undefined (vertical line)")); rows.add(Out("Line", "x = ${num(x1)}"))
                    } else {
                        val m = (y2 - y1) / (x2 - x1); val b = y1 - m * x1
                        rows.add(Out("Slope", num(m))); rows.add(Out("Line", "y = ${num(m)}x " + (if (b < 0) "− " else "+ ") + num(abs(b))))
                        rows.add(Out("Angle of the line", num(Math.toDegrees(atan2(y2 - y1, x2 - x1))) + "°"))
                    }
                    val x3 = v.dn("x3"); val y3 = v.dn("y3")
                    if (x3 != null && y3 != null) {
                        val area = abs(x1 * (y2 - y3) + x2 * (y3 - y1) + x3 * (y1 - y2)) / 2
                        val d12 = sqrt((x2 - x1).pow(2) + (y2 - y1).pow(2)); val d23 = sqrt((x3 - x2).pow(2) + (y3 - y2).pow(2)); val d31 = sqrt((x1 - x3).pow(2) + (y1 - y3).pow(2))
                        rows.add(Out("Triangle of the 3 points", "")); rows.add(Out("Area", num(area))); rows.add(Out("Perimeter", num(d12 + d23 + d31)))
                        rows.add(Out("Centroid", "(${num((x1 + x2 + x3) / 3)}, ${num((y1 + y2 + y3) / 3)})"))
                    }
                    rows
                },
                summary = { v -> "Points (${v.s("x1")}, ${v.s("y1")}) and (${v.s("x2")}, ${v.s("y2")})" },
            )
        }
    }
}

@Composable
private fun TriangleTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("3 sides", "2 sides + angle between", "2 angles + side"), mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    val fields = when (mode) {
        0 -> listOf(F("a", "Side a", "3"), F("b", "Side b", "4"), F("c", "Side c", "5"))
        1 -> listOf(F("a", "Side a", "7"), F("b", "Side b", "9"), F("C", "Angle C between a and b (degrees)", "40"))
        else -> listOf(F("A", "Angle A (degrees)", "50"), F("B", "Angle B (degrees)", "60"), F("c", "Side c, opposite the third angle", "8"))
    }
    Panel(
        vm, "geometry-triangle-$mode", fields,
        { v ->
            val t = when (mode) {
                0 -> Triangle.sss(v.d("a"), v.d("b"), v.d("c"))
                1 -> Triangle.sas(v.d("a"), v.d("b"), v.d("C"))
                else -> Triangle.asa(v.d("A"), v.d("B"), v.d("c"))
            }
            val p = t.a + t.b + t.c
            val kind = when {
                abs(t.a - t.b) < 1e-9 * t.a && abs(t.b - t.c) < 1e-9 * t.a -> "Equilateral"
                abs(t.a - t.b) < 1e-9 * t.a || abs(t.b - t.c) < 1e-9 * t.a || abs(t.a - t.c) < 1e-9 * t.a -> "Isosceles"
                else -> "Scalene"
            } + ", " + when {
                maxOf(t.angA, t.angB, t.angC) > 90 + 1e-9 -> "obtuse"
                abs(maxOf(t.angA, t.angB, t.angC) - 90) < 1e-9 -> "right"
                else -> "acute"
            }
            listOf(
                Out("Area", num(t.area), true), Out("Sides a, b, c", "${num(t.a)}, ${num(t.b)}, ${num(t.c)}"),
                Out("Angles A, B, C", "${num(t.angA)}°, ${num(t.angB)}°, ${num(t.angC)}°"), Out("Perimeter", num(p)), Out("Type", kind),
                Out("Inradius", num(t.area / (p / 2))), Out("Circumradius", num(t.a * t.b * t.c / (4 * t.area))),
            )
        },
        summary = { v -> "Triangle " + fields.joinToString(", ") { f -> f.key + "=" + v.s(f.key) } },
    )
}

// ====================================================================== PHYSICS

@Composable
fun PhysicsScreen(vm: AppViewModel) {
    TabbedTool(listOf("Motion", "Projectile", "Force & energy", "Gravity & orbits", "Waves & light", "Heat & gas", "Electricity", "Modern physics"), "physics") { tab ->
        when (tab) {
            0 -> Panel(
                vm, "physics-motion",
                listOf(
                    F("s", "Displacement s", "", suffix = "m", optional = true), F("u", "Starting speed u", "0", suffix = "m/s", optional = true),
                    F("v", "Final speed v", "", suffix = "m/s", optional = true), F("a", "Acceleration a", "9.8", suffix = "m/s²", optional = true),
                    F("t", "Time t", "3", suffix = "s", optional = true),
                ),
                { v ->
                    val r = Physics.suvat(v.dn("s"), v.dn("u"), v.dn("v"), v.dn("a"), v.dn("t"))
                    listOf(Out("Displacement s", num(r["s"]!!) + " m", true), Out("Starting speed u", num(r["u"]!!) + " m/s"), Out("Final speed v", num(r["v"]!!) + " m/s"), Out("Acceleration a", num(r["a"]!!) + " m/s²"), Out("Time t", num(r["t"]!!) + " s"))
                },
                summary = { v -> "Motion with constant acceleration" },
                extra = { _, _ -> Hint("Give any three values and leave two blank. This is for constant acceleration in a straight line.") },
            )
            1 -> Panel(
                vm, "physics-projectile",
                listOf(F("v", "Launch speed", "20", suffix = "m/s"), F("th", "Launch angle", "45", suffix = "degrees"), F("h", "Launch height", "0", suffix = "m"), F("g", "Gravity g", "9.80665", suffix = "m/s²")),
                { v ->
                    val sp = v.pos("v"); val th = Math.toRadians(v.d("th")); val h = v.nonNeg("h"); val g = v.pos("g")
                    val vx = sp * cos(th); val vy = sp * sin(th)
                    val disc = vy * vy + 2 * g * h
                    val t = (vy + sqrt(disc)) / g
                    val vyEnd = vy - g * t
                    listOf(
                        Out("Horizontal range", num(vx * t) + " m", true), Out("Time of flight", num(t) + " s"), Out("Maximum height", num(h + (if (vy > 0) vy * vy / (2 * g) else 0.0)) + " m"),
                        Out("Time to highest point", num(maxOf(0.0, vy / g)) + " s"), Out("Impact speed", num(sqrt(vx * vx + vyEnd * vyEnd)) + " m/s"),
                    )
                },
                summary = { v -> "Projectile ${v.s("v")} m/s at ${v.s("th")}°" },
                extra = { _, _ -> Hint("Ignores air resistance.") },
            )
            2 -> ForceTab(vm)
            3 -> GravityTab(vm)
            4 -> WavesTab(vm)
            5 -> HeatTab(vm)
            6 -> ElectricTab(vm)
            else -> ModernTab(vm)
        }
    }
}

@Composable
private fun ForceTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    val modes = listOf("F = ma", "Kinetic energy", "Potential energy", "Work", "Power", "Momentum", "Circular motion")
    Chips(modes, mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "physics-force-ma", listOf(F("f", "Force F", "", suffix = "N", optional = true), F("m", "Mass m", "5", suffix = "kg", optional = true), F("a", "Acceleration a", "3", suffix = "m/s²", optional = true)), { v ->
            val f = v.dn("f"); val m = v.dn("m"); val a = v.dn("a")
            if (listOf(f, m, a).count { it == null } != 1) throw MathError("Leave exactly one box blank")
            when {
                f == null -> listOf(Out("Force", eng(m!! * a!!, "N"), true))
                m == null -> { if (a == 0.0) throw MathError("Acceleration can't be 0"); listOf(Out("Mass", num(f / a!!) + " kg", true)) }
                else -> { if (m == 0.0) throw MathError("Mass can't be 0"); listOf(Out("Acceleration", num(f / m) + " m/s²", true)) }
            }
        })
        1 -> Panel(vm, "physics-ke", listOf(F("m", "Mass", "70", suffix = "kg"), F("v", "Speed", "8", suffix = "m/s")), { v -> listOf(Out("Kinetic energy", eng(0.5 * v.nonNeg("m") * v.d("v").pow(2), "J"), true)) }, { v -> "KE of ${v.s("m")} kg at ${v.s("v")} m/s" })
        2 -> Panel(vm, "physics-pe", listOf(F("m", "Mass", "10", suffix = "kg"), F("h", "Height", "12", suffix = "m"), F("g", "Gravity g", "9.80665", suffix = "m/s²")), { v -> listOf(Out("Potential energy", eng(v.nonNeg("m") * v.pos("g") * v.d("h"), "J"), true)) }, { v -> "PE of ${v.s("m")} kg at ${v.s("h")} m" })
        3 -> Panel(vm, "physics-work", listOf(F("f", "Force", "50", suffix = "N"), F("d", "Distance", "6", suffix = "m"), F("a", "Angle between force and movement", "0", suffix = "degrees")), { v ->
            val w = v.d("f") * v.d("d") * cos(Math.toRadians(v.d("a"))); listOf(Out("Work done", eng(w, "J"), true))
        }, { v -> "Work of ${v.s("f")} N over ${v.s("d")} m" })
        4 -> Panel(vm, "physics-power", listOf(F("w", "Work or energy", "5000", suffix = "J"), F("t", "Time", "20", suffix = "s")), { v ->
            val p = v.d("w") / v.pos("t"); listOf(Out("Power", eng(p, "W"), true), Out("In horsepower", num(p / 745.69987158227) + " hp"))
        }, { v -> "Power of ${v.s("w")} J in ${v.s("t")} s" })
        5 -> Panel(vm, "physics-momentum", listOf(F("m", "Mass", "1200", suffix = "kg"), F("v", "Velocity", "15", suffix = "m/s"), F("t", "Time to stop (optional)", "", suffix = "s", optional = true)), { v ->
            val p = v.d("m") * v.d("v")
            val rows = arrayListOf(Out("Momentum", num(p) + " kg·m/s", true), Out("Kinetic energy", eng(0.5 * v.d("m") * v.d("v").pow(2), "J")))
            v.dn("t")?.let { if (it <= 0) throw MathError("Time must be above 0"); rows.add(Out("Average force to stop", eng(p / it, "N"))) }
            rows
        }, { v -> "Momentum of ${v.s("m")} kg at ${v.s("v")} m/s" })
        else -> Panel(vm, "physics-circular", listOf(F("m", "Mass", "1000", suffix = "kg"), F("v", "Speed", "20", suffix = "m/s"), F("r", "Radius of the circle", "50", suffix = "m")), { v ->
            val ac = v.d("v").pow(2) / v.pos("r")
            listOf(Out("Centripetal force", eng(v.d("m") * ac, "N"), true), Out("Centripetal acceleration", num(ac) + " m/s²"), Out("Period", num(2 * PI * v.pos("r") / v.d("v")) + " s"))
        }, { v -> "Circular motion at ${v.s("v")} m/s, r ${v.s("r")} m" })
    }
}

@Composable
private fun GravityTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("Gravitational force", "Orbit speed & period", "Escape speed", "Surface gravity"), mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "physics-grav-force", listOf(F("m1", "Mass 1", "5.972E24", suffix = "kg"), F("m2", "Mass 2", "70", suffix = "kg"), F("r", "Distance between centres", "6.371E6", suffix = "m")), { v ->
            listOf(Out("Gravitational force", eng(Physics.G * v.pos("m1") * v.pos("m2") / v.pos("r").pow(2), "N"), true))
        }, { v -> "Gravity between ${v.s("m1")} and ${v.s("m2")} kg" })
        1 -> Panel(vm, "physics-orbit", listOf(F("M", "Central mass", "5.972E24", suffix = "kg"), F("r", "Orbit radius from the centre", "6.771E6", suffix = "m")), { v ->
            val vel = sqrt(Physics.G * v.pos("M") / v.pos("r"))
            listOf(Out("Orbital speed", num(vel) + " m/s", true), Out("Orbital period", num(2 * PI * v.pos("r") / vel) + " s"), Out("Period in minutes", num(2 * PI * v.pos("r") / vel / 60)))
        }, { v -> "Circular orbit at r ${v.s("r")} m" })
        2 -> Panel(vm, "physics-escape", listOf(F("M", "Mass of the body", "5.972E24", suffix = "kg"), F("r", "Starting distance from the centre", "6.371E6", suffix = "m")), { v ->
            val ve = sqrt(2 * Physics.G * v.pos("M") / v.pos("r")); listOf(Out("Escape speed", num(ve) + " m/s", true), Out("In km/s", num(ve / 1000)))
        }, { v -> "Escape speed at r ${v.s("r")} m" })
        else -> Panel(vm, "physics-surface-g", listOf(F("M", "Mass", "5.972E24", suffix = "kg"), F("r", "Radius", "6.371E6", suffix = "m")), { v ->
            listOf(Out("Surface gravity", num(Physics.G * v.pos("M") / v.pos("r").pow(2)) + " m/s²", true))
        }, { v -> "Surface gravity of ${v.s("M")} kg body" })
    }
}

@Composable
private fun WavesTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("Wave speed", "Photon energy", "Snell's law", "Thin lens", "Doppler (sound)"), mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "physics-wave", listOf(F("v", "Speed v", "", suffix = "m/s", optional = true), F("f", "Frequency f", "440", suffix = "Hz", optional = true), F("l", "Wavelength λ", "0.78", suffix = "m", optional = true)), { v ->
            val sp = v.dn("v"); val f = v.dn("f"); val l = v.dn("l")
            if (listOf(sp, f, l).count { it == null } != 1) throw MathError("Leave exactly one box blank")
            when {
                sp == null -> listOf(Out("Wave speed", num(f!! * l!!) + " m/s", true))
                f == null -> { if (l == 0.0) throw MathError("Wavelength can't be 0"); listOf(Out("Frequency", eng(sp / l!!, "Hz"), true)) }
                else -> { if (f == 0.0) throw MathError("Frequency can't be 0"); listOf(Out("Wavelength", eng(sp / f, "m"), true)) }
            }
        })
        1 -> Panel(vm, "physics-photon", listOf(F("l", "Wavelength", "550", suffix = "nm")), { v ->
            val e = Physics.H * Physics.C / (v.pos("l") * 1e-9)
            listOf(Out("Photon energy", num(e) + " J", true), Out("In electronvolts", num(e / Physics.QE) + " eV"), Out("Frequency", eng(Physics.C / (v.pos("l") * 1e-9), "Hz")))
        }, { v -> "Photon of ${v.s("l")} nm" })
        2 -> Panel(vm, "physics-snell", listOf(F("n1", "Refractive index n₁", "1"), F("n2", "Refractive index n₂", "1.5"), F("a", "Angle of incidence", "30", suffix = "degrees")), { v ->
            val n1 = v.pos("n1"); val n2 = v.pos("n2"); val s = n1 * sin(Math.toRadians(v.d("a"))) / n2
            val rows = ArrayList<Out>()
            if (abs(s) > 1) rows.add(Out("Result", "Total internal reflection: no refracted ray", true)) else rows.add(Out("Refraction angle", num(Math.toDegrees(kotlin.math.asin(s))) + "°", true))
            if (n1 > n2) rows.add(Out("Critical angle", num(Math.toDegrees(kotlin.math.asin(n2 / n1))) + "°"))
            rows
        }, { v -> "Snell n1 ${v.s("n1")} n2 ${v.s("n2")} at ${v.s("a")}°" })
        3 -> Panel(vm, "physics-lens", listOf(F("f", "Focal length (positive = converging)", "10", suffix = "cm"), F("d", "Object distance", "30", suffix = "cm")), { v ->
            val f = v.d("f"); val d = v.pos("d")
            if (f == 0.0) throw MathError("Focal length can't be 0")
            if (d == f) throw MathError("The object is at the focal point, so the image forms at infinity")
            val di = 1 / (1 / f - 1 / d); val m = -di / d
            listOf(Out("Image distance", num(di) + " cm", true), Out("Magnification", num(m) + "×"), Out("Image", (if (di > 0) "real" else "virtual") + ", " + (if (m < 0) "inverted" else "upright") + ", " + (if (abs(m) > 1) "enlarged" else "reduced")))
        }, { v -> "Lens f ${v.s("f")} cm, object ${v.s("d")} cm" })
        else -> Panel(vm, "physics-doppler", listOf(F("f", "Source frequency", "500", suffix = "Hz"), F("vs", "Source speed towards you (− if moving away)", "20", suffix = "m/s"), F("vo", "Your speed towards the source (− if moving away)", "0", suffix = "m/s"), F("c", "Speed of sound", "343", suffix = "m/s")), { v ->
            val c = v.pos("c"); val den = c - v.d("vs"); if (den <= 0) throw MathError("The source can't move at or above the speed of sound here")
            listOf(Out("Frequency you hear", num(v.d("f") * (c + v.d("vo")) / den) + " Hz", true))
        }, { v -> "Doppler of ${v.s("f")} Hz" })
    }
}

@Composable
private fun HeatTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("Heat energy", "Ideal gas law", "Heat engine efficiency"), mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "physics-heat", listOf(F("m", "Mass", "0.5", suffix = "kg"), F("c", "Specific heat", "4186", suffix = "J/(kg·K)"), F("dt", "Temperature change", "40", suffix = "K or °C")), { v ->
            listOf(Out("Heat needed Q = mcΔT", eng(v.d("m") * v.d("c") * v.d("dt"), "J"), true), Out("In calories", num(v.d("m") * v.d("c") * v.d("dt") / 4.184) + " cal"))
        }, { v -> "Heat for ${v.s("m")} kg" })
        1 -> Panel(vm, "physics-gas", listOf(F("p", "Pressure P", "", suffix = "Pa", optional = true), F("v", "Volume V", "0.0224", suffix = "m³", optional = true), F("n", "Amount n", "1", suffix = "mol", optional = true), F("t", "Temperature T", "273.15", suffix = "K", optional = true)), { v ->
            val p = v.dn("p"); val vol = v.dn("v"); val n = v.dn("n"); val t = v.dn("t")
            if (listOf(p, vol, n, t).count { it == null } != 1) throw MathError("Leave exactly one box blank")
            val r = Physics.R
            when {
                p == null -> listOf(Out("Pressure", eng(n!! * r * t!! / vol!!, "Pa"), true))
                vol == null -> listOf(Out("Volume", num(n!! * r * t!! / p) + " m³", true), Out("In litres", num(n * r * t / p * 1000) + " L"))
                n == null -> listOf(Out("Amount", num(p * vol / (r * t!!)) + " mol", true))
                else -> listOf(Out("Temperature", num(p * vol / (n * r)) + " K", true), Out("In °C", num(p * vol / (n * r) - 273.15)))
            }
        }, { v -> "Ideal gas law" })
        else -> Panel(vm, "physics-carnot", listOf(F("th", "Hot reservoir", "600", suffix = "K"), F("tc", "Cold reservoir", "300", suffix = "K")), { v ->
            val th = v.pos("th"); val tc = v.pos("tc"); if (tc >= th) throw MathError("The cold side must be cooler than the hot side")
            listOf(Out("Maximum (Carnot) efficiency", Fmt.num((1 - tc / th) * 100, 8) + "%", true))
        }, { v -> "Carnot ${v.s("th")} K and ${v.s("tc")} K" })
    }
}

@Composable
private fun ElectricTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("Coulomb's law", "Electric field", "Capacitor energy", "Magnetic force"), mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "physics-coulomb", listOf(F("q1", "Charge 1", "1E-6", suffix = "C"), F("q2", "Charge 2", "-2E-6", suffix = "C"), F("r", "Distance", "0.05", suffix = "m")), { v ->
            val f = Physics.K_COULOMB * v.d("q1") * v.d("q2") / v.pos("r").pow(2)
            listOf(Out("Force", eng(abs(f), "N"), true), Out("Direction", if (f < 0) "Attractive (opposite charges)" else "Repulsive (same charges)"))
        }, { v -> "Coulomb ${v.s("q1")} and ${v.s("q2")} C" })
        1 -> Panel(vm, "physics-efield", listOf(F("q", "Source charge", "1E-6", suffix = "C"), F("r", "Distance", "0.1", suffix = "m")), { v ->
            listOf(Out("Electric field", eng(Physics.K_COULOMB * abs(v.d("q")) / v.pos("r").pow(2), "V/m"), true))
        }, { v -> "Field of ${v.s("q")} C at ${v.s("r")} m" })
        2 -> Panel(vm, "physics-capacitor", listOf(F("c", "Capacitance", "100E-6", suffix = "F"), F("v", "Voltage", "12", suffix = "V")), { v ->
            listOf(Out("Stored energy", eng(0.5 * v.pos("c") * v.d("v").pow(2), "J"), true), Out("Stored charge", eng(v.pos("c") * v.d("v"), "C")))
        }, { v -> "Capacitor ${v.s("c")} F at ${v.s("v")} V" })
        else -> Panel(vm, "physics-magnetic", listOf(F("q", "Charge", "1.602E-19", suffix = "C"), F("v", "Speed", "1E6", suffix = "m/s"), F("b", "Magnetic field B", "0.5", suffix = "T"), F("a", "Angle between v and B", "90", suffix = "degrees")), { v ->
            listOf(Out("Magnetic force", eng(abs(v.d("q") * v.d("v") * v.d("b") * sin(Math.toRadians(v.d("a")))), "N"), true))
        }, { v -> "Magnetic force on ${v.s("q")} C" })
    }
}

@Composable
private fun ModernTab(vm: AppViewModel) {
    var mode by rememberSaveable { mutableStateOf(0) }
    Chips(listOf("Lorentz factor", "Mass–energy", "de Broglie wavelength"), mode, { mode = it }, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    when (mode) {
        0 -> Panel(vm, "physics-lorentz", listOf(F("b", "Speed as a fraction of light (β = v/c)", "0.8")), { v ->
            val b = v.d("b"); if (abs(b) >= 1) throw MathError("Speed must be less than the speed of light (β below 1)")
            val g = 1 / sqrt(1 - b * b)
            listOf(Out("Lorentz factor γ", num(g), true), Out("1 second for the traveller is", num(g) + " s for an observer"), Out("Length contraction", num(1 / g) + " of the rest length"), Out("Speed", eng(b * Physics.C, "m/s")))
        }, { v -> "Lorentz factor at β ${v.s("b")}" })
        1 -> Panel(vm, "physics-emc2", listOf(F("m", "Mass", "1", suffix = "g")), { v ->
            val e = v.nonNeg("m") / 1000 * Physics.C * Physics.C
            listOf(Out("Energy E = mc²", eng(e, "J"), true), Out("In kilowatt-hours", num(e / 3.6e6) + " kWh"), Out("In kilotons of TNT", num(e / 4.184e12)))
        }, { v -> "E=mc² for ${v.s("m")} g" })
        else -> Panel(vm, "physics-debroglie", listOf(F("m", "Mass", "9.109E-31", suffix = "kg"), F("v", "Speed", "1E6", suffix = "m/s")), { v ->
            val l = Physics.H / (v.pos("m") * v.pos("v")); listOf(Out("de Broglie wavelength", eng(l, "m"), true))
        }, { v -> "de Broglie of ${v.s("m")} kg at ${v.s("v")} m/s" })
    }
}
