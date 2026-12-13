package com.cartoniq.magnus.engine

class UnitDef(
    val name: String,
    val symbol: String,
    val toBase: (Double) -> Double,
    val fromBase: (Double) -> Double,
) {
    constructor(name: String, symbol: String, factor: Double) :
        this(name, symbol, { it * factor }, { it / factor })
}

class UnitCategory(val name: String, val glyph: String, val units: List<UnitDef>)

object Units {
    fun convert(v: Double, from: UnitDef, to: UnitDef): Double = to.fromBase(from.toBase(v))

    private fun recip(name: String, symbol: String, k: Double) =
        UnitDef(name, symbol, { k / it }, { k / it })

    val categories: List<UnitCategory> = listOf(
        UnitCategory("Length", "↔", listOf(
            UnitDef("Nanometre", "nm", 1e-9), UnitDef("Micrometre", "µm", 1e-6), UnitDef("Millimetre", "mm", 1e-3),
            UnitDef("Centimetre", "cm", 1e-2), UnitDef("Metre", "m", 1.0), UnitDef("Kilometre", "km", 1000.0),
            UnitDef("Inch", "in", 0.0254), UnitDef("Foot", "ft", 0.3048), UnitDef("Yard", "yd", 0.9144),
            UnitDef("Mile", "mi", 1609.344), UnitDef("Nautical mile", "nmi", 1852.0),
            UnitDef("Astronomical unit", "au", 1.495978707e11), UnitDef("Light-year", "ly", 9.4607304725808e15),
        )),
        UnitCategory("Mass", "⚖", listOf(
            UnitDef("Milligram", "mg", 1e-6), UnitDef("Gram", "g", 1e-3), UnitDef("Kilogram", "kg", 1.0),
            UnitDef("Tonne", "t", 1000.0), UnitDef("Ounce", "oz", 0.028349523125), UnitDef("Pound", "lb", 0.45359237),
            UnitDef("Stone", "st", 6.35029318), UnitDef("US ton", "ton", 907.18474), UnitDef("UK ton", "long ton", 1016.0469088),
            UnitDef("Carat", "ct", 0.0002), UnitDef("Atomic mass unit", "u", 1.66053906660e-27),
        )),
        UnitCategory("Temperature", "°", listOf(
            UnitDef("Celsius", "°C", { it }, { it }),
            UnitDef("Fahrenheit", "°F", { (it - 32) * 5 / 9 }, { it * 9 / 5 + 32 }),
            UnitDef("Kelvin", "K", { it - 273.15 }, { it + 273.15 }),
            UnitDef("Rankine", "°R", { (it - 491.67) * 5 / 9 }, { it * 9 / 5 + 491.67 }),
        )),
        UnitCategory("Area", "▦", listOf(
            UnitDef("Square millimetre", "mm²", 1e-6), UnitDef("Square centimetre", "cm²", 1e-4),
            UnitDef("Square metre", "m²", 1.0), UnitDef("Hectare", "ha", 1e4), UnitDef("Square kilometre", "km²", 1e6),
            UnitDef("Square inch", "in²", 0.00064516), UnitDef("Square foot", "ft²", 0.09290304),
            UnitDef("Square yard", "yd²", 0.83612736), UnitDef("Acre", "ac", 4046.8564224), UnitDef("Square mile", "mi²", 2589988.110336),
        )),
        UnitCategory("Volume", "◍", listOf(
            UnitDef("Millilitre", "mL", 1e-3), UnitDef("Litre", "L", 1.0), UnitDef("Cubic metre", "m³", 1000.0),
            UnitDef("Teaspoon (US)", "tsp", 0.00492892159375), UnitDef("Tablespoon (US)", "tbsp", 0.01478676478125),
            UnitDef("Fluid ounce (US)", "fl oz", 0.0295735295625), UnitDef("Cup (US)", "cup", 0.2365882365),
            UnitDef("Pint (US)", "pt", 0.473176473), UnitDef("Quart (US)", "qt", 0.946352946),
            UnitDef("Gallon (US)", "gal", 3.785411784), UnitDef("Gallon (UK)", "imp gal", 4.54609),
            UnitDef("Cubic inch", "in³", 0.016387064), UnitDef("Cubic foot", "ft³", 28.316846592),
        )),
        UnitCategory("Speed", "➜", listOf(
            UnitDef("Metre/second", "m/s", 1.0), UnitDef("Kilometre/hour", "km/h", 1 / 3.6), UnitDef("Mile/hour", "mph", 0.44704),
            UnitDef("Knot", "kn", 1852.0 / 3600.0), UnitDef("Foot/second", "ft/s", 0.3048), UnitDef("Mach (sea level)", "Ma", 340.29),
            UnitDef("Speed of light", "c", 299792458.0),
        )),
        UnitCategory("Time", "◷", listOf(
            UnitDef("Nanosecond", "ns", 1e-9), UnitDef("Microsecond", "µs", 1e-6), UnitDef("Millisecond", "ms", 1e-3),
            UnitDef("Second", "s", 1.0), UnitDef("Minute", "min", 60.0), UnitDef("Hour", "h", 3600.0),
            UnitDef("Day", "d", 86400.0), UnitDef("Week", "wk", 604800.0), UnitDef("Month (avg)", "mo", 2629746.0),
            UnitDef("Year (avg)", "yr", 31556952.0),
        )),
        UnitCategory("Pressure", "⇩", listOf(
            UnitDef("Pascal", "Pa", 1.0), UnitDef("Kilopascal", "kPa", 1e3), UnitDef("Megapascal", "MPa", 1e6),
            UnitDef("Bar", "bar", 1e5), UnitDef("Millibar", "mbar", 100.0), UnitDef("Atmosphere", "atm", 101325.0),
            UnitDef("mm of mercury", "mmHg", 133.322387415), UnitDef("Torr", "Torr", 101325.0 / 760.0),
            UnitDef("PSI", "psi", 6894.757293168), UnitDef("Inch of mercury", "inHg", 3386.389),
        )),
        UnitCategory("Energy", "⚡", listOf(
            UnitDef("Joule", "J", 1.0), UnitDef("Kilojoule", "kJ", 1e3), UnitDef("Calorie", "cal", 4.184),
            UnitDef("Kilocalorie", "kcal", 4184.0), UnitDef("Watt-hour", "Wh", 3600.0), UnitDef("Kilowatt-hour", "kWh", 3.6e6),
            UnitDef("Electronvolt", "eV", 1.602176634e-19), UnitDef("BTU", "BTU", 1055.05585262),
            UnitDef("Foot-pound", "ft·lbf", 1.3558179483), UnitDef("Erg", "erg", 1e-7),
        )),
        UnitCategory("Power", "☼", listOf(
            UnitDef("Watt", "W", 1.0), UnitDef("Kilowatt", "kW", 1e3), UnitDef("Megawatt", "MW", 1e6),
            UnitDef("Horsepower (mech.)", "hp", 745.69987158227), UnitDef("Metric horsepower", "PS", 735.49875),
            UnitDef("BTU/hour", "BTU/h", 0.29307107), UnitDef("Foot-pound/second", "ft·lbf/s", 1.3558179483),
        )),
        UnitCategory("Force", "➤", listOf(
            UnitDef("Newton", "N", 1.0), UnitDef("Kilonewton", "kN", 1e3), UnitDef("Dyne", "dyn", 1e-5),
            UnitDef("Pound-force", "lbf", 4.4482216152605), UnitDef("Kilogram-force", "kgf", 9.80665),
        )),
        UnitCategory("Angle", "∠", listOf(
            UnitDef("Degree", "°", Math.PI / 180), UnitDef("Radian", "rad", 1.0), UnitDef("Gradian", "grad", Math.PI / 200),
            UnitDef("Arcminute", "′", Math.PI / 10800), UnitDef("Arcsecond", "″", Math.PI / 648000), UnitDef("Turn", "turn", 2 * Math.PI),
        )),
        UnitCategory("Frequency", "∿", listOf(
            UnitDef("Hertz", "Hz", 1.0), UnitDef("Kilohertz", "kHz", 1e3), UnitDef("Megahertz", "MHz", 1e6),
            UnitDef("Gigahertz", "GHz", 1e9), UnitDef("RPM", "rpm", 1.0 / 60.0),
        )),
        UnitCategory("Fuel", "⛽", listOf(
            UnitDef("Litres per 100 km", "L/100km", 1.0),
            recip("Kilometres per litre", "km/L", 100.0),
            recip("Miles per gallon (US)", "mpg US", 235.214583),
            recip("Miles per gallon (UK)", "mpg UK", 282.480936),
        )),
        UnitCategory("Density", "◙", listOf(
            UnitDef("kg per m³", "kg/m³", 1.0), UnitDef("g per cm³", "g/cm³", 1000.0), UnitDef("g per mL", "g/mL", 1000.0),
            UnitDef("lb per ft³", "lb/ft³", 16.018463374), UnitDef("lb per gallon (US)", "lb/gal", 119.826427),
        )),
    )

    // ---- data storage ----
    class DataUnit(val symbol: String, val bits: Double)

    val decimalData = listOf(
        DataUnit("bit", 1.0), DataUnit("B", 8.0), DataUnit("KB", 8e3), DataUnit("MB", 8e6),
        DataUnit("GB", 8e9), DataUnit("TB", 8e12), DataUnit("PB", 8e15),
    )
    val binaryData = listOf(
        DataUnit("bit", 1.0), DataUnit("B", 8.0), DataUnit("KiB", 8.0 * 1024), DataUnit("MiB", 8.0 * 1024 * 1024),
        DataUnit("GiB", 8.0 * 1024 * 1024 * 1024), DataUnit("TiB", 8.0 * 1024 * 1024 * 1024 * 1024),
        DataUnit("PiB", 8.0 * 1024 * 1024 * 1024 * 1024 * 1024),
    )

    /** Seconds to move [bits] at [bitsPerSecond]. */
    fun transferSeconds(bits: Double, bitsPerSecond: Double): Double {
        if (bitsPerSecond <= 0) throw MathError("Speed must be above 0")
        return bits / bitsPerSecond
    }

    fun duration(seconds: Double): String {
        if (seconds.isNaN() || seconds.isInfinite()) return "—"
        if (seconds < 1) return Fmt.num(seconds * 1000, 4) + " ms"
        var s = Math.round(seconds)
        val d = s / 86400; s %= 86400
        val h = s / 3600; s %= 3600
        val m = s / 60; s %= 60
        val parts = ArrayList<String>()
        if (d > 0) parts.add("${d}d")
        if (h > 0) parts.add("${h}h")
        if (m > 0) parts.add("${m}m")
        if (s > 0 || parts.isEmpty()) parts.add("${s}s")
        return parts.joinToString(" ")
    }
}
