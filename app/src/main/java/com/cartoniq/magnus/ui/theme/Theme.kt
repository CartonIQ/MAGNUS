package com.cartoniq.magnus.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.cartoniq.magnus.R
import com.cartoniq.magnus.core.Flow

/**
 * MAGNUS design tokens.
 * Identity: "paper & ink". Warm paper surfaces, one ink colour for outlines, text and primary actions,
 * a single sakura accent, and small flat pastel tints for categories. No gradients.
 */
data class MColors(
    val bg: Color,          // page
    val surface: Color,     // fields, panels
    val surface2: Color,    // quiet fills (function keys, inactive chips)
    val line: Color,        // hairlines
    val ink: Color,         // outlines + primary button fill
    val onInk: Color,
    val shadow: Color,      // hard offset shadow of "sticker" blocks
    val text: Color,
    val muted: Color,
    val primary: Color,     // accent FILL (always paired with ink text)
    val onPrimary: Color,
    val accentText: Color,  // accent for TEXT (meets contrast on bg)
    val pastel: List<Color>, // soft tints: 0 pink, 1 butter, 2 mint, 3 sky, 4 lilac, 5 peach
    val tile: List<Color>,   // stronger flat colours for icon tiles
    val danger: Color,
    val gold: Color,
    val isDark: Boolean,
)

val Accents = listOf("Sakura", "Lavender", "Matcha", "Peach")
private val AccentFillLight = listOf(Color(0xFFFF78C8), Color(0xFFBDA5FF), Color(0xFF5FCB9F), Color(0xFFFF9B63))
private val AccentTextLight = listOf(Color(0xFFA8246F), Color(0xFF5B3FC4), Color(0xFF1E7F58), Color(0xFFB04A14))
private val AccentFillDark = listOf(Color(0xFFFF8FD0), Color(0xFFBDA5FF), Color(0xFF78DDB1), Color(0xFFFFAB7C))

fun accentSwatch(i: Int, dark: Boolean): Color = (if (dark) AccentFillDark else AccentFillLight)[i.coerceIn(0, 3)]

fun mColors(dark: Boolean, accent: Int): MColors {
    val a = accent.coerceIn(0, 3)
    return if (!dark) MColors(
        bg = Color(0xFFFBF5E6), surface = Color(0xFFFFFDF6), surface2 = Color(0xFFF3E9D2), line = Color(0xB31F1B2E),
        ink = Color(0xFF1F1B2E), onInk = Color(0xFFFFFDF6), shadow = Color(0xFF1F1B2E),
        text = Color(0xFF1F1B2E), muted = Color(0xFF5B5470),
        primary = AccentFillLight[a], onPrimary = Color(0xFF17101E), accentText = AccentTextLight[a],
        pastel = List(6) { if (it % 2 == 0) AccentFillLight[a].copy(alpha = 0.18f) else Color(0xFFEDE6FF) },
        tile = List(6) { if (it % 2 == 0) AccentFillLight[a] else Color(0xFFBDA5FF) }, danger = Color(0xFFB3261E), gold = Color(0xFF8A5A00), isDark = false,
    ) else MColors(
        bg = Color(0xFF09070D), surface = Color(0xFF17101E), surface2 = Color(0xFF231830), line = Color(0xFF3A2A49),
        ink = Color(0xFFFFF4FC), onInk = Color(0xFF09070D), shadow = Color(0xFF000000),
        text = Color(0xFFFFF4FC), muted = Color(0xFFBBAAC4),
        primary = AccentFillDark[a], onPrimary = Color(0xFF17101E), accentText = AccentFillDark[a],
        pastel = List(6) { if (it % 2 == 0) AccentFillDark[a].copy(alpha = 0.22f) else Color(0xFF2E2345) },
        tile = List(6) { if (it % 2 == 0) AccentFillDark[a] else Color(0xFFBDA5FF) }, danger = Color(0xFFFFB4AB), gold = Color(0xFFFFD479), isDark = true,
    )
}

val LocalMC = staticCompositionLocalOf { mColors(false, 0) }

// Hand-drawn pair (SIL OFL): Caveat for headings, Patrick Hand for text. See licenses/.
val Display = FontFamily(
    Font(R.font.caveat_bold, FontWeight.Normal), Font(R.font.caveat_bold, FontWeight.Medium),
    Font(R.font.caveat_bold, FontWeight.SemiBold), Font(R.font.caveat_bold, FontWeight.Bold),
)
val Body = FontFamily(
    Font(R.font.patrickhand_400, FontWeight.Normal), Font(R.font.patrickhand_400, FontWeight.Medium),
    Font(R.font.patrickhand_400, FontWeight.SemiBold), Font(R.font.patrickhand_400, FontWeight.Bold),
)

object T {
    val title = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 30.sp)
    val h2 = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    val body = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp)
    val small = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp)
    val label = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 1.1.sp)
    val big = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 42.sp)
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 14.sp)
}

@Composable
fun MagnusTheme(mode: Int, accent: Int, content: @Composable () -> Unit) {
    val dark = Flow.resolveDark(mode, isSystemInDarkTheme())
    val c = mColors(dark, accent)
    val scheme = if (dark) darkColorScheme(
        primary = c.primary, onPrimary = c.onPrimary, background = c.bg, onBackground = c.text,
        surface = c.surface, onSurface = c.text, surfaceVariant = c.surface2, outline = c.line,
    ) else lightColorScheme(
        primary = c.primary, onPrimary = c.onPrimary, background = c.bg, onBackground = c.text,
        surface = c.surface, onSurface = c.text, surfaceVariant = c.surface2, outline = c.line,
    )
    val d = androidx.compose.ui.platform.LocalDensity.current
    CompositionLocalProvider(
        LocalMC provides c,
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, d.fontScale * com.cartoniq.magnus.core.UiPrefs.textScale),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
