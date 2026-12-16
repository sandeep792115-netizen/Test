package com.example.data.library

import com.example.model.AppSettings
import com.example.model.AppThemeId
import com.example.model.ArtworkStyle
import com.example.model.AudioEffectsState
import com.example.model.CustomPlayerLayoutConfig
import com.example.model.DspConfig
import com.example.model.EnhancementMode
import com.example.model.EqBand
import com.example.model.EqBandCount
import com.example.model.EqPreset
import com.example.model.EqRangeOption
import com.example.model.FontChoice
import com.example.model.NavLayoutStyle
import com.example.model.PlayerLayout
import com.example.model.ReverbRoomPreset
import com.example.model.SavedThemeProfile
import com.example.model.ThemeConfig
import com.example.model.VisualizerStyle
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Pure org.json serializer/deserializer for EQ templates, custom themes, DSP profiles, and full backups.
 */
object BackupCodec {
    private const val SCHEMA_VERSION = 1

    fun themeConfigToJson(c: ThemeConfig): JSONObject = JSONObject().apply {
        put("themeId", c.themeId.key)
        if (c.customAccentArgb != null) put("customAccentArgb", c.customAccentArgb)
        if (c.customBackgroundArgb != null) put("customBackgroundArgb", c.customBackgroundArgb)
        if (c.customGradientEndArgb != null) put("customGradientEndArgb", c.customGradientEndArgb)
        put("fontChoice", c.fontChoice.key)
        put("cornerRadiusDp", c.cornerRadiusDp.toDouble())
        put("artworkStyle", c.artworkStyle.key)
        put("playerLayout", c.playerLayout.key)
        put("visualizerStyle", c.visualizerStyle.key)
        put("navLayoutStyle", c.navLayoutStyle.key)
        put("animationsEnabled", c.animationsEnabled)
        put("customLayout", JSONObject().apply {
            put("showAlbumName", c.customPlayerLayout.showAlbumName)
            put("showTechBadge", c.customPlayerLayout.showTechBadge)
            put("showSignalPathChip", c.customPlayerLayout.showSignalPathChip)
            put("showAbCompare", c.customPlayerLayout.showAbCompare)
            put("showExtraActionRow", c.customPlayerLayout.showExtraActionRow)
            put("showVisualizer", c.customPlayerLayout.showVisualizer)
        })
    }

    fun themeConfigFromJson(o: JSONObject?): ThemeConfig {
        if (o == null) return ThemeConfig()
        val cl = o.optJSONObject("customLayout")
        return ThemeConfig(
            themeId = AppThemeId.fromKey(o.optString("themeId", AppThemeId.STUDIO_DARK.key)),
            customAccentArgb = if (o.has("customAccentArgb") && !o.isNull("customAccentArgb")) o.optLong("customAccentArgb") else null,
            customBackgroundArgb = if (o.has("customBackgroundArgb") && !o.isNull("customBackgroundArgb")) o.optLong("customBackgroundArgb") else null,
            customGradientEndArgb = if (o.has("customGradientEndArgb") && !o.isNull("customGradientEndArgb")) o.optLong("customGradientEndArgb") else null,
            fontChoice = FontChoice.fromKey(o.optString("fontChoice", FontChoice.OUTFIT.key)),
            cornerRadiusDp = o.optDouble("cornerRadiusDp", 18.0).toFloat().coerceIn(0f, 32f),
            artworkStyle = ArtworkStyle.fromKey(o.optString("artworkStyle", ArtworkStyle.ROUNDED.key)),
            playerLayout = PlayerLayout.fromKey(o.optString("playerLayout", PlayerLayout.CLASSIC.key)),
            visualizerStyle = VisualizerStyle.fromKey(o.optString("visualizerStyle", VisualizerStyle.OFF.key)),
            navLayoutStyle = NavLayoutStyle.fromKey(o.optString("navLayoutStyle", NavLayoutStyle.STANDARD_BAR.key)),
            animationsEnabled = o.optBoolean("animationsEnabled", true),
            customPlayerLayout = CustomPlayerLayoutConfig(
                showAlbumName = cl?.optBoolean("showAlbumName", true) ?: true,
                showTechBadge = cl?.optBoolean("showTechBadge", true) ?: true,
                showSignalPathChip = cl?.optBoolean("showSignalPathChip", true) ?: true,
                showAbCompare = cl?.optBoolean("showAbCompare", true) ?: true,
                showExtraActionRow = cl?.optBoolean("showExtraActionRow", true) ?: true,
                showVisualizer = cl?.optBoolean("showVisualizer", true) ?: true
            )
        )
    }

    fun dspConfigToJson(d: DspConfig): JSONObject = JSONObject().apply {
        put("mode", d.mode.name)
        put("eqEnabled", d.eqEnabled)
        put("bandCount", d.bandCount.name)
        put("eqRange", d.eqRange.name)
        put("activePresetId", d.activePresetId)
        put("activePresetName", d.activePresetName)
        put("autoRevertOnDegradation", d.autoRevertOnDegradation)
        put("freqs", JSONArray(d.bands.map { it.frequencyHz.toDouble() }))
        put("gains", JSONArray(d.bands.map { it.gainDb.toDouble() }))
        put("qs", JSONArray(d.bands.map { it.q.toDouble() }))
        val fx = d.effects
        put("effects", JSONObject().apply {
            put("bassBoostEnabled", fx.bassBoostEnabled); put("bassBoost", fx.bassBoost.toDouble())
            put("deepBassEnabled", fx.deepBassEnabled); put("deepBass", fx.deepBass.toDouble())
            put("subBassEnabled", fx.subBassEnabled); put("subBass", fx.subBass.toDouble())
            put("midBassEnabled", fx.midBassEnabled); put("midBass", fx.midBass.toDouble())
            put("trebleEnabled", fx.trebleEnabled); put("treble", fx.treble.toDouble())
            put("vocalEnabled", fx.vocalEnabled); put("vocal", fx.vocal.toDouble())
            put("stereoWideningEnabled", fx.stereoWideningEnabled); put("stereoWidening", fx.stereoWidening.toDouble())
            put("virtualizerEnabled", fx.virtualizerEnabled); put("virtualizer", fx.virtualizer.toDouble())
            put("spatialAudioEnabled", fx.spatialAudioEnabled)
            put("reverbPreset", fx.reverbPreset.name); put("reverbMix", fx.reverbMix.toDouble())
            put("compressorEnabled", fx.compressorEnabled); put("compressorAmount", fx.compressorAmount.toDouble())
            put("loudnessEnabled", fx.loudnessEnabled); put("loudnessGainDb", fx.loudnessGainDb.toDouble())
            put("channelBalance", fx.channelBalance.toDouble())
            put("preampDb", fx.preampDb.toDouble())
            put("replayGainEnabled", fx.replayGainEnabled); put("replayGainPreampDb", fx.replayGainPreampDb.toDouble())
            put("volumeNormalizationEnabled", fx.volumeNormalizationEnabled)
            put("limiterEnabled", fx.limiterEnabled)
        })
    }

    fun dspConfigFromJson(o: JSONObject?): DspConfig {
        if (o == null) return DspConfig()
        val mode = runCatching { EnhancementMode.valueOf(o.optString("mode")) }.getOrDefault(EnhancementMode.ORIGINAL)
        val bandCount = runCatching { EqBandCount.valueOf(o.optString("bandCount")) }.getOrDefault(EqBandCount.TEN)
        val eqRange = runCatching { EqRangeOption.valueOf(o.optString("eqRange")) }.getOrDefault(EqRangeOption.TWELVE)
        val freqs = o.optJSONArray("freqs")
        val gains = o.optJSONArray("gains")
        val qs = o.optJSONArray("qs")
        val bands = if (freqs != null && gains != null && freqs.length() > 0 && freqs.length() == gains.length()) {
            List(freqs.length()) { i ->
                EqBand(
                    frequencyHz = freqs.optDouble(i, 1000.0).toFloat().coerceIn(20f, 20_000f),
                    gainDb = gains.optDouble(i, 0.0).toFloat().coerceIn(-15f, 15f),
                    q = qs?.optDouble(i, 1.41)?.toFloat()?.coerceIn(0.3f, 8f) ?: 1.41f
                )
            }
        } else com.example.model.EqPresets.defaultBands(bandCount)

        val fx = o.optJSONObject("effects")
        val effects = if (fx != null) AudioEffectsState(
            bassBoostEnabled = fx.optBoolean("bassBoostEnabled", false),
            bassBoost = fx.optDouble("bassBoost", 0.0).toFloat().coerceIn(0f, 1f),
            deepBassEnabled = fx.optBoolean("deepBassEnabled", false),
            deepBass = fx.optDouble("deepBass", 0.0).toFloat().coerceIn(0f, 1f),
            subBassEnabled = fx.optBoolean("subBassEnabled", false),
            subBass = fx.optDouble("subBass", 0.0).toFloat().coerceIn(0f, 1f),
            midBassEnabled = fx.optBoolean("midBassEnabled", false),
            midBass = fx.optDouble("midBass", 0.0).toFloat().coerceIn(-1f, 1f),
            trebleEnabled = fx.optBoolean("trebleEnabled", false),
            treble = fx.optDouble("treble", 0.0).toFloat().coerceIn(0f, 1f),
            vocalEnabled = fx.optBoolean("vocalEnabled", false),
            vocal = fx.optDouble("vocal", 0.0).toFloat().coerceIn(0f, 1f),
            stereoWideningEnabled = fx.optBoolean("stereoWideningEnabled", false),
            stereoWidening = fx.optDouble("stereoWidening", 0.5).toFloat().coerceIn(0f, 1f),
            virtualizerEnabled = fx.optBoolean("virtualizerEnabled", false),
            virtualizer = fx.optDouble("virtualizer", 0.0).toFloat().coerceIn(0f, 1f),
            spatialAudioEnabled = fx.optBoolean("spatialAudioEnabled", false),
            reverbPreset = runCatching { ReverbRoomPreset.valueOf(fx.optString("reverbPreset")) }.getOrDefault(ReverbRoomPreset.NONE),
            reverbMix = fx.optDouble("reverbMix", 0.0).toFloat().coerceIn(0f, 0.6f),
            compressorEnabled = fx.optBoolean("compressorEnabled", false),
            compressorAmount = fx.optDouble("compressorAmount", 0.0).toFloat().coerceIn(0f, 1f),
            loudnessEnabled = fx.optBoolean("loudnessEnabled", false),
            loudnessGainDb = fx.optDouble("loudnessGainDb", 0.0).toFloat().coerceIn(0f, 8f),
            channelBalance = fx.optDouble("channelBalance", 0.0).toFloat().coerceIn(-1f, 1f),
            preampDb = fx.optDouble("preampDb", 0.0).toFloat().coerceIn(-12f, 12f),
            replayGainEnabled = fx.optBoolean("replayGainEnabled", false),
            replayGainPreampDb = fx.optDouble("replayGainPreampDb", 0.0).toFloat().coerceIn(-6f, 6f),
            volumeNormalizationEnabled = fx.optBoolean("volumeNormalizationEnabled", false),
            limiterEnabled = fx.optBoolean("limiterEnabled", true)
        ) else AudioEffectsState()

        return DspConfig(
            mode = mode,
            eqEnabled = o.optBoolean("eqEnabled", true),
            bandCount = bandCount,
            eqRange = eqRange,
            bands = bands,
            activePresetId = o.optString("activePresetId", "flat"),
            activePresetName = o.optString("activePresetName", "Flat"),
            effects = effects,
            autoRevertOnDegradation = o.optBoolean("autoRevertOnDegradation", true)
        )
    }

    fun settingsToJson(s: AppSettings): JSONObject = JSONObject().apply {
        put("gaplessPlayback", s.gaplessPlayback)
        put("crossfadeSec", s.crossfadeSec)
        put("seekIntervalSec", s.seekIntervalSec)
        put("playbackSpeed", s.playbackSpeed.toDouble())
        put("resumeOnStartup", s.resumeOnStartup)
        put("autoSwitchDeviceProfile", s.autoSwitchDeviceProfile)
        put("autoRevertDsp", s.autoRevertDsp)
        put("defaultSleepFadeSec", s.defaultSleepFadeSec)
        put("swipeArtworkToSkip", s.swipeArtworkToSkip)
        put("doubleTapSeek", s.doubleTapSeek)
        put("keepScreenOnInStudio", s.keepScreenOnInStudio)
        put("showFormatBadges", s.showFormatBadges)
    }

    fun settingsFromJson(o: JSONObject?): AppSettings {
        if (o == null) return AppSettings()
        return AppSettings(
            gaplessPlayback = o.optBoolean("gaplessPlayback", true),
            crossfadeSec = o.optInt("crossfadeSec", 0).coerceIn(0, 12),
            seekIntervalSec = o.optInt("seekIntervalSec", 10).coerceIn(3, 60),
            playbackSpeed = o.optDouble("playbackSpeed", 1.0).toFloat().coerceIn(0.5f, 2.5f),
            resumeOnStartup = o.optBoolean("resumeOnStartup", true),
            autoSwitchDeviceProfile = o.optBoolean("autoSwitchDeviceProfile", true),
            autoRevertDsp = o.optBoolean("autoRevertDsp", true),
            defaultSleepFadeSec = o.optInt("defaultSleepFadeSec", 15).coerceIn(0, 120),
            swipeArtworkToSkip = o.optBoolean("swipeArtworkToSkip", true),
            doubleTapSeek = o.optBoolean("doubleTapSeek", true),
            keepScreenOnInStudio = o.optBoolean("keepScreenOnInStudio", false),
            showFormatBadges = o.optBoolean("showFormatBadges", true)
        )
    }

    fun eqPresetToJson(p: EqPreset): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("bandCount", p.bandCount.name)
        put("frequenciesHz", JSONArray(p.frequenciesHz.map { it.toDouble() }))
        put("gainsDb", JSONArray(p.gainsDb.map { it.toDouble() }))
        put("preampDb", p.preampDb.toDouble())
    }

    fun eqPresetFromJson(o: JSONObject): EqPreset? {
        val name = o.optString("name").trim()
        val fArr = o.optJSONArray("frequenciesHz") ?: return null
        val gArr = o.optJSONArray("gainsDb") ?: return null
        if (name.isEmpty() || fArr.length() == 0 || fArr.length() != gArr.length()) return null
        val freqs = List(fArr.length()) { fArr.optDouble(it, 1000.0).toFloat().coerceIn(20f, 20_000f) }
        val gains = List(gArr.length()) { gArr.optDouble(it, 0.0).toFloat().coerceIn(-15f, 15f) }
        val bc = runCatching { EqBandCount.valueOf(o.optString("bandCount")) }.getOrDefault(EqBandCount.TEN)
        return EqPreset(
            id = o.optString("id").ifBlank { "custom_${UUID.randomUUID()}" },
            name = name,
            isBuiltIn = false,
            bandCount = bc,
            frequenciesHz = freqs,
            gainsDb = gains,
            preampDb = o.optDouble("preampDb", 0.0).toFloat().coerceIn(-12f, 12f)
        )
    }

    fun exportEqTemplates(templates: List<EqPreset>): String = JSONObject().apply {
        put("app", "Auralis")
        put("type", "eq_templates")
        put("version", SCHEMA_VERSION)
        put("templates", JSONArray(templates.map { eqPresetToJson(it) }))
    }.toString(2)

    fun importEqTemplates(json: String): List<EqPreset> = runCatching {
        val root = JSONObject(json)
        val arr = root.optJSONArray("templates")
        if (arr != null) {
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::eqPresetFromJson) }
        } else {
            listOfNotNull(eqPresetFromJson(root))
        }
    }.getOrDefault(emptyList())

    fun exportThemes(themes: List<SavedThemeProfile>): String = JSONObject().apply {
        put("app", "Auralis")
        put("type", "themes")
        put("version", SCHEMA_VERSION)
        put("themes", JSONArray(themes.map { t ->
            JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("config", themeConfigToJson(t.config))
            }
        }))
    }.toString(2)

    fun importThemes(json: String): List<SavedThemeProfile> = runCatching {
        val root = JSONObject(json)
        val arr = root.optJSONArray("themes") ?: return@runCatching emptyList()
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = obj.optString("name").trim()
            if (name.isEmpty()) return@mapNotNull null
            SavedThemeProfile(
                id = obj.optString("id").ifBlank { "theme_${UUID.randomUUID()}" },
                name = name,
                config = themeConfigFromJson(obj.optJSONObject("config"))
            )
        }
    }.getOrDefault(emptyList())

    data class PlaylistBackup(val name: String, val description: String, val trackIds: List<String>)
    data class FullBackup(
        val settings: AppSettings,
        val theme: ThemeConfig,
        val dsp: DspConfig,
        val eqTemplates: List<EqPreset>,
        val savedThemes: List<SavedThemeProfile>,
        val playlists: List<PlaylistBackup>,
        val favoriteTrackIds: List<String>,
        val deviceProfiles: Map<String, DspConfig>
    )

    fun exportFullBackup(backup: FullBackup): String = JSONObject().apply {
        put("app", "Auralis")
        put("type", "full_backup")
        put("version", SCHEMA_VERSION)
        put("settings", settingsToJson(backup.settings))
        put("theme", themeConfigToJson(backup.theme))
        put("dsp", dspConfigToJson(backup.dsp))
        put("eqTemplates", JSONArray(backup.eqTemplates.map(::eqPresetToJson)))
        put("savedThemes", JSONArray(backup.savedThemes.map { t ->
            JSONObject().apply {
                put("id", t.id); put("name", t.name); put("config", themeConfigToJson(t.config))
            }
        }))
        put("playlists", JSONArray(backup.playlists.map { pl ->
            JSONObject().apply {
                put("name", pl.name)
                put("description", pl.description)
                put("trackIds", JSONArray(pl.trackIds))
            }
        }))
        put("favorites", JSONArray(backup.favoriteTrackIds))
        put("deviceProfiles", JSONObject().apply {
            backup.deviceProfiles.forEach { (k, v) -> put(k, dspConfigToJson(v)) }
        })
    }.toString(2)

    fun importFullBackup(json: String): FullBackup? = runCatching {
        val root = JSONObject(json)
        if (root.optString("app") != "Auralis") return@runCatching null
        val eqArr = root.optJSONArray("eqTemplates")
        val eqs = if (eqArr != null) (0 until eqArr.length()).mapNotNull { eqArr.optJSONObject(it)?.let(::eqPresetFromJson) } else emptyList()
        val thArr = root.optJSONArray("savedThemes")
        val themes = if (thArr != null) (0 until thArr.length()).mapNotNull { i ->
            val o = thArr.optJSONObject(i) ?: return@mapNotNull null
            val n = o.optString("name").trim().ifEmpty { return@mapNotNull null }
            SavedThemeProfile(o.optString("id").ifBlank { "theme_${UUID.randomUUID()}" }, n, themeConfigFromJson(o.optJSONObject("config")))
        } else emptyList()
        val plArr = root.optJSONArray("playlists")
        val pls = if (plArr != null) (0 until plArr.length()).mapNotNull { i ->
            val o = plArr.optJSONObject(i) ?: return@mapNotNull null
            val n = o.optString("name").trim().ifEmpty { return@mapNotNull null }
            val tids = o.optJSONArray("trackIds")
            val list = if (tids != null) (0 until tids.length()).map { tids.optString(it) }.filter { it.isNotEmpty() } else emptyList()
            PlaylistBackup(n, o.optString("description", ""), list)
        } else emptyList()
        val favArr = root.optJSONArray("favorites")
        val favs = if (favArr != null) (0 until favArr.length()).map { favArr.optString(it) }.filter { it.isNotEmpty() } else emptyList()
        val dpObj = root.optJSONObject("deviceProfiles")
        val dps = mutableMapOf<String, DspConfig>()
        if (dpObj != null) {
            val keys = dpObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                dps[k] = dspConfigFromJson(dpObj.optJSONObject(k))
            }
        }
        FullBackup(
            settings = settingsFromJson(root.optJSONObject("settings")),
            theme = themeConfigFromJson(root.optJSONObject("theme")),
            dsp = dspConfigFromJson(root.optJSONObject("dsp")),
            eqTemplates = eqs,
            savedThemes = themes,
            playlists = pls,
            favoriteTrackIds = favs,
            deviceProfiles = dps
        )
    }.getOrNull()
}
