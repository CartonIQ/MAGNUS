package com.cartoniq.magnus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser

/** MAGNUS line icons. One 24x24 grid, 1.8 stroke, round caps: a single consistent family. */
enum class Ic(val d: String) {
    Calculator("M6 3h12a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M8 7.5h8 M8 12h.01 M12 12h.01 M16 12h.01 M8 16h.01 M12 16h.01 M16 16h.01"),
    Sparkle("M11 3l1.9 5.1L18 10l-5.1 1.9L11 17l-1.9-5.1L4 10l5.1-1.9z M18.5 15l.8 2.2 2.2.8-2.2.8-.8 2.2-.8-2.2-2.2-.8 2.2-.8z"),
    Graph("M4 4v16h16 M7 15c2.2-6.5 4.3-6.5 6-2.5s3.4 3 5-5"),
    Banknote("M3 7h18v10H3z M12 9.4a2.6 2.6 0 1 0 0 5.2 2.6 2.6 0 0 0 0-5.2z M6.5 10v.01 M17.5 14v.01"),
    Exchange("M4 8h14 M14 4l4 4-4 4 M20 16H6 M10 12l-4 4 4 4"),
    Matrix("M8 4H5v16h3 M16 4h3v16h-3 M9.5 9h.01 M14.5 9h.01 M9.5 15h.01 M14.5 15h.01"),
    Integral("M14.5 4.2c-2.3-1.4-3.8.4-3.8 2.6v10.4c0 2.2-1.5 4-3.8 2.6"),
    BarChart("M3 20h18 M6 20v-7 M12 20V5 M18 20v-10"),
    Code("M8 7l-5 5 5 5 M16 7l5 5-5 5 M13.8 5L10.2 19"),
    Wave("M2.5 12H6l2.2-6 3.6 12 2.4-9 1.3 3h6"),
    Triangle("M4 4v16h16z M4 14.5h5.5V20"),
    Atom("M12 10.6a1.4 1.4 0 1 0 0 2.8 1.4 1.4 0 0 0 0-2.8z"),
    Flask("M9.5 3h5 M10.5 3v6L5 18.2A2 2 0 0 0 6.7 21h10.6a2 2 0 0 0 1.7-2.8L13.5 9V3 M7.5 15h9"),
    Clock("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z M12 7v5.2l3.2 2"),
    Book("M5 4.5A1.5 1.5 0 0 1 6.5 3H18v15H6.5A1.5 1.5 0 0 0 5 19.5z M5 19.5A1.5 1.5 0 0 0 6.5 21H18v-3 M9 7.5h5.5"),
    Scan("M4 8V5a1 1 0 0 1 1-1h3 M16 4h3a1 1 0 0 1 1 1v3 M20 16v3a1 1 0 0 1-1 1h-3 M8 20H5a1 1 0 0 1-1-1v-3 M8 12h8"),
    Notebook("M6 3h11a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H6z M6 3v18 M10 8h5 M10 12h5 M10 16h3"),
    Percent("M19 5L5 19 M7.5 9.2a2.7 2.7 0 1 0 0-5.4 2.7 2.7 0 0 0 0 5.4z M16.5 20.2a2.7 2.7 0 1 0 0-5.4 2.7 2.7 0 0 0 0 5.4z"),
    Database("M12 3c4.4 0 8 1.3 8 3s-3.6 3-8 3-8-1.3-8-3 3.6-3 8-3z M4 6v12c0 1.7 3.6 3 8 3s8-1.3 8-3V6 M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3"),
    Dice("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M8 8v.01 M16 8v.01 M12 12v.01 M8 16v.01 M16 16v.01"),
    Hash("M5 9h14 M5 15h14 M10.5 4L8.5 20 M15.5 4l-2 16"),
    Heart("M12 20s-7.5-4.6-7.5-10.2A4.1 4.1 0 0 1 12 7.6a4.1 4.1 0 0 1 7.5 2.2C19.5 15.4 12 20 12 20z"),
    // navigation + actions
    Grid("M4 4h6.5v6.5H4z M13.5 4H20v6.5h-6.5z M4 13.5h6.5V20H4z M13.5 13.5H20V20h-6.5z"),
    History("M3.5 12a8.5 8.5 0 1 0 2.6-6.1 M3.5 4.5v4.8h4.8 M12 8v4.2l2.8 1.8"),
    Sliders("M4 8h9 M17 8h3 M4 16h3 M11 16h9 M15 5.2v5.6 M9 13.2v5.6"),
    Star("M12 3.2l2.7 5.5 6 .9-4.4 4.2 1 6-5.3-2.9-5.3 2.9 1-6-4.4-4.2 6-.9z"),
    Search("M11 4.5a6.5 6.5 0 1 0 0 13 6.5 6.5 0 0 0 0-13z M20 20l-4.2-4.2"),
    Chevron("M9.5 5.5l6.5 6.5-6.5 6.5"),
    Back("M15 5l-7 7 7 7 M8.5 12H20"),
    Check("M4.5 12.5l5 5 10-11"),
    Plus("M12 5v14 M5 12h14"),
    Close("M6 6l12 12 M18 6L6 18"),
    Shield("M12 3l7.5 3v5.5c0 4.6-3.1 8-7.5 9.5-4.4-1.5-7.5-4.9-7.5-9.5V6z M8.8 12l2.5 2.5 4.2-4.7"),
    Offline("M3 3l18 18 M8.5 8.8A12 12 0 0 0 2.5 12.5 M5.8 15.4A8 8 0 0 1 9 13.2 M12 18.5v.01 M16.2 12.8A8 8 0 0 1 21.5 12.5 M13.5 6.2A13 13 0 0 1 21.5 9.5"),
    Lock("M6 11h12v9H6z M8.5 11V8a3.5 3.5 0 0 1 7 0v3 M12 14.5v2.5"),
    Sun("M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8z M12 2.5v2 M12 19.5v2 M2.5 12h2 M19.5 12h2 M5.3 5.3l1.4 1.4 M17.3 17.3l1.4 1.4 M5.3 18.7l1.4-1.4 M17.3 6.7l1.4-1.4"),
    Moon("M20 14.5A8.5 8.5 0 0 1 9.5 4 8.5 8.5 0 1 0 20 14.5z"),
}

private val cache = HashMap<Ic, Path>()
private fun parsePath(d: String): Path = try { (PathParser.createPathFromPathData(d) ?: android.graphics.Path()).asComposePath() } catch (e: RuntimeException) { Path() }
private fun pathOf(ic: Ic): Path = cache.getOrPut(ic) { parsePath(ic.d) }

/** A line icon on the shared 24-unit grid. */
@Composable
fun MIcon(ic: Ic, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier, strokeWidth: Float = 1.8f, fill: Color? = null) {
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        val st = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(k, k, pivot = Offset.Zero) {
            if (ic == Ic.Atom) {
                // three crossing orbits around the nucleus
                val orbit = pathOf(Ic.Atom)
                drawPath(orbit, tint, style = Stroke(width = strokeWidth * 1.4f, cap = StrokeCap.Round))
                val ell = ATOM_ORBIT
                for (deg in listOf(0f, 60f, 120f)) rotate(deg, Offset(12f, 12f)) { drawPath(ell, tint, style = st) }
            } else {
                if (fill != null) drawPath(pathOf(ic), fill)
                drawPath(pathOf(ic), tint, style = st)
            }
        }
    }
}

private val ATOM_ORBIT: Path by lazy {
    parsePath("M12 8.4c5 0 9 1.6 9 3.6s-4 3.6-9 3.6-9-1.6-9-3.6 4-3.6 9-3.6z")
}
