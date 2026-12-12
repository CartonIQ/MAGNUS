package com.cartoniq.magnus.ui.tools

import kotlinx.coroutines.launch
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.cartoniq.magnus.core.Actions
import com.cartoniq.magnus.engine.Env
import com.cartoniq.magnus.engine.Fmt
import com.cartoniq.magnus.engine.MathError
import com.cartoniq.magnus.engine.evaluate
import com.cartoniq.magnus.ui.components.Hint
import com.cartoniq.magnus.ui.components.KButton
import com.cartoniq.magnus.ui.components.KCard
import com.cartoniq.magnus.ui.components.KField
import com.cartoniq.magnus.ui.components.KStyle
import com.cartoniq.magnus.ui.components.LocalNavigate
import com.cartoniq.magnus.ui.components.MessageCard
import com.cartoniq.magnus.ui.components.Mood
import com.cartoniq.magnus.ui.components.ToolColumn
import com.cartoniq.magnus.ui.theme.LocalMC
import com.cartoniq.magnus.ui.theme.T
import com.cartoniq.magnus.viewmodel.AppViewModel
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Turns raw OCR text into something the maths engine can read. */
private fun cleanMath(raw: String): String {
    var s = raw
    // roots: "√16" -> "sqrt(16)", "√(x)" -> "sqrt(x)"
    s = s.replace(Regex("√\\s*(\\d+(?:\\.\\d+)?)"), "sqrt($1)").replace(Regex("√\\s*\\("), "sqrt(").replace("√", "sqrt")
    val map = mapOf(
        '—' to "-", '–' to "-", '−' to "-", '‒' to "-", '×' to "*", '✕' to "*", '∗' to "*", '·' to "*", '⋅' to "*", '÷' to "/", '∶' to "/",
        'π' to "pi", '²' to "^2", '³' to "^3", '¹' to "^1", '⁴' to "^4", '⁵' to "^5", '⁶' to "^6", '⁷' to "^7", '⁸' to "^8", '⁹' to "^9", '⁰' to "^0",
        '½' to "(1/2)", '¼' to "(1/4)", '¾' to "(3/4)", '⅓' to "(1/3)", '⅔' to "(2/3)", '[' to "(", ']' to ")", '{' to "(", '}' to ")", '＝' to "=", '％' to "%",
        '\u00A0' to " ", '|' to "1",
    )
    s = buildString { s.forEach { append(map[it] ?: it.toString()) } }
    // letters the camera often confuses with digits, only when sitting between digits
    s = s.replace(Regex("(?<=\\d)[Oo](?![A-Za-z])|(?<![A-Za-z])[Oo](?=\\d)"), "0")
        .replace(Regex("(?<=\\d)[lI](?![A-Za-z])|(?<![A-Za-z])[lI](?=\\d)"), "1")
        .replace(Regex("(?<=\\d)[Ss](?=\\d)"), "5")
    s = s.replace(Regex("(?<=\\d),(?=\\d{3}(?!\\d))"), "")           // 1,000 -> 1000
    s = s.replace(Regex("(?<=[0-9)])\\s*[xX]\\s*(?=[0-9(])"), " * ")   // 3 x 4 -> 3 * 4
    s = s.replace(Regex("(?<=[0-9])\\s*:\\s*(?=[0-9])"), " / ")
    val lines = s.lines().map { l ->
        l.trim().replace(Regex("^\\(?\\d{1,2}[.)]\\s+(?=\\S)"), "").trim().trimEnd('=', '?', '.').trim()   // drop "1." or "2)" numbering
    }.filter { it.isNotBlank() }
    val withDigits = lines.filter { l -> l.any { it.isDigit() } }
    return (if (withDigits.isNotEmpty()) withDigits else lines).joinToString("\n")
}

/** Loads a photo at a sensible size (big camera photos can run out of memory) and reads its rotation. */
private fun loadForOcr(ctx: android.content.Context, uri: Uri): Pair<Bitmap, Int>? = try {
    val cr = ctx.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
    val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    val rot = cr.openInputStream(uri)?.use {
        when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90; 3 -> 180; 8 -> 270; else -> 0 }
    } ?: 0
    if (bmp == null) null else bmp to rot
} catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }

@Composable
fun ScanScreen(vm: AppViewModel) {
    val c = LocalMC.current
    val ctx = LocalContext.current
    val nav = LocalNavigate.current
    var imageUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        // tidy up old temporary photos (they live only in the app's private cache)
        withContext(Dispatchers.IO) {
            File(ctx.cacheDir, "scans").listFiles()?.forEach { f ->
                if (System.currentTimeMillis() - f.lastModified() > 24L * 3600_000L) f.delete()
            }
        }
    }

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun recognize(uri: Uri) {
        busy = true; status = ""; result = ""
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { loadForOcr(ctx, uri) }
            if (loaded == null) { busy = false; status = "I couldn't open that picture."; return@launch }
            val rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            rec.process(InputImage.fromBitmap(loaded.first, loaded.second))
                .addOnSuccessListener { r ->
                    busy = false; rec.close()
                    text = cleanMath(r.text)
                    status = if (text.isBlank()) "I couldn't find any text in that picture. Try a closer, brighter, straighter photo." else ""
                }
                .addOnFailureListener { busy = false; rec.close(); status = "I couldn't read that picture. Try another one." }
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { imageUri = uri; recognize(uri) }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pending
        if (ok && u != null) { imageUri = u; recognize(u) }
    }

    val preview by produceState<Bitmap?>(null, imageUri) {
        val u = imageUri
        value = if (u == null) null else withContext(Dispatchers.IO) {
            loadForOcr(ctx, u)?.let { (b, rot) ->
                if (rot == 0) b else android.graphics.Bitmap.createBitmap(b, 0, 0, b.width, b.height, android.graphics.Matrix().apply { postRotate(rot.toFloat()) }, true)
            }
        }
    }

    ToolColumn {
        KCard(Modifier.fillMaxWidth()) {
            Text("Scan maths from a photo", style = T.h2, color = c.text)
            Text("Take a picture of a printed equation or exercise, or pick one from your gallery. Reading happens on your phone and the picture never leaves it.", style = T.body, color = c.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KButton("Take photo", {
                    val dir = File(ctx.cacheDir, "scans").apply { mkdirs() }
                    val f = File.createTempFile("scan_", ".jpg", dir)
                    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
                    pending = uri
                    camera.launch(uri)
                }, Modifier.weight(1f), enabled = !busy)
                KButton("From gallery", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f), KStyle.Soft, enabled = !busy)
            }
        }

        preview?.let { bmp ->
            Image(bmp.asImageBitmap(), contentDescription = "Your picture", contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(20.dp)))
        }
        if (busy) MessageCard("Reading the picture…", Mood.Think)
        if (status.isNotEmpty()) MessageCard(status)

        if (text.isNotEmpty() || imageUri != null) {
            KCard(Modifier.fillMaxWidth()) {
                KField("What I read (fix any mistakes)", text, { text = it; result = "" }, keyboard = KeyboardType.Text, singleLine = false, minLines = 3, mono = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KButton("Calculate", {
                        val tried = text.lines().filter { it.isNotBlank() }.map { l -> runCatching { Fmt.num(evaluate(l, Env(angle = vm.angle))) } }
                        result = tried.firstNotNullOfOrNull { it.getOrNull() }
                            ?: "Can't calculate that directly (${(tried.firstOrNull()?.exceptionOrNull() as? MathError)?.message ?: "not a plain expression"}). Try the solver."
                    }, Modifier.weight(1f), enabled = text.isNotBlank())
                    KButton("Open in solver", { vm.sendToSolver(text.replace("\n", "; ").trim()); nav("tool/solver") }, Modifier.weight(1f), KStyle.Soft, enabled = text.isNotBlank())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KButton("Copy text", { Actions.copy(ctx, "MAGNUS scan", text) }, Modifier.weight(1f), KStyle.Ghost, enabled = text.isNotBlank())
                    KButton("To calculator", { vm.sendToScientific(text.lines().firstOrNull { it.isNotBlank() } ?: ""); nav("tool/scientific") }, Modifier.weight(1f), KStyle.Ghost, enabled = text.isNotBlank())
                }
            }
            if (result.isNotEmpty()) {
                KCard(Modifier.fillMaxWidth(), tint = c.pastel[1]) {
                    Text("Result", style = T.small, color = c.muted)
                    Text(result, style = T.h2, color = c.text)
                    if (!result.startsWith("Can't")) KButton("Save", {
                        vm.addHistory("scan", text.lines().firstOrNull { it.isNotBlank() } ?: "", result); Actions.toast(ctx, "Saved to History")
                    }, Modifier.fillMaxWidth(), KStyle.Soft)
                }
            }
        }
        Hint("Works best with clear printed text. Handwriting and fractions drawn on two lines are often misread, so always check what I read before trusting a result.")
    }
}
