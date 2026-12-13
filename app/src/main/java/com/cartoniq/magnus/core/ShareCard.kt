package com.cartoniq.magnus.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.cartoniq.magnus.R
import java.io.File

/** Draws a sketchbook-style card for a calculation and opens the share sheet. Nothing is uploaded by MAGNUS. */
object ShareCard {
    private const val W = 1080
    private const val H = 640

    fun share(ctx: Context, expr: String, answer: String) {
        try {
            val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val ink = 0xFF1F1B2E.toInt()
            c.drawColor(0xFFFBF5E6.toInt())
            val hand = ResourcesCompat.getFont(ctx, R.font.patrickhand_400) ?: Typeface.DEFAULT
            val title = ResourcesCompat.getFont(ctx, R.font.caveat_bold) ?: Typeface.DEFAULT_BOLD
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x221F1B2E; strokeWidth = 2f }
            var y = 120f; while (y < H) { c.drawLine(0f, y, W.toFloat(), y, line); y += 64f }
            val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; style = Paint.Style.STROKE; strokeWidth = 8f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
            val box = Path().apply { moveTo(46f, 52f); lineTo(1036f, 44f); lineTo(1040f, 596f); lineTo(40f, 600f); close() }
            c.drawPath(box, pen)
            fun text(s: String, tf: Typeface, size: Float, col: Int, x: Float, baseline: Float) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = size; color = col }
                var t = s; while (p.measureText(t) > W - 2 * x && t.length > 4) t = t.dropLast(2)
                if (t != s) t = t.trimEnd() + "…"
                c.drawText(t, x, baseline, p)
            }
            text("MAGNUS", title, 76f, ink, 90f, 140f)
            text(expr, hand, 52f, 0xFF5B5470.toInt(), 90f, 280f)
            val hl = Paint().apply { color = 0x99FF9BD5.toInt() }
            c.drawRect(86f, 420f, 560f, 470f, hl)
            var size = 150f
            val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = title; color = ink }
            while (size > 50f) { ap.textSize = size; if (ap.measureText("= $answer") <= W - 180f) break; size -= 6f }
            c.drawText("= $answer", 90f, 470f, ap)
            text("Beyond Calculation", hand, 38f, 0xFF5B5470.toInt(), 90f, 560f)
            val dir = File(ctx.cacheDir, "scans").apply { mkdirs() }
            val f = File(dir, "magnus_result.png")
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(send, "Share result").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Actions.toast(ctx, "Couldn't make the picture")
        }
    }
}
