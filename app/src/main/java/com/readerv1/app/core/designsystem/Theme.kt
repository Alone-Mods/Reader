package com.readerv1.app.core.designsystem

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class ImageQuality(
    val displayName: String,
    val maxWidth: Int,
    val maxHeight: Int,
    val bitmapConfig: Bitmap.Config,
    val useDataSaver: Boolean,
) {
    MAX("Max Quality", 2048, 8192, Bitmap.Config.ARGB_8888, false),
    MEDIUM("Medium", 1080, 3072, Bitmap.Config.ARGB_8888, true),
    DATA_SAVER("Data Saver", 720, 2048, Bitmap.Config.RGB_565, true),
}

enum class ThemePreset(
    val displayName: String,
    val accentColor: Color,
) {
    VOID_GLOW("Void & Glow", Color(0xFFFFFFFF)),
    STAR_STREAM("Star Stream", Color(0xFF5CA8FF)),
    CRIMSON_FABLE("Crimson", Color(0xFFFF4D6D)),
    EMERALD_MATRIX("Emerald", Color(0xFF38E58C)),
    AMETHYST_NEBULA("Amethyst", Color(0xFFB784FF)),
    DYNAMIC_YOU("Material You", Color(0xFFD0BCFF)),
}

object ReaderColors {
    val PitchBlack = Color(0xFF000000)
    val SlateDark = Color(0xFF0E0F15)
    val ObsidianSurface = Color(0xFF0A0A0E)
    val ElevatedGlass = Color(0xCC101016)
    val GlowWhite = Color(0xFFFFFFFF)
    val SoftWhite = Color(0xB8FFFFFF)
    val MutedWhite = Color(0x66FFFFFF)
    val HairlineBorder = Color(0x2EFFFFFF)

    // Optional ORV [System] holographic blue palette
    val OrvSystemBlue = Color(0xFF125BD4)
    val OrvSystemBlueDeep = Color(0xFF092A66)
    val OrvSystemBlueGlow = Color(0xFF7EC8FF)
}

@Immutable
data class GlassConfig(
    val intensity: Float = 0.85f,
    val glowEnabled: Boolean = true,
    val useOrvBlueSystemDialogs: Boolean = true,
    val themePreset: ThemePreset = ThemePreset.VOID_GLOW,
    val amoledBlack: Boolean = true,
    val imageQuality: ImageQuality = ImageQuality.MAX,
)

@Immutable
data class ThemePalette(
    val accent: Color = ReaderColors.GlowWhite,
    val onAccent: Color = ReaderColors.PitchBlack,
    val background: Color = ReaderColors.PitchBlack,
    val cardSurface: Color = Color(0xFF0E0E14),
)

val LocalGlassConfig = staticCompositionLocalOf { GlassConfig() }
val LocalThemePalette = staticCompositionLocalOf { ThemePalette() }

private val ReaderTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = ReaderColors.GlowWhite,
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = ReaderColors.GlowWhite,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = ReaderColors.GlowWhite,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = ReaderColors.SoftWhite,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        color = ReaderColors.SoftWhite,
    ),
)

@Composable
fun ReaderV1Theme(
    glassConfig: GlassConfig = GlassConfig(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val resolvedAccent = if (
        glassConfig.themePreset == ThemePreset.DYNAMIC_YOU &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        dynamicDarkColorScheme(context).primary
    } else {
        glassConfig.themePreset.accentColor
    }

    val onAccent = if (resolvedAccent.luminance() > 0.45f) Color.Black else Color.White
    val bg = if (glassConfig.amoledBlack) ReaderColors.PitchBlack else ReaderColors.SlateDark
    val cardBg = if (glassConfig.amoledBlack) Color(0xFF0E0E14) else Color(0xFF161822)

    val palette = ThemePalette(
        accent = resolvedAccent,
        onAccent = onAccent,
        background = bg,
        cardSurface = cardBg,
    )

    val colorScheme = darkColorScheme(
        primary = resolvedAccent,
        onPrimary = onAccent,
        secondary = resolvedAccent.copy(alpha = 0.78f),
        onSecondary = onAccent,
        background = bg,
        onBackground = ReaderColors.GlowWhite,
        surface = cardBg,
        onSurface = ReaderColors.GlowWhite,
        surfaceVariant = ReaderColors.ElevatedGlass,
        onSurfaceVariant = ReaderColors.SoftWhite,
        outline = ReaderColors.HairlineBorder,
        error = ReaderColors.OrvSystemBlueGlow,
    )

    CompositionLocalProvider(
        LocalGlassConfig provides glassConfig,
        LocalThemePalette provides palette,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ReaderTypography,
            content = content,
        )
    }
}
