package com.earworm.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.earworm.app.R
import com.earworm.core.Track

/** Text and outlines on top of any bright colour, in both themes. */
val Ink = Color(0xFF241B3A)

@Immutable
data class Palette(
    val paper: Color,
    val surface: Color,
    /** The empty tunnel, tracks of progress bars and other quiet fills. */
    val tunnel: Color,
    val edge: Color,
    val text: Color,
    val textSoft: Color,
    val right: Color,
    val rightSoft: Color,
    val wrong: Color,
    val wrongSoft: Color,
    /** The worm's headphones, which have to stand out from the page. */
    val headphones: Color,
    val gold: Color = Color(0xFFFFB81F),
)

private val Light = Palette(
    paper = Color(0xFFF6F4FC),
    surface = Color(0xFFFFFFFF),
    tunnel = Color(0xFFE6E0F3),
    edge = Color(0xFFD5CDE8),
    text = Ink,
    textSoft = Color(0xFF645A7E),
    right = Color(0xFF12805C),
    rightSoft = Color(0xFFD3F5E6),
    wrong = Color(0xFFBE2459),
    wrongSoft = Color(0xFFFDE0EA),
    headphones = Ink,
)

private val Dark = Palette(
    paper = Color(0xFF171226),
    surface = Color(0xFF241D38),
    tunnel = Color(0xFF332A4D),
    edge = Color(0xFF473C67),
    text = Color(0xFFF3EFFC),
    textSoft = Color(0xFFB6ACCF),
    right = Color(0xFF5FE0B0),
    rightSoft = Color(0xFF173F37),
    wrong = Color(0xFFFF8FB3),
    wrongSoft = Color(0xFF4C1D35),
    headphones = Color(0xFF8F80C4),
)

private val LocalPalette = staticCompositionLocalOf { Light }

val palette: Palette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

/** The worm takes on the colour of the track it is digging through. */
val Track.color: Color
    get() = when (this) {
        Track.PITCH -> Color(0xFFFF7A59)
        Track.NOTES -> Color(0xFFFFB81F)
        Track.INTERVALS -> Color(0xFF93D34E)
        Track.CHORDS -> Color(0xFF35C9A5)
        Track.SCALES -> Color(0xFF4CB8F5)
        Track.TEMPO -> Color(0xFF8C9BFF)
        Track.METER -> Color(0xFFC792FF)
        Track.WORDS -> Color(0xFFFF8CBB)
    }

fun Color.shaded(amount: Float = 0.24f): Color = lerp(this, Ink, amount)

private val Bricolage = FontFamily(
    Font(R.font.bricolage_medium, FontWeight.Medium),
    Font(R.font.bricolage_bold, FontWeight.Bold),
    Font(R.font.bricolage_extrabold, FontWeight.ExtraBold),
)

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) =
    TextStyle(fontFamily = Bricolage, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = tracking.sp)

private val Type = Typography(
    displayLarge = style(52, 54, FontWeight.ExtraBold, -1.2),
    displayMedium = style(38, 41, FontWeight.ExtraBold, -0.8),
    headlineLarge = style(30, 34, FontWeight.ExtraBold, -0.5),
    headlineMedium = style(25, 30, FontWeight.ExtraBold, -0.3),
    titleLarge = style(21, 26, FontWeight.Bold, -0.2),
    titleMedium = style(17, 22, FontWeight.Bold),
    titleSmall = style(15, 20, FontWeight.Bold),
    bodyLarge = style(17, 24, FontWeight.Medium),
    bodyMedium = style(15, 21, FontWeight.Medium),
    bodySmall = style(13, 18, FontWeight.Medium),
    labelLarge = style(17, 22, FontWeight.Bold),
    labelMedium = style(13, 17, FontWeight.Bold),
    labelSmall = style(12, 16, FontWeight.Bold),
)

@Composable
fun EarwormTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val palette = if (dark) Dark else Light
    val base = if (dark) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = base.copy(
                primary = palette.text,
                onPrimary = palette.paper,
                secondary = palette.gold,
                onSecondary = Ink,
                background = palette.paper,
                onBackground = palette.text,
                surface = palette.paper,
                onSurface = palette.text,
                onSurfaceVariant = palette.textSoft,
                surfaceContainer = palette.surface,
                surfaceContainerLow = palette.surface,
                surfaceContainerHigh = palette.surface,
                surfaceContainerHighest = palette.tunnel,
                outline = palette.edge,
                outlineVariant = palette.edge,
                error = palette.wrong,
                onError = palette.paper,
            ),
            typography = Type,
            content = content,
        )
    }
}
