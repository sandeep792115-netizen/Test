package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.model.AppThemeId

// Semantic audiophile telemetry accents
val LosslessEmerald = Color(0xFF34D399)
val EnhanceCyan = Color(0xFF38BDF8)
val LimiterCrimson = Color(0xFFF87171)
val AnalogAmber = Color(0xFFF2A93B)

data class AuralisPalette(
    val isLight: Boolean,
    val background: Color,
    val backgroundEnd: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHigh: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onBackground: Color,
    val onSurfaceMuted: Color,
    val border: Color,
    val glassAlpha: Float = 0.92f
)

val AccentSwatchOptions: List<Pair<String, Long>> = listOf(
    "Brass Amber" to 0xFFF2A93BL,
    "Studio Emerald" to 0xFF1DB954L,
    "Signal Cyan" to 0xFF38BDF8L,
    "Electric Violet" to 0xFFA78BFAL,
    "Crimson Ruby" to 0xFFF43F5EL,
    "Coral Sunset" to 0xFFFB7185L,
    "Copper Rose" to 0xFFE89B72L,
    "Champagne Gold" to 0xFFE5C88AL,
    "Mint Teal" to 0xFF2DD4BFL,
    "Neon Magenta" to 0xFFE879F9L
)

fun paletteFor(themeId: AppThemeId): AuralisPalette = when (themeId) {
    AppThemeId.AMOLED_BLACK -> AuralisPalette(
        isLight = false,
        background = Color(0xFF000000),
        backgroundEnd = Color(0xFF07080B),
        surface = Color(0xFF0B0C10),
        surfaceElevated = Color(0xFF12141B),
        surfaceHigh = Color(0xFF1A1D26),
        primary = Color(0xFFF2A93B),
        onPrimary = Color(0xFF140D02),
        secondary = Color(0xFF38BDF8),
        onBackground = Color(0xFFF5F3EE),
        onSurfaceMuted = Color(0xFF9196A3),
        border = Color(0xFF222633)
    )
    AppThemeId.PURE_BLACK -> AuralisPalette(
        isLight = false,
        background = Color(0xFF000000),
        backgroundEnd = Color(0xFF000000),
        surface = Color(0xFF000000),
        surfaceElevated = Color(0xFF0C0C0C),
        surfaceHigh = Color(0xFF161616),
        primary = Color(0xFFFFFFFF),
        onPrimary = Color(0xFF000000),
        secondary = Color(0xFFA3A3A3),
        onBackground = Color(0xFFFFFFFF),
        onSurfaceMuted = Color(0xFF8E8E93),
        border = Color(0xFF242424)
    )
    AppThemeId.STUDIO_DARK -> AuralisPalette(
        isLight = false,
        background = Color(0xFF0A0B0E),
        backgroundEnd = Color(0xFF11141B),
        surface = Color(0xFF13151B),
        surfaceElevated = Color(0xFF1B1E27),
        surfaceHigh = Color(0xFF242834),
        primary = Color(0xFFF2A93B),
        onPrimary = Color(0xFF170F02),
        secondary = Color(0xFF34D399),
        onBackground = Color(0xFFF4F1EA),
        onSurfaceMuted = Color(0xFF9B9FA8),
        border = Color(0xFF2A2E3B)
    )
    AppThemeId.MIDNIGHT_BLUE -> AuralisPalette(
        isLight = false,
        background = Color(0xFF070D1A),
        backgroundEnd = Color(0xFF0E1B33),
        surface = Color(0xFF0F182A),
        surfaceElevated = Color(0xFF16233C),
        surfaceHigh = Color(0xFF1E3050),
        primary = Color(0xFF60A5FA),
        onPrimary = Color(0xFF06162B),
        secondary = Color(0xFF38BDF8),
        onBackground = Color(0xFFEFF5FF),
        onSurfaceMuted = Color(0xFF93A8C8),
        border = Color(0xFF243A60)
    )
    AppThemeId.PURPLE_GALAXY -> AuralisPalette(
        isLight = false,
        background = Color(0xFF0B0716),
        backgroundEnd = Color(0xFF1E1138),
        surface = Color(0xFF150E26),
        surfaceElevated = Color(0xFF20163A),
        surfaceHigh = Color(0xFF2C1E4E),
        primary = Color(0xFFC084FC),
        onPrimary = Color(0xFF1A072E),
        secondary = Color(0xFFF472B6),
        onBackground = Color(0xFFF7F2FF),
        onSurfaceMuted = Color(0xFFB39FD0),
        border = Color(0xFF3B2866)
    )
    AppThemeId.CYBERPUNK -> AuralisPalette(
        isLight = false,
        background = Color(0xFF090612),
        backgroundEnd = Color(0xFF190A24),
        surface = Color(0xFF120C20),
        surfaceElevated = Color(0xFF1B1230),
        surfaceHigh = Color(0xFF261942),
        primary = Color(0xFFFDE047),
        onPrimary = Color(0xFF141100),
        secondary = Color(0xFF22D3EE),
        onBackground = Color(0xFFF8FAFC),
        onSurfaceMuted = Color(0xFFA79DC2),
        border = Color(0xFF3E246B)
    )
    AppThemeId.CRIMSON -> AuralisPalette(
        isLight = false,
        background = Color(0xFF120709),
        backgroundEnd = Color(0xFF240C12),
        surface = Color(0xFF1B0C10),
        surfaceElevated = Color(0xFF271218),
        surfaceHigh = Color(0xFF351921),
        primary = Color(0xFFFB7185),
        onPrimary = Color(0xFF29040C),
        secondary = Color(0xFFFBBF24),
        onBackground = Color(0xFFFFF1F2),
        onSurfaceMuted = Color(0xFFC99DA4),
        border = Color(0xFF47202A)
    )
    AppThemeId.OCEAN_BLUE -> AuralisPalette(
        isLight = false,
        background = Color(0xFF061318),
        backgroundEnd = Color(0xFF0B2730),
        surface = Color(0xFF0B1E26),
        surfaceElevated = Color(0xFF112C37),
        surfaceHigh = Color(0xFF183B4A),
        primary = Color(0xFF2DD4BF),
        onPrimary = Color(0xFF03211D),
        secondary = Color(0xFF38BDF8),
        onBackground = Color(0xFFECFEFF),
        onSurfaceMuted = Color(0xFF8EB8C4),
        border = Color(0xFF1E4959)
    )
    AppThemeId.EMERALD -> AuralisPalette(
        isLight = false,
        background = Color(0xFF06110C),
        backgroundEnd = Color(0xFF0C2418),
        surface = Color(0xFF0C1A13),
        surfaceElevated = Color(0xFF12261C),
        surfaceHigh = Color(0xFF1A3527),
        primary = Color(0xFF1DB954),
        onPrimary = Color(0xFF021A0A),
        secondary = Color(0xFF6EE7B7),
        onBackground = Color(0xFFECFDF5),
        onSurfaceMuted = Color(0xFF8FB8A0),
        border = Color(0xFF1F4230)
    )
    AppThemeId.SUNSET -> AuralisPalette(
        isLight = false,
        background = Color(0xFF140B09),
        backgroundEnd = Color(0xFF29141C),
        surface = Color(0xFF1E110E),
        surfaceElevated = Color(0xFF2B1815),
        surfaceHigh = Color(0xFF3A211D),
        primary = Color(0xFFFB923C),
        onPrimary = Color(0xFF240F02),
        secondary = Color(0xFFF472B6),
        onBackground = Color(0xFFFFF7ED),
        onSurfaceMuted = Color(0xFFCFA593),
        border = Color(0xFF4F2D26)
    )
    AppThemeId.GLASSMORPHISM -> AuralisPalette(
        isLight = false,
        background = Color(0xFF0D1426),
        backgroundEnd = Color(0xFF1F1638),
        surface = Color(0xFF18223A),
        surfaceElevated = Color(0xFF22304F),
        surfaceHigh = Color(0xFF2C3E66),
        primary = Color(0xFF7DD3FC),
        onPrimary = Color(0xFF061B29),
        secondary = Color(0xFFE879F9),
        onBackground = Color(0xFFF8FAFC),
        onSurfaceMuted = Color(0xFFA8BBD8),
        border = Color(0xFF47608F),
        glassAlpha = 0.62f
    )
    AppThemeId.GRADIENT -> AuralisPalette(
        isLight = false,
        background = Color(0xFF110D22),
        backgroundEnd = Color(0xFF0A242E),
        surface = Color(0xFF17162E),
        surfaceElevated = Color(0xFF202040),
        surfaceHigh = Color(0xFF2A2B52),
        primary = Color(0xFFF59E0B),
        onPrimary = Color(0xFF1F1200),
        secondary = Color(0xFF2DD4BF),
        onBackground = Color(0xFFF5F3FF),
        onSurfaceMuted = Color(0xFFA6A6C8),
        border = Color(0xFF383A66),
        glassAlpha = 0.80f
    )
    AppThemeId.LIGHT_PREMIUM -> AuralisPalette(
        isLight = true,
        background = Color(0xFFF6F4EF),
        backgroundEnd = Color(0xFFECE8DF),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFFDFCFA),
        surfaceHigh = Color(0xFFE8E3D8),
        primary = Color(0xFFB4690E),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF0F766E),
        onBackground = Color(0xFF171512),
        onSurfaceMuted = Color(0xFF635E55),
        border = Color(0xFFDAD3C5)
    )
    AppThemeId.MATERIAL_YOU, AppThemeId.DYNAMIC_ARTWORK -> AuralisPalette(
        isLight = false,
        background = Color(0xFF0B0D12),
        backgroundEnd = Color(0xFF141822),
        surface = Color(0xFF13161E),
        surfaceElevated = Color(0xFF1B1F2A),
        surfaceHigh = Color(0xFF252A38),
        primary = Color(0xFFF2A93B),
        onPrimary = Color(0xFF160E02),
        secondary = Color(0xFF38BDF8),
        onBackground = Color(0xFFF4F1EA),
        onSurfaceMuted = Color(0xFF9BA0AB),
        border = Color(0xFF2B3140)
    )
}
