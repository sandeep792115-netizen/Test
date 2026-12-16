package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeId
import com.example.model.ThemeConfig

@Immutable
data class AuralisExtended(
    val isLight: Boolean,
    val backgroundStart: Color,
    val backgroundEnd: Color,
    val surfaceElevated: Color,
    val surfaceHigh: Color,
    val border: Color,
    val mutedText: Color,
    val glassAlpha: Float,
    val cornerRadius: Dp,
    val config: ThemeConfig,
    val losslessColor: Color = LosslessEmerald,
    val enhanceColor: Color = EnhanceCyan,
    val limiterColor: Color = LimiterCrimson
) {
    val backgroundBrush: Brush
        get() = Brush.verticalGradient(listOf(backgroundStart, backgroundEnd))
}

val LocalAuralisExtended = staticCompositionLocalOf {
    val p = paletteFor(AppThemeId.STUDIO_DARK)
    AuralisExtended(
        isLight = p.isLight,
        backgroundStart = p.background,
        backgroundEnd = p.backgroundEnd,
        surfaceElevated = p.surfaceElevated,
        surfaceHigh = p.surfaceHigh,
        border = p.border,
        mutedText = p.onSurfaceMuted,
        glassAlpha = p.glassAlpha,
        cornerRadius = 18.dp,
        config = ThemeConfig()
    )
}

@Composable
fun AuralisTheme(
    config: ThemeConfig = ThemeConfig(),
    dynamicArtworkAccentArgb: Long? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val base = paletteFor(config.themeId)

    val dynamicScheme = if (config.themeId == AppThemeId.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else null

    val resolvedPrimary = when {
        config.customAccentArgb != null -> Color(config.customAccentArgb.toInt())
        config.themeId == AppThemeId.DYNAMIC_ARTWORK && dynamicArtworkAccentArgb != null -> Color(dynamicArtworkAccentArgb.toInt())
        dynamicScheme != null -> dynamicScheme.primary
        else -> base.primary
    }
    val resolvedOnPrimary = if (resolvedPrimary.luminance() > 0.52f) Color(0xFF101010) else Color(0xFFFFFFFF)

    val resolvedBgStart = when {
        config.customBackgroundArgb != null -> Color(config.customBackgroundArgb.toInt())
        config.themeId == AppThemeId.DYNAMIC_ARTWORK && dynamicArtworkAccentArgb != null ->
            lerpColor(Color(0xFF0A0B0E), resolvedPrimary, 0.14f)
        dynamicScheme != null -> dynamicScheme.background
        else -> base.background
    }
    val resolvedBgEnd = when {
        config.customGradientEndArgb != null -> Color(config.customGradientEndArgb.toInt())
        config.themeId == AppThemeId.DYNAMIC_ARTWORK && dynamicArtworkAccentArgb != null ->
            lerpColor(Color(0xFF0E1016), resolvedPrimary, 0.06f)
        dynamicScheme != null -> dynamicScheme.surfaceContainerLow
        else -> base.backgroundEnd
    }

    val isLight = resolvedBgStart.luminance() > 0.55f
    val colorScheme = if (isLight) {
        lightColorScheme(
            primary = resolvedPrimary,
            onPrimary = resolvedOnPrimary,
            secondary = base.secondary,
            background = resolvedBgStart,
            onBackground = base.onBackground,
            surface = base.surface,
            onSurface = base.onBackground,
            surfaceVariant = base.surfaceHigh,
            onSurfaceVariant = base.onSurfaceMuted,
            outline = base.border,
            error = LimiterCrimson
        )
    } else {
        darkColorScheme(
            primary = resolvedPrimary,
            onPrimary = resolvedOnPrimary,
            secondary = dynamicScheme?.secondary ?: base.secondary,
            background = resolvedBgStart,
            onBackground = base.onBackground,
            surface = base.surface.copy(alpha = base.glassAlpha),
            onSurface = base.onBackground,
            surfaceVariant = base.surfaceHigh,
            onSurfaceVariant = base.onSurfaceMuted,
            outline = base.border,
            error = LimiterCrimson
        )
    }

    val r = config.cornerRadiusDp.coerceIn(0f, 32f)
    val shapes = Shapes(
        small = RoundedCornerShape((r * 0.5f).dp),
        medium = RoundedCornerShape(r.dp),
        large = RoundedCornerShape((r + 6f).dp),
        extraLarge = RoundedCornerShape((r + 12f).dp)
    )

    val ext = AuralisExtended(
        isLight = isLight,
        backgroundStart = resolvedBgStart,
        backgroundEnd = resolvedBgEnd,
        surfaceElevated = base.surfaceElevated.copy(alpha = base.glassAlpha),
        surfaceHigh = base.surfaceHigh.copy(alpha = base.glassAlpha),
        border = base.border,
        mutedText = base.onSurfaceMuted,
        glassAlpha = base.glassAlpha,
        cornerRadius = r.dp,
        config = config
    )

    CompositionLocalProvider(LocalAuralisExtended provides ext) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typographyFor(config.fontChoice),
            shapes = shapes,
            content = content
        )
    }
}

fun lerpColor(a: Color, b: Color, t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * c,
        green = a.green + (b.green - a.green) * c,
        blue = a.blue + (b.blue - a.blue) * c,
        alpha = a.alpha + (b.alpha - a.alpha) * c
    )
}
