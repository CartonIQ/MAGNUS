package com.cartoniq.magnus.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cartoniq.magnus.engine.AngleMode
import com.cartoniq.magnus.engine.Env
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.Node
import com.cartoniq.magnus.engine.Numeric
import com.cartoniq.magnus.engine.eval
import com.cartoniq.magnus.engine.parse
import com.cartoniq.magnus.ui.components.Chips
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KDialog
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin

@Composable
fun GraphScreen(vm: AppViewModel) {
    var tab by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Chips(listOf("2D graph", "3D surface"), tab, { tab = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
        if (tab == 0) Graph2D(vm) else Graph3D()
    }
}

private fun niceStep(span: Double): Double {
    val raw = span / 7
    val mag = 10.0.pow(floor(log10(raw)))
    val n = raw / mag
    return mag * when { n < 1.5 -> 1.0; n < 3.5 -> 2.0; n < 7.5 -> 5.0; else -> 10.0 }
}

private fun parseOrError(s: String): Pair<Node?, String?> =
    if (s.isBlank()) null to null else try { parse(s) to null } catch (e: MathError) { null to e.message }

@Composable
private fun Graph2D(vm: AppViewModel) {
    val c = LocalMC.current
    val density = LocalDensity.current
    var fns by rememberSaveable { mutableStateOf(listOf("sin(x)", "", "")) }
    var x0 by rememberSaveable { mutableStateOf(-10.0) }
    var x1 by rememberSaveable { mutableStateOf(10.0) }
    var y0 by rememberSaveable { mutableStateOf(-6.0) }
    var y1 by rememberSaveable { mutableStateOf(6.0) }
    var trace by rememberSaveable { mutableStateOf<Double?>(null) }
    var report by remember { mutableStateOf<List<String>?>(null) }

    val colors = listOf(c.primary, Color(0xFF7C6CFF), Color(0xFF2FBF8F))
    val parsed = remember(fns) { fns.map { parseOrError(it) } }
    val funcs = remember(parsed) { parsed.map { p -> p.first?.let { Numeric.fn(it, "x", Env(angle = AngleMode.RAD)) } } }
    val errors = parsed.mapIndexedNotNull { i, p -> p.second?.let { "y${i + 1}: $it" } }

    val labelPaint = remember(c, density) {
        android.graphics.Paint().apply { isAntiAlias = true; color = c.muted.toArgb(); textSize = with(density) { 11.sp.toPx() } }
    }
    val tracePaint = remember(c, density) {
        android.graphics.Paint().apply { isAntiAlias = true; color = c.text.toArgb(); textSize = with(density) { 12.sp.toPx() } }
    }

    fun zoomBy(f: Double) {
        val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2
        val hx = (x1 - x0) / 2 / f; val hy = (y1 - y0) / 2 / f
        x0 = cx - hx; x1 = cx + hx; y0 = cy - hy; y1 = cy + hy
    }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0 until 3) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(14.dp).background(colors[i], CircleShape))
                KField(
                    label = "", value = fns[i], onChange = { nv -> fns = fns.toMutableList().also { it[i] = nv } },
                    modifier = Modifier.weight(1f), hint = "y${i + 1} = f(x)", keyboard = KeyboardType.Text, mono = true,
                )
            }
        }
        errors.firstOrNull()?.let { Text(it, style = T.small, color = c.danger) }

        val w = Modifier.fillMaxWidth().weight(1f)
        Box(w.clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.5.dp, c.line, RoundedCornerShape(22.dp))) {
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val wd = size.width.toDouble(); val ht = size.height.toDouble()
                            val spanX = x1 - x0; val spanY = y1 - y0
                            val ax = x0 + centroid.x / wd * spanX
                            val ay = y1 - centroid.y / ht * spanY
                            val nsx = (spanX / zoom).coerceIn(1e-6, 1e7)
                            val nsy = (spanY / zoom).coerceIn(1e-6, 1e7)
                            var nx0 = ax - centroid.x / wd * nsx
                            var ny1 = ay + centroid.y / ht * nsy
                            nx0 -= pan.x / wd * nsx
                            ny1 += pan.y / ht * nsy
                            x0 = nx0; x1 = nx0 + nsx; y1 = ny1; y0 = ny1 - nsy
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { o -> trace = x0 + o.x / size.width * (x1 - x0) })
                    },
            ) {
                val wd = size.width; val ht = size.height
                val spanX = x1 - x0; val spanY = y1 - y0
                fun px(x: Double) = ((x - x0) / spanX * wd).toFloat()
                fun py(y: Double) = ((y1 - y) / spanY * ht).toFloat()
                val sx = niceStep(spanX); val sy = niceStep(spanY)
                val grid = c.line
                var gx = ceil2(x0 / sx) * sx
                var guardX = 0
                while (gx <= x1 && guardX++ < 200) {
                    drawLine(grid, Offset(px(gx), 0f), Offset(px(gx), ht), 1f)
                    val v = round(gx / sx) * sx
                    if (abs(v) > sx / 2) drawContext.canvas.nativeCanvas.drawText(Fmt.num(v, 6), px(gx) + 4f, min(max(py(0.0), 0f), ht - 18f) + 14f, labelPaint)
                    gx += sx
                }
                var gy = ceil2(y0 / sy) * sy
                var guardY = 0
                while (gy <= y1 && guardY++ < 200) {
                    drawLine(grid, Offset(0f, py(gy)), Offset(wd, py(gy)), 1f)
                    val v = round(gy / sy) * sy
                    if (abs(v) > sy / 2) drawContext.canvas.nativeCanvas.drawText(Fmt.num(v, 6), min(max(px(0.0), 4f), wd - 40f) + 4f, py(gy) - 4f, labelPaint)
                    gy += sy
                }
                if (0.0 in x0..x1) drawLine(c.muted, Offset(px(0.0), 0f), Offset(px(0.0), ht), 2.5f)
                if (0.0 in y0..y1) drawLine(c.muted, Offset(0f, py(0.0)), Offset(wd, py(0.0)), 2.5f)

                val n = wd.toInt().coerceAtLeast(2)
                funcs.forEachIndexed { i, f ->
                    if (f == null) return@forEachIndexed
                    val path = Path()
                    var pen = false
                    var prevY = Double.NaN
                    for (p in 0..n) {
                        val x = x0 + p.toDouble() / n * spanX
                        val y = f(x)
                        if (y.isNaN() || y.isInfinite()) { pen = false; prevY = Double.NaN; continue }
                        val sY = py(y)
                        if (sY < -4 * ht || sY > 5 * ht) { pen = false; prevY = Double.NaN; continue }
                        if (pen && !prevY.isNaN() && abs(y - prevY) > 3 * spanY) pen = false
                        if (!pen) { path.moveTo(p.toFloat(), sY); pen = true } else path.lineTo(p.toFloat(), sY)
                        prevY = y
                    }
                    drawPath(path, colors[i], style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                trace?.let { tx ->
                    if (tx in x0..x1) {
                        drawLine(c.text.copy(alpha = 0.5f), Offset(px(tx), 0f), Offset(px(tx), ht), 2f)
                        funcs.forEachIndexed { i, f ->
                            if (f != null) {
                                val y = f(tx)
                                if (!y.isNaN() && !y.isInfinite()) drawCircle(colors[i], 6.dp.toPx(), Offset(px(tx), py(y)))
                            }
                        }
                    }
                }
            }
        }

        val tx = trace
        val readout = if (tx == null) "Tap the graph to read values. Drag to move, pinch to zoom."
        else "x = ${Fmt.num(tx, 6)}   " + funcs.mapIndexedNotNull { i, f ->
            f?.let { val y = it(tx); "y${i + 1} = " + (if (y.isNaN() || y.isInfinite()) "undefined" else Fmt.num(y, 6)) }
        }.joinToString("   ")
        Hint(readout)

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            KButton("−", { zoomBy(1 / 1.5) }, Modifier.weight(0.6f), KStyle.Soft)
            KButton("+", { zoomBy(1.5) }, Modifier.weight(0.6f), KStyle.Soft)
            KButton("Reset", { x0 = -10.0; x1 = 10.0; y0 = -6.0; y1 = 6.0; trace = null }, Modifier.weight(1f), KStyle.Soft)
            KButton("Analyze", {
                val lines = ArrayList<String>()
                val idx = parsed.indexOfFirst { it.first != null }
                if (idx < 0) lines.add("Type a function first.")
                else {
                    val node = parsed[idx].first!!
                    val f = funcs[idx]!!
                    val y = f(0.0)
                    if (!y.isNaN() && !y.isInfinite()) lines.add("y-intercept of y${idx + 1}: (0, ${Fmt.num(y, 8)})")
                    val roots = Numeric.roots(f, x0, x1)
                    lines.add(if (roots.isEmpty()) "Zeros in view: none" else "Zeros in view:")
                    roots.take(12).forEach { lines.add("   x = ${Fmt.num(it, 8)}") }
                    val ex = try { Numeric.extrema(node, "x", x0, x1) } catch (e: MathError) { emptyList() }
                    lines.add(if (ex.isEmpty()) "Local max/min in view: none" else "Local max/min in view:")
                    ex.take(12).forEach { lines.add("   ${if (it.isMax) "max" else "min"} at (${Fmt.num(it.x, 7)}, ${Fmt.num(it.y, 7)})") }
                    val j = parsed.indices.firstOrNull { it != idx && parsed[it].first != null }
                    if (j != null) {
                        val g = funcs[j]!!
                        val ints = Numeric.roots({ x -> f(x) - g(x) }, x0, x1)
                        lines.add(if (ints.isEmpty()) "y${idx + 1} meets y${j + 1}: nowhere in view" else "y${idx + 1} meets y${j + 1} at:")
                        ints.take(12).forEach { lines.add("   (${Fmt.num(it, 7)}, ${Fmt.num(f(it), 7)})") }
                    }
                }
                report = lines
            }, Modifier.weight(1f))
        }
    }

    report?.let { r ->
        KDialog("Graph analysis", { report = null }) {
            r.forEach { Text(it, style = T.body, color = c.text) }
            Hint("Searched only the part of the graph you can see. Zoom out to look further.")
        }
    }
}

private fun ceil2(x: Double) = kotlin.math.ceil(x)

private class Quad(val pts: FloatArray, val depth: Float, val color: Color)

@Composable
private fun Graph3D() {
    val c = LocalMC.current
    val density = LocalDensity.current
    var text by rememberSaveable { mutableStateOf("sin(sqrt(x^2+y^2))") }
    var range by rememberSaveable { mutableStateOf(6.0) }
    var az by rememberSaveable { mutableStateOf(0.8f) }
    var el by rememberSaveable { mutableStateOf(0.6f) }
    var zoom by rememberSaveable { mutableStateOf(1f) }

    val parsed = remember(text) { parseOrError(text) }
    val n = 31
    val grid: Array<DoubleArray>? = remember(parsed.first, range) {
        val node = parsed.first
        if (node == null) null else {
            val env = Env(angle = AngleMode.RAD)
            Array(n) { i ->
                DoubleArray(n) { j ->
                    env.vars["x"] = -range + 2 * range * i / (n - 1)
                    env.vars["y"] = -range + 2 * range * j / (n - 1)
                    try { eval(node, env).let { if (it.isNaN() || it.isInfinite() || abs(it) > 1e9) Double.NaN else it } } catch (e: MathError) { Double.NaN }
                }
            }
        }
    }
    val zRange = remember(grid) {
        val all = grid?.flatMap { it.toList() }?.filter { !it.isNaN() }
        if (all.isNullOrEmpty()) null else Pair(all.min(), all.max())
    }
    val zMin = zRange?.first
    val zMax = zRange?.second
    val axisPaint = remember(c, density) {
        android.graphics.Paint().apply { isAntiAlias = true; color = c.muted.toArgb(); textSize = with(density) { 12.sp.toPx() } }
    }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KField("z = f(x, y)", text, { text = it }, keyboard = KeyboardType.Text, mono = true)
        parsed.second?.let { Text(it, style = T.small, color = c.danger) }
        val examples = listOf("sin(sqrt(x^2+y^2))", "x^2-y^2", "sin(x)*cos(y)", "exp(-(x^2+y^2))", "x*y/5")
        Chips(examples, -1, { text = examples[it] }, Modifier.fillMaxWidth())
        Chips(listOf("±3", "±6", "±10"), when (range) { 3.0 -> 0; 6.0 -> 1; else -> 2 }, { range = doubleArrayOf(3.0, 6.0, 10.0)[it] }, Modifier.fillMaxWidth())

        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.5.dp, c.line, RoundedCornerShape(22.dp))) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTransformGestures { _, pan, zm, _ ->
                        az += pan.x * 0.01f
                        el = (el + pan.y * 0.01f).coerceIn(-1.4f, 1.4f)
                        zoom = (zoom * zm).coerceIn(0.4f, 4f)
                    }
                },
            ) {
                val g = grid ?: return@Canvas
                val lo = zMin ?: return@Canvas
                val hi = zMax ?: return@Canvas
                val maxAbs = max(abs(lo), abs(hi)).let { if (it == 0.0) 1.0 else it }
                val zs = (range * 0.8) / maxAbs
                val ca = cos(az.toDouble()); val sa = sin(az.toDouble())
                val ce = cos(el.toDouble()); val se = sin(el.toDouble())
                val sc = (min(size.width, size.height) / (range * 3.0)).toFloat() * zoom
                val cx = size.width / 2; val cy = size.height / 2

                fun sxOf(x: Double, y: Double) = x * ca - y * sa
                fun yp(x: Double, y: Double) = x * sa + y * ca
                fun screen(x: Double, y: Double, z: Double): Offset {
                    val up = yp(x, y) * se + z * ce
                    return Offset(cx + (sxOf(x, y) * sc).toFloat(), cy - (up * sc).toFloat())
                }
                fun depth(x: Double, y: Double, z: Double) = (yp(x, y) * ce - z * se).toFloat()

                val low = Color(0xFF8FE3CF); val mid = Color(0xFFFFE29A); val high = Color(0xFFFF9EC0)
                val quads = ArrayList<Quad>(n * n)
                for (i in 0 until n - 1) for (j in 0 until n - 1) {
                    val zz = doubleArrayOf(g[i][j], g[i + 1][j], g[i + 1][j + 1], g[i][j + 1])
                    if (zz.any { it.isNaN() }) continue
                    val xs = doubleArrayOf(-range + 2 * range * i / (n - 1), -range + 2 * range * (i + 1) / (n - 1))
                    val ys = doubleArrayOf(-range + 2 * range * j / (n - 1), -range + 2 * range * (j + 1) / (n - 1))
                    val cornersX = doubleArrayOf(xs[0], xs[1], xs[1], xs[0])
                    val cornersY = doubleArrayOf(ys[0], ys[0], ys[1], ys[1])
                    val pts = FloatArray(8)
                    var dsum = 0f
                    for (k in 0 until 4) {
                        val o = screen(cornersX[k], cornersY[k], zz[k] * zs)
                        pts[k * 2] = o.x; pts[k * 2 + 1] = o.y
                        dsum += depth(cornersX[k], cornersY[k], zz[k] * zs)
                    }
                    val t = if (hi == lo) 0.5f else (((zz.average() - lo) / (hi - lo)).toFloat()).coerceIn(0f, 1f)
                    val col = if (t < 0.5f) lerp(low, mid, t * 2) else lerp(mid, high, (t - 0.5f) * 2)
                    quads.add(Quad(pts, dsum / 4, col))
                }
                quads.sortByDescending { it.depth }
                for (q in quads) {
                    val p = Path()
                    p.moveTo(q.pts[0], q.pts[1]); p.lineTo(q.pts[2], q.pts[3]); p.lineTo(q.pts[4], q.pts[5]); p.lineTo(q.pts[6], q.pts[7]); p.close()
                    drawPath(p, q.color, style = Fill)
                    drawPath(p, c.text.copy(alpha = 0.18f), style = Stroke(1f))
                }
                // axes
                val ext = range
                val axes = listOf(
                    Triple(screen(-ext, 0.0, 0.0), screen(ext, 0.0, 0.0), "x"),
                    Triple(screen(0.0, -ext, 0.0), screen(0.0, ext, 0.0), "y"),
                    Triple(screen(0.0, 0.0, -ext * 0.8), screen(0.0, 0.0, ext * 0.8), "z"),
                )
                for ((a, b, name) in axes) {
                    drawLine(c.muted, a, b, 2f)
                    drawContext.canvas.nativeCanvas.drawText(name, b.x + 6f, b.y - 6f, axisPaint)
                }
            }
        }
        Hint(
            if (zMin != null && zMax != null) "z ranges from ${Fmt.num(zMin, 5)} to ${Fmt.num(zMax, 5)}. Drag to rotate, pinch to zoom."
            else "Type a function of x and y, like sin(x)*cos(y).",
        )
        KButton("Reset view", { az = 0.8f; el = 0.6f; zoom = 1f }, Modifier.fillMaxWidth().padding(bottom = 8.dp), KStyle.Soft)
    }
}
