package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AudioAnalysisTelemetry
import com.example.model.AudioDeviceInfoState
import com.example.model.DspConfig
import com.example.model.EnhancementMode
import com.example.model.OutputDeviceType
import com.example.model.ReverbRoomPreset
import com.example.ui.AuralisViewModel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAuralisExtended
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffectsRackTab(
    dsp: DspConfig,
    device: AudioDeviceInfoState,
    viewModel: AuralisViewModel
) {
    val ext = LocalAuralisExtended.current
    val fx = dsp.effects

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Bass & Tone Sculpting", style = MaterialTheme.typography.titleMedium)
        EffectToggleSlider(
            title = "Bass Boost",
            subtitle = "Broad 95 Hz low-shelf warmth",
            enabled = fx.bassBoostEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(bassBoostEnabled = v) } },
            value = fx.bassBoost,
            valueLabel = "${(fx.bassBoost * 100).roundToInt()}%",
            onValueChange = { v -> viewModel.updateEffects { it.copy(bassBoost = v) } }
        )
        EffectToggleSlider(
            title = "Deep Bass",
            subtitle = "70 Hz shelf punch",
            enabled = fx.deepBassEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(deepBassEnabled = v) } },
            value = fx.deepBass,
            valueLabel = "${(fx.deepBass * 100).roundToInt()}%",
            onValueChange = { v -> viewModel.updateEffects { it.copy(deepBass = v) } }
        )
        EffectToggleSlider(
            title = "Sub-Bass",
            subtitle = "42 Hz resonant extension",
            enabled = fx.subBassEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(subBassEnabled = v) } },
            value = fx.subBass,
            valueLabel = "${(fx.subBass * 100).roundToInt()}%",
            onValueChange = { v -> viewModel.updateEffects { it.copy(subBass = v) } }
        )
        EffectToggleSlider(
            title = "Mid-Bass Trim",
            subtitle = "145 Hz cut or body boost",
            enabled = fx.midBassEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(midBassEnabled = v) } },
            value = fx.midBass,
            valueRange = -1f..1f,
            valueLabel = "${if (fx.midBass >= 0) "+" else ""}${String.format("%.1f", fx.midBass * 5f)} dB",
            onValueChange = { v -> viewModel.updateEffects { it.copy(midBass = v) } }
        )
        EffectToggleSlider(
            title = "Vocal Clarity",
            subtitle = "2.4 kHz presence focus",
            enabled = fx.vocalEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(vocalEnabled = v) } },
            value = fx.vocal,
            valueLabel = "${(fx.vocal * 100).roundToInt()}%",
            onValueChange = { v -> viewModel.updateEffects { it.copy(vocal = v) } }
        )
        EffectToggleSlider(
            title = "Treble Enhancement",
            subtitle = "10 kHz high-shelf air & sparkle",
            enabled = fx.trebleEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(trebleEnabled = v) } },
            value = fx.treble,
            valueLabel = "${(fx.treble * 100).roundToInt()}%",
            onValueChange = { v -> viewModel.updateEffects { it.copy(treble = v) } }
        )

        Spacer(Modifier.height(4.dp))
        Text("Stage, Space & Reverb", style = MaterialTheme.typography.titleMedium)
        EffectToggleSlider(
            title = "Stereo Widening",
            subtitle = "Mid/Side width (50% = original stereo)",
            enabled = fx.stereoWideningEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(stereoWideningEnabled = v) } },
            value = fx.stereoWidening,
            valueLabel = "${(fx.stereoWidening * 200).roundToInt()}%",
            onValueChange = { v -> viewModel.updateEffects { it.copy(stereoWidening = v) } }
        )
        EffectToggleSlider(
            title = "Virtualizer",
            subtitle = "Subtle micro-delayed spatial crossfeed",
            enabled = fx.virtualizerEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(virtualizerEnabled = v) } },
            value = fx.virtualizer,
            valueLabel = "${(fx.virtualizer * 100).roundToInt()}%",
            onValueChange = { v -> viewModel.updateEffects { it.copy(virtualizer = v) } }
        )

        // Spatial audio (honest OS hardware support indicator)
        StudioCard {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Spatial Audio (System)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        when {
                            device.spatialAudioAvailable -> "Available & enabled on current route"
                            device.spatialAudioSupported -> "Supported by device; enable in Android Sound settings"
                            else -> "Not supported by current device or output route"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                }
                Switch(
                    checked = fx.spatialAudioEnabled && device.spatialAudioAvailable,
                    enabled = device.spatialAudioAvailable,
                    onCheckedChange = { v -> viewModel.updateEffects { it.copy(spatialAudioEnabled = v) } }
                )
            }
        }

        // Reverb preset + mix
        StudioCard {
            Text("Room Reverb", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReverbRoomPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = fx.reverbPreset == preset,
                        onClick = { viewModel.updateEffects { it.copy(reverbPreset = preset, reverbMix = if (preset == ReverbRoomPreset.NONE) 0f else it.reverbMix.coerceAtLeast(0.18f)) } },
                        label = { Text(preset.label) }
                    )
                }
            }
            if (fx.reverbPreset != ReverbRoomPreset.NONE) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Wet Mix", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    Text("${(fx.reverbMix / 0.6f * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Slider(value = fx.reverbMix, onValueChange = { v -> viewModel.updateEffects { it.copy(reverbMix = v) } }, valueRange = 0f..0.6f)
            }
        }

        Spacer(Modifier.height(4.dp))
        Text("Dynamics, Loudness & Protection", style = MaterialTheme.typography.titleMedium)
        EffectToggleSlider(
            title = "Dynamic Range Compressor",
            subtitle = "Soft-knee leveling for noisy environments",
            enabled = fx.compressorEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(compressorEnabled = v) } },
            value = fx.compressorAmount,
            valueLabel = "${(fx.compressorAmount * 100).roundToInt()}%",
            onValueChange = { v -> viewModel.updateEffects { it.copy(compressorAmount = v) } }
        )
        EffectToggleSlider(
            title = "Loudness / Volume Boost",
            subtitle = "Protected by brickwall limiter to prevent clipping",
            enabled = fx.loudnessEnabled,
            onToggle = { v -> viewModel.updateEffects { it.copy(loudnessEnabled = v) } },
            value = fx.loudnessGainDb,
            valueRange = 0f..8f,
            valueLabel = "+${String.format("%.1f", fx.loudnessGainDb)} dB",
            onValueChange = { v -> viewModel.updateEffects { it.copy(loudnessGainDb = v) } }
        )
        StudioCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Channel Balance (L / R)", style = MaterialTheme.typography.titleSmall)
                val balLabel = when {
                    fx.channelBalance < -0.02f -> "L ${(-fx.channelBalance * 100).roundToInt()}%"
                    fx.channelBalance > 0.02f -> "R ${(fx.channelBalance * 100).roundToInt()}%"
                    else -> "Center"
                }
                Text(balLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = fx.channelBalance,
                onValueChange = { v -> viewModel.updateEffects { it.copy(channelBalance = v) } },
                valueRange = -1f..1f
            )
        }
        StudioCard {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("ReplayGain", style = MaterialTheme.typography.titleSmall)
                    Text("Applies track gain metadata when available", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                }
                Switch(checked = fx.replayGainEnabled, onCheckedChange = { v -> viewModel.updateEffects { it.copy(replayGainEnabled = v) } })
            }
            if (fx.replayGainEnabled) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("ReplayGain Preamp", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    Text("${String.format("%+.1f", fx.replayGainPreampDb)} dB", style = MaterialTheme.typography.labelSmall)
                }
                Slider(value = fx.replayGainPreampDb, onValueChange = { v -> viewModel.updateEffects { it.copy(replayGainPreampDb = v) } }, valueRange = -6f..6f)
            }
        }
        StudioCard {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Volume Normalization", style = MaterialTheme.typography.titleSmall)
                    Text("Smoothly stabilizes quiet & loud tracks", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                }
                Switch(checked = fx.volumeNormalizationEnabled, onCheckedChange = { v -> viewModel.updateEffects { it.copy(volumeNormalizationEnabled = v) } })
            }
        }
        StudioCard(borderColor = if (fx.limiterEnabled) ext.losslessColor.copy(alpha = 0.45f) else ext.limiterColor.copy(alpha = 0.6f)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, null, tint = if (fx.limiterEnabled) ext.losslessColor else ext.limiterColor)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Clipping Safety Limiter (-0.3 dBFS)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (fx.limiterEnabled) "Recommended: prevents digital clipping from boosts" else "Warning: heavy EQ boosts may cause distortion",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (fx.limiterEnabled) ext.mutedText else ext.limiterColor
                    )
                }
                Switch(checked = fx.limiterEnabled, onCheckedChange = { v -> viewModel.updateEffects { it.copy(limiterEnabled = v) } })
            }
        }
    }
}

@Composable
fun SmartEngineTab(
    dsp: DspConfig,
    telemetry: AudioAnalysisTelemetry,
    viewModel: AuralisViewModel
) {
    val ext = LocalAuralisExtended.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard(
            borderColor = when {
                telemetry.revertedToNeutral -> ext.limiterColor
                dsp.mode == EnhancementMode.SMART_ENHANCE -> ext.enhanceColor
                else -> ext.border
            }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when {
                        telemetry.revertedToNeutral -> Icons.Rounded.WarningAmber
                        telemetry.masteredOptimal -> Icons.Rounded.CheckCircle
                        else -> Icons.Rounded.AutoAwesome
                    },
                    contentDescription = null,
                    tint = when {
                        telemetry.revertedToNeutral -> ext.limiterColor
                        telemetry.masteredOptimal -> ext.losslessColor
                        else -> ext.enhanceColor
                    }
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Automatic Enhancement Engine", style = MaterialTheme.typography.titleMedium)
                    Text(telemetry.statusHeadline, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                }
            }
            if (telemetry.revertedToNeutral && telemetry.revertReason.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(telemetry.revertReason, style = MaterialTheme.typography.bodySmall, color = ext.limiterColor)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dsp.mode != EnhancementMode.SMART_ENHANCE) {
                    Button(onClick = { viewModel.setEnhancementMode(EnhancementMode.SMART_ENHANCE) }) { Text("Enable Smart Enhance") }
                } else {
                    OutlinedButton(onClick = { viewModel.setEnhancementMode(EnhancementMode.ORIGINAL) }) { Text("Disable") }
                }
                OutlinedButton(onClick = { viewModel.resetSmartWatchdog() }) {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Re-analyze")
                }
            }
        }

        // Live spectral balance
        StudioCard {
            Text("Untouched Reference Analysis", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            MeterBar("Low (Sub & Bass)", telemetry.lowEnergy, MaterialTheme.colorScheme.primary)
            MeterBar("Mid (Vocals & Body)", telemetry.midEnergy, ext.losslessColor)
            MeterBar("High (Presence & Air)", telemetry.highEnergy, ext.enhanceColor)
            MeterBar("Harshness (2–5.5 kHz)", telemetry.harshnessIndex, if (telemetry.harshnessIndex > 0.55f) ext.limiterColor else ext.mutedText)
            MeterBar("Distortion / Clip Risk", telemetry.distortionRisk, if (telemetry.distortionRisk > 0.35f) ext.limiterColor else ext.losslessColor)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricChip("RMS", String.format("%.1f dB", telemetry.rmsDb))
                MetricChip("Peak", String.format("%.1f dB", telemetry.peakDb))
                MetricChip("Crest", String.format("%.1f dB", telemetry.crestFactorDb))
                MetricChip("Balance", String.format("%+.1f dB", telemetry.stereoBalanceDb))
            }
        }

        // Active adjustments list
        StudioCard {
            Text("Active Conservative Adjustments", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            if (telemetry.activeAdjustments.isEmpty()) {
                Text(
                    if (dsp.mode == EnhancementMode.SMART_ENHANCE && telemetry.hasSignal && !telemetry.revertedToNeutral) {
                        "No justified adjustments needed. This recording is already balanced — outputting untouched neutral audio."
                    } else {
                        "No automatic corrections are currently applied."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            } else {
                telemetry.activeAdjustments.forEach { note ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(note.stage, style = MaterialTheme.typography.titleSmall)
                            Text(note.reason, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                        Text(note.deltaLabel, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = ext.enhanceColor)
                    }
                }
            }
        }

        StudioCard {
            Text("Safety Rules Enforced", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            val rules = listOf(
                "Analyzes untouched pre-DSP reference PCM; starts strictly neutral.",
                "Applies conservative corrections (max ±2.5 dB) only when justified.",
                "Adds automatic negative preamp headroom whenever boosting.",
                "Watchdog monitors clipping, crest collapse, and limiter GR.",
                "Automatically reverts to Original neutral output if quality drops."
            )
            rules.forEach { r ->
                Text("• $r", style = MaterialTheme.typography.bodySmall, color = ext.mutedText, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

@Composable
fun ProfilesAndToolsTab(
    device: AudioDeviceInfoState,
    profiles: Map<OutputDeviceType, DspConfig>,
    autoSwitch: Boolean,
    onToggleAutoSwitch: (Boolean) -> Unit,
    viewModel: AuralisViewModel
) {
    val ext = LocalAuralisExtended.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Switch Output Profile", style = MaterialTheme.typography.titleSmall)
                    Text("Current: ${device.name} (${device.type.label})", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                }
                Switch(checked = autoSwitch, onCheckedChange = onToggleAutoSwitch)
            }
        }

        OutputDeviceType.entries.forEach { type ->
            val saved = profiles[type]
            val isCurrent = device.type == type
            val icon = when (type) {
                OutputDeviceType.SPEAKER -> Icons.Rounded.Speaker
                OutputDeviceType.WIRED_HEADPHONES -> Icons.Rounded.Headphones
                OutputDeviceType.BLUETOOTH -> Icons.Rounded.Bluetooth
                OutputDeviceType.USB_DAC -> Icons.Rounded.Usb
                OutputDeviceType.OTHER -> Icons.Rounded.GraphicEq
            }
            StudioCard(borderColor = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else ext.border.copy(alpha = 0.5f)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = if (isCurrent) MaterialTheme.colorScheme.primary else ext.mutedText)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(type.label + if (isCurrent) " (Active)" else "", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (saved != null) "Saved: ${saved.mode.label} · ${saved.activePresetName}" else "No profile saved",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                    IconButton(onClick = { viewModel.saveDeviceProfile(type) }) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save current DSP to ${type.label}", modifier = Modifier.size(20.dp))
                    }
                    if (saved != null) {
                        OutlinedButton(onClick = { viewModel.loadDeviceProfile(type) }) { Text("Load") }
                        IconButton(onClick = { viewModel.deleteDeviceProfile(type) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete profile", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        StudioCard {
            Text("Acoustic Calibration Signal", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Generates a genuine 12-second, 48 kHz / 16-bit lossless stereo PCM WAV test tone (harmonic chord + sub-bass + air sweep) to audition headphones, EQ bands, and A/B comparisons offline.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = { viewModel.generateCalibrationTone() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.GraphicEq, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate & Play 48 kHz Test WAV")
            }
        }
    }
}

@Composable
private fun EffectToggleSlider(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    value: Float,
    valueLabel: String,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChange: (Float) -> Unit
) {
    val ext = LocalAuralisExtended.current
    StudioCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
            }
            Text(valueLabel, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = if (enabled) MaterialTheme.colorScheme.primary else ext.mutedText, modifier = Modifier.padding(end = 8.dp))
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        if (enabled) {
            Slider(value = value, onValueChange = onValueChange, valueRange = valueRange)
        }
    }
}

@Composable
private fun MeterBar(label: String, value: Float, color: Color) {
    val ext = LocalAuralisExtended.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
            Text("${(value * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = color)
        }
        Spacer(Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            color = color,
            trackColor = ext.surfaceHigh,
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun MetricChip(label: String, value: String) {
    val ext = LocalAuralisExtended.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ext.backgroundStart.copy(alpha = 0.7f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
        Text(value, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun StudioCard(
    borderColor: Color = LocalAuralisExtended.current.border.copy(alpha = 0.55f),
    content: @Composable () -> Unit
) {
    val ext = LocalAuralisExtended.current
    val shape = RoundedCornerShape(ext.cornerRadius)
    Surface(
        shape = shape,
        color = ext.surfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, shape)
    ) {
        Column(modifier = Modifier.padding(14.dp)) { content() }
    }
}
