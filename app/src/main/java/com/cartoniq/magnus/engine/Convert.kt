package com.cartoniq.magnus.engine

/** "5 km to miles", "100 celsius in fahrenheit": finds the units in the converter tables and converts offline. */
object Convert {
    private val PATTERN = Regex("""^\s*(?:convert\s+)?(-?[0-9]*\.?[0-9]+(?:e-?[0-9]+)?)\s*([^\d\s][^\d]*?)\s+(?:to|in|into|as)\s+([^\d\s][^\d]*?)\s*$""", RegexOption.IGNORE_CASE)

    private fun key(s: String) = s.lowercase().replace("°", "").replace(" ", "").replace("meter", "metre").replace("liter", "litre")

    private fun find(units: List<UnitDef>, raw: String): UnitDef? {
        val k = key(raw)
        fun match(x: String) = units.firstOrNull { key(it.symbol) == x || key(it.name) == x }
        return match(k) ?: match(k.removeSuffix("es")) ?: match(k.removeSuffix("s"))
    }

    /** Returns e.g. "5 km = 3.10685596 mi", or null when the text is not a conversion. */
    fun parse(text: String): String? {
        val m = PATTERN.find(text) ?: return null
        val value = m.groupValues[1].toDoubleOrNull() ?: return null
        for (cat in Units.categories) {
            val from = find(cat.units, m.groupValues[2]) ?: continue
            val to = find(cat.units, m.groupValues[3]) ?: continue
            return Fmt.num(value) + " " + from.symbol + " = " + Fmt.num(Units.convert(value, from, to), 10) + " " + to.symbol
        }
        return null
    }
}
