package com.example.model

enum class AppThemeId(val key: String, val label: String, val isLight: Boolean = false) {
    AMOLED_BLACK("amoled_black", "AMOLED Black"),
    PURE_BLACK("pure_black", "Pure Black"),
    STUDIO_DARK("studio_dark", "Studio Dark"),
    MIDNIGHT_BLUE("midnight_blue", "Midnight Blue"),
    PURPLE_GALAXY("purple_galaxy", "Purple Galaxy"),
    CYBERPUNK("cyberpunk", "Cyberpunk"),
    CRIMSON("crimson", "Crimson"),
    OCEAN_BLUE("ocean_blue", "Ocean Blue"),
    EMERALD("emerald", "Emerald"),
    SUNSET("sunset", "Sunset"),
    MATERIAL_YOU("material_you", "Material You"),
    GLASSMORPHISM("glassmorphism", "Glassmorphism"),
    GRADIENT("gradient", "Gradient"),
    LIGHT_PREMIUM("light_premium", "Light Premium", isLight = true),
    DYNAMIC_ARTWORK("dynamic_artwork", "Dynamic Art");

    companion object {
        fun fromKey(key: String): AppThemeId = entries.firstOrNull { it.key == key } ?: STUDIO_DARK
    }
}

enum class FontChoice(val key: String, val label: String) {
    OUTFIT("outfit", "Outfit"),
    PLUS_JAKARTA("plus_jakarta", "Jakarta Sans"),
    SPACE_GROTESK("space_grotesk", "Space Grotesk"),
    PLAYFAIR("playfair", "Playfair"),
    JETBRAINS_MONO("jetbrains_mono", "JetBrains Mono");

    companion object {
        fun fromKey(key: String): FontChoice = entries.firstOrNull { it.key == key } ?: OUTFIT
    }
}

enum class ArtworkStyle(val key: String, val label: String) {
    ROUNDED("rounded", "Rounded"),
    SQUARE("square", "Sharp"),
    SOFT("soft", "Soft Pill"),
    CIRCLE("circle", "Circle"),
    VINYL("vinyl", "Vinyl Disc");

    companion object {
        fun fromKey(key: String): ArtworkStyle = entries.firstOrNull { it.key == key } ?: ROUNDED
    }
}

enum class PlayerLayout(val key: String, val label: String) {
    CLASSIC("classic", "Classic"),
    MINIMALIST("minimalist", "Minimalist"),
    FULL_SCREEN("full_screen", "Full Art"),
    VINYL("vinyl", "Vinyl"),
    WAVEFORM("waveform", "Waveform"),
    IMMERSIVE("immersive", "Immersive"),
    CUSTOM("custom", "Custom");

    companion object {
        fun fromKey(key: String): PlayerLayout = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

enum class VisualizerStyle(val key: String, val label: String) {
    OFF("off", "Off"),
    SPECTRUM_BARS("spectrum_bars", "Spectrum"),
    CIRCULAR_SPECTRUM("circular", "Circular"),
    WAVEFORM("waveform", "Waveform"),
    PARTICLES("particles", "Particles"),
    FREQUENCY_RINGS("rings", "Freq Rings"),
    RETRO("retro", "Retro LED");

    companion object {
        fun fromKey(key: String): VisualizerStyle = entries.firstOrNull { it.key == key } ?: OFF
    }
}

enum class NavLayoutStyle(val key: String, val label: String) {
    STANDARD_BAR("standard", "Docked Bar"),
    FLOATING_PILL("floating", "Floating Pill");

    companion object {
        fun fromKey(key: String): NavLayoutStyle = entries.firstOrNull { it.key == key } ?: STANDARD_BAR
    }
}

data class CustomPlayerLayoutConfig(
    val showAlbumName: Boolean = true,
    val showTechBadge: Boolean = true,
    val showSignalPathChip: Boolean = true,
    val showAbCompare: Boolean = true,
    val showExtraActionRow: Boolean = true,
    val showVisualizer: Boolean = true
)

data class ThemeConfig(
    val themeId: AppThemeId = AppThemeId.STUDIO_DARK,
    val customAccentArgb: Long? = null,
    val customBackgroundArgb: Long? = null,
    val customGradientEndArgb: Long? = null,
    val fontChoice: FontChoice = FontChoice.OUTFIT,
    val cornerRadiusDp: Float = 18f,
    val artworkStyle: ArtworkStyle = ArtworkStyle.ROUNDED,
    val playerLayout: PlayerLayout = PlayerLayout.CLASSIC,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.OFF,
    val navLayoutStyle: NavLayoutStyle = NavLayoutStyle.STANDARD_BAR,
    val animationsEnabled: Boolean = true,
    val customPlayerLayout: CustomPlayerLayoutConfig = CustomPlayerLayoutConfig()
)

data class SavedThemeProfile(
    val id: String,
    val name: String,
    val config: ThemeConfig
)
