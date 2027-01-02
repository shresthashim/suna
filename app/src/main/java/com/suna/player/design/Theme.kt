package com.suna.player.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suna.player.R
import com.suna.player.data.Options
import com.suna.player.data.Pref

val Ink = Color(0xff131210)
val Paper = Color(0xfffff7ea)
val Ember = Color(0xffff7849)
val accents = linkedMapOf(
    "Ember" to (Ember to Color(0xffa93407)),
    "Fern" to (Color(0xff9ed3aa) to Color(0xff1c633b)),
    "Sky" to (Color(0xff9acaff) to Color(0xff145993)),
    "Orchid" to (Color(0xffc8aff7) to Color(0xff69439b)),
    "Honey" to (Color(0xffffcc75) to Color(0xff835204)),
)
val LocalDark = staticCompositionLocalOf { true }
val LocalMotion = staticCompositionLocalOf { true }
val LocalHaptics = staticCompositionLocalOf { true }
val LocalLabels = staticCompositionLocalOf { true }

val largeText @Composable get() = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
val colors @Composable get() = MaterialTheme.colorScheme
val type @Composable get() = MaterialTheme.typography

object Dimensions {
    val edge = 20.dp
    val gutter = 12.dp
    val touch = 48.dp
    val miniElevation = 2.dp
    val modalElevation = 6.dp
}

private val jakarta = FontFamily(
    *listOf(400, 500, 600, 700, 800).map {
        Font(R.font.jakarta, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    }.toTypedArray()
)
private fun style(size: Int, height: Int, weight: Int, tracking: Float = 0f) =
    TextStyle(fontFamily = jakarta, fontSize = size.sp, lineHeight = height.sp,
        fontWeight = FontWeight(weight), letterSpacing = tracking.sp)

private val text = Typography(
    displaySmall = style(38, 46, 700, -1.3f),
    headlineLarge = style(34, 42, 700, -1.2f),
    headlineMedium = style(28, 36, 700, -.8f),
    headlineSmall = style(24, 32, 700, -.6f),
    titleLarge = style(20, 28, 700, -.4f),
    titleMedium = style(16, 23, 600),
    titleSmall = style(14, 20, 600),
    bodyLarge = style(16, 25, 400),
    bodyMedium = style(14, 21, 400),
    bodySmall = style(12, 18, 500),
    labelLarge = style(15, 21, 700),
    labelMedium = style(13, 18, 600),
    labelSmall = style(11, 16, 600),
)

@Composable
fun SunaTheme(options: Options, content: @Composable () -> Unit) {
    val theme = options[Pref.theme]
    val dark = when (theme) {
        "Light" -> false
        "Adaptive" -> isSystemInDarkTheme()
        else -> true
    }
    val accent = accents[options[Pref.accent]] ?: accents.values.first()
    val palette = sunaPalette(dark, theme == "AMOLED", accent)
    CompositionLocalProvider(LocalDark provides dark, LocalMotion provides options[Pref.motion],
        LocalHaptics provides options[Pref.haptics], LocalLabels provides options[Pref.labels]) {
        MaterialTheme(colorScheme = palette, typography = text,
            shapes = Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp)), content = content)
    }
}

internal fun sunaPalette(dark: Boolean, amoled: Boolean, accent: Pair<Color, Color>): ColorScheme {
    val background = if (amoled) Color.Black else Color(0xff111110)
    return if (dark) darkColorScheme(
        primary = accent.first, onPrimary = Ink, secondary = accent.first,
        primaryContainer = accent.first.copy(alpha = .14f), onPrimaryContainer = accent.first,
        secondaryContainer = Color(0xff36332f), onSecondaryContainer = Paper,
        background = background, onBackground = Paper, surface = background, onSurface = Paper,
        surfaceContainer = Color(0xff22211f), surfaceContainerHigh = Color(0xff2c2b29),
        surfaceContainerHighest = Color(0xff33312f), surfaceVariant = Color(0xff2b2927),
        onSurfaceVariant = Color(0xffb5b1aa), outline = Color(0xff928e87),
        outlineVariant = Color(0xff3c3936), error = Color(0xffffaa98)
    ) else lightColorScheme(
        primary = accent.second, onPrimary = Color.White, secondary = accent.second,
        primaryContainer = accent.second.copy(alpha = .11f), onPrimaryContainer = accent.second,
        secondaryContainer = Color(0xffe9e4dc), onSecondaryContainer = Ink,
        background = Color(0xfffcfaf6), onBackground = Ink, surface = Color(0xfffcfaf6), onSurface = Ink,
        surfaceContainer = Color(0xffefebe5), surfaceContainerHigh = Color(0xffeae5dc),
        surfaceContainerHighest = Color(0xffded8ce), surfaceVariant = Color(0xffede7df),
        onSurfaceVariant = Color(0xff635f59), outline = Color(0xff75706a), outlineVariant = Color(0xffd7d1c7)
    )
}

/** Restrained cover highlights keep small secondary labels readable on high-key art. */
internal object MediaColors {
    val featureBase = Color(0xff211e1c)
    val featureCredit = Paper.copy(alpha = .84f)
    fun featureTint(cover: Color) = cover.copy(alpha = if (cover.luminance() > .42f) .26f else .38f)
    // Choose the nearest lighter/darker shade with sufficient contrast for controls and glyphs.
    fun playerAccent(cover: Color, background: Color, onPrimary: Color, dark: Boolean): Color {
        fun ratio(a: Color, b: Color): Float {
            val x = a.luminance() + .05f
            val y = b.luminance() + .05f
            return maxOf(x, y) / minOf(x, y)
        }
        val end = if (dark) Paper else Ink
        for (step in 0..20) {
            val color = lerp(cover, end, step / 20f)
            if (ratio(color, onPrimary) >= 4.5f && ratio(color, background) >= 4.5f) return color
        }
        return end
    }

    fun playerTop(base: Color, cover: Color, dark: Boolean) = lerp(base, cover, if (dark) .33f else .22f)
    fun albumLabel(text: Color) = text.copy(alpha = .8f)
    fun miniBackground(base: Color, cover: Color) = lerp(base, cover, .18f)
    fun miniLabel(text: Color) = text.copy(alpha = .76f)
    val videoText = Color.Black.copy(alpha = .60f)
    val videoControls = Color.Black.copy(alpha = .46f)
    val videoScrim = Brush.verticalGradient(0f to videoText, .22f to videoText,
        .46f to videoControls, .66f to videoText, 1f to videoText)
}
