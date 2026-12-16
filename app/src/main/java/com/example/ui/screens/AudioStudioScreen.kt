package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.FrequencyResponseCalculator
import com.example.model.DspConfig
import com.example.model.EnhancementMode
import com.example.model.EqBand
import com.example.model.EqBandCount
import com.example.model.EqPreset
import com.example.model.EqPresets
import com.example.model.EqRangeOption
import com.example.ui.AuralisViewModel
import com.example.ui.components.SignalPathDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAuralisExtended
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

@Composable
fun AudioStudioScreen(
    viewModel: AuralisViewModel,
    contentBottomPadding: PaddingValues
) {
    val ext = LocalAuralisExtended.current
    val dsp by viewModel.dspConfig.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val signalPath by viewModel.signalPath.collectAsStateWithLifecycle()
    val customTemplates by viewModel.customEqTemplates.collectAsStateWithLifecycle()
    val device by viewModel.currentDevice.collectAsStateWithLifecycle()
    val profiles by viewModel.audioProfiles.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val isPreviewing by viewModel.isPreviewingTemplate.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showSignalPath by remember { mutableStateOf(false) }

    val bottomPad = contentBottomPadding.calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("audio_studio_screen")
    ) {
        // Header with signal path & A/B button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Audio Studio", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${device.type.label} · ${if (dsp.mode == EnhancementMode.ORIGINAL || dsp.instantBypassToOriginal) "Bypass" else "64-bit DSP"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
            if (dsp.mode != EnhancementMode.ORIGINAL) {
                val bypassed = dsp.instantBypassToOriginal
                Surface(
                    onClick = { viewModel.toggleInstantAbBypass() },
                    shape = RoundedCornerShape(12.dp),
                    color = if (bypassed) ext.losslessColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    modifier = Modifier.testTag("studio_ab_btn")
                ) {
                    Text(
                        text = if (bypassed) "A · ORIG" else "B · DSP",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bypassed) ext.losslessColor else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
            IconButton(onClick = { showSignalPath = true }) {
                Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.signal_path_title), tint = ext.mutedText)
            }
        }

        // 3-way Enhancement Mode selector (Original / Smart Enhance / Custom)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(ext.cornerRadius))
                .background(ext.surfaceElevated)
                .border(1.dp, ext.border.copy(alpha = 0.6f), RoundedCornerShape(ext.cornerRadius))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EnhancementMode.entries.forEach { mode ->
                val selected = dsp.mode == mode
                val activeBg = when {
                    !selected -> Color.Transparent
                    mode == EnhancementMode.ORIGINAL -> ext.losslessColor
                    mode == EnhancementMode.SMART_ENHANCE -> ext.enhanceColor
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    onClick = { viewModel.setEnhancementMode(mode) },
                    shape = RoundedCornerShape((ext.config.cornerRadiusDp - 3f).coerceAtLeast(6f).dp),
                    color = activeBg,
                    modifier = Modifier.weight(1f).testTag("mode_${mode.name.lowercase()}")
                ) {
                    Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color(0xFF0A0B0E) else ext.mutedText,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Compact live headroom / limiter status bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = when {
                    dsp.instantBypassToOriginal -> "Instant A/B: auditioning untouched reference"
                    dsp.mode == EnhancementMode.ORIGINAL -> "Neutral reference — zero modification"
                    dsp.mode == EnhancementMode.SMART_ENHANCE -> telemetry.statusHeadline
                    else -> "Active preset: ${dsp.activePresetName}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (telemetry.revertedToNeutral) ext.limiterColor else ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val gr = telemetry.limiterGainReductionDb
            Text(
                text = "GR -${String.format("%.1f", gr)} dB",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = if (gr > 1.5f) ext.limiterColor else ext.losslessColor
            )
        }

        TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("EQ") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Effects") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Smart") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Profiles") })
        }
        HorizontalDivider(color = ext.border.copy(alpha = 0.5f))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = bottomPad + 24.dp)
        ) {
            when (selectedTab) {
                0 -> EqualizerTab(
                    dsp = dsp,
                    customTemplates = customTemplates,
                    isPreviewing = isPreviewing,
                    viewModel = viewModel
                )
                1 -> EffectsRackTab(dsp = dsp, device = device, viewModel = viewModel)
                2 -> SmartEngineTab(dsp = dsp, telemetry = telemetry, viewModel = viewModel)
                3 -> ProfilesAndToolsTab(
                    device = device,
                    profiles = profiles,
                    autoSwitch = settings.autoSwitchDeviceProfile,
                    onToggleAutoSwitch = { v -> viewModel.updateSettings { it.copy(autoSwitchDeviceProfile = v) } },
                    viewModel = viewModel
                )
            }
        }
    }

    if (showSignalPath) {
        SignalPathDialog(info = signalPath, onDismiss = { showSignalPath = false })
    }
}

@Composable
private fun EqualizerTab(
    dsp: DspConfig,
    customTemplates: List<EqPreset>,
    isPreviewing: Boolean,
    viewModel: AuralisViewModel
) {
    val ext = LocalAuralisExtended.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var showCustomFreqDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<EqPreset?>(null) }
    var comparePreset by remember { mutableStateOf<EqPreset?>(null) }
    var previewingPreset by remember { mutableStateOf<EqPreset?>(null) }

    val exportEqLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportEqTemplates(uri)
    }
    val importEqLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importEqTemplates(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Preview bar when auditioning a template before applying
        if (isPreviewing && previewingPreset != null) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Previewing: ${previewingPreset!!.name}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.cancelEqPreview(); previewingPreset = null }) { Text("Cancel") }
                    Button(onClick = { viewModel.commitEqPreview(previewingPreset!!); previewingPreset = null }) { Text("Apply") }
                }
            }
        }

        // EQ Enable + Band count + Range + Reset
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Parametric EQ", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(8.dp))
                Switch(checked = dsp.eqEnabled, onCheckedChange = { viewModel.setEqEnabled(it) })
            }
            Row {
                IconButton(onClick = { showCustomFreqDialog = true }) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Custom frequencies", tint = ext.mutedText)
                }
                IconButton(onClick = { viewModel.resetEqFlat() }, modifier = Modifier.testTag("eq_reset_btn")) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset EQ flat", tint = ext.mutedText)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EqBandCount.entries.forEach { bc ->
                FilterChip(
                    selected = dsp.bandCount == bc,
                    onClick = {
                        viewModel.setEqBandCount(bc)
                        if (bc == EqBandCount.CUSTOM) showCustomFreqDialog = true
                    },
                    label = { Text(bc.label) }
                )
            }
            EqRangeOption.entries.forEach { rng ->
                FilterChip(
                    selected = dsp.eqRange == rng,
                    onClick = { viewModel.setEqRange(rng) },
                    label = { Text(rng.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.surfaceHigh,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        // Live drawable frequency response curve
        val compareBands = remember(comparePreset, dsp.bandCount) {
            comparePreset?.let { EqPresets.bandsForPreset(it, dsp.bandCount) }
        }
        Surface(
            shape = RoundedCornerShape(ext.cornerRadius),
            color = ext.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ext.border.copy(alpha = 0.7f), RoundedCornerShape(ext.cornerRadius))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("LIVE FREQUENCY RESPONSE · DRAG TO DRAW", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    if (comparePreset != null) {
                        Text(
                            "vs ${comparePreset!!.name} (tap to clear)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.enhanceColor,
                            modifier = Modifier.clickable { comparePreset = null }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                FrequencyResponseGraph(
                    bands = dsp.bands,
                    compareBands = compareBands,
                    maxDb = dsp.eqRange.maxDb,
                    enabled = dsp.eqEnabled && dsp.mode != EnhancementMode.ORIGINAL,
                    onDrawGainAtIndex = { idx, gain -> viewModel.setBandGain(idx, gain) }
                )
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("20 Hz", "100 Hz", "500 Hz", "2 kHz", "8 kHz", "20 kHz").forEach {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    }
                }
            }
        }

        // Preamp slider
        Surface(
            shape = RoundedCornerShape(ext.cornerRadius),
            color = ext.surfaceElevated,
            modifier = Modifier.fillMaxWidth().border(1.dp, ext.border.copy(alpha = 0.5f), RoundedCornerShape(ext.cornerRadius))
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Preamp Gain", style = MaterialTheme.typography.titleSmall)
                    val p = dsp.effects.preampDb
                    Text(
                        "${if (p >= 0) "+" else ""}${String.format("%.1f", p)} dB",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = if (p > 4f) ext.limiterColor else MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = dsp.effects.preampDb,
                    onValueChange = { v -> viewModel.updateEffects { it.copy(preampDb = v) } },
                    valueRange = -12f..12f
                )
            }
        }

        // Scrollable vertical EQ band faders
        Surface(
            shape = RoundedCornerShape(ext.cornerRadius),
            color = ext.surfaceElevated,
            modifier = Modifier.fillMaxWidth().border(1.dp, ext.border.copy(alpha = 0.5f), RoundedCornerShape(ext.cornerRadius))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(if (dsp.bands.size <= 5) 18.dp else 4.dp)
            ) {
                dsp.bands.forEachIndexed { idx, band ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(if (dsp.bands.size <= 5) 56.dp else 48.dp)
                    ) {
                        Text(
                            text = "${if (band.gainDb >= 0) "+" else ""}${String.format("%.0f", band.gainDb)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        VerticalSlider(
                            value = band.gainDb,
                            onValueChange = { viewModel.setBandGain(idx, it) },
                            valueRange = -dsp.eqRange.maxDb..dsp.eqRange.maxDb,
                            modifier = Modifier.height(160.dp)
                        )
                        Text(
                            text = band.shortFreqLabel,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = ext.mutedText
                        )
                    }
                }
            }
        }

        // Built-in Presets (all 20 + Custom)
        Text("Built-In Presets", style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EqPresets.builtIn, key = { it.id }) { preset ->
                val active = dsp.activePresetId == preset.id
                FilterChip(
                    selected = active,
                    onClick = { viewModel.applyEqPreset(preset) },
                    label = { Text(preset.name) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        // Equalizer Template Studio
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Template Studio (${customTemplates.size})", style = MaterialTheme.typography.titleMedium)
            Row {
                IconButton(onClick = { showSaveDialog = true }) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save current EQ template")
                }
                IconButton(onClick = { exportEqLauncher.launch("auralis_eq_templates.json") }, enabled = customTemplates.isNotEmpty()) {
                    Icon(Icons.Rounded.Upload, contentDescription = "Export EQ templates")
                }
                IconButton(onClick = { importEqLauncher.launch(arrayOf("application/json", "*/*")) }) {
                    Icon(Icons.Rounded.Download, contentDescription = "Import EQ templates")
                }
            }
        }

        if (customTemplates.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.surfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Save your own EQ curves, preview before applying, compare curves side-by-side, or share JSON templates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { showSaveDialog = true }) { Text("Save") }
                }
            }
        } else {
            customTemplates.forEach { tpl ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (dsp.activePresetId == tpl.id) MaterialTheme.colorScheme.primary else ext.border.copy(alpha = 0.5f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { viewModel.applyEqPreset(tpl) }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${tpl.frequenciesHz.size} bands · Preamp ${String.format("%.1f", tpl.preampDb)} dB", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                        IconButton(onClick = { previewingPreset = tpl; viewModel.previewEqPreset(tpl) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Preview template", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { comparePreset = if (comparePreset?.id == tpl.id) null else tpl }) {
                            Icon(
                                Icons.Rounded.CompareArrows,
                                contentDescription = "Compare curve",
                                tint = if (comparePreset?.id == tpl.id) ext.enhanceColor else ext.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { renameTarget = tpl }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.duplicateEqTemplate(tpl) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.deleteEqTemplate(tpl.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = ext.surfaceElevated,
            title = { Text("Save EQ Template") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Template Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = { viewModel.saveCurrentAsEqTemplate(name); showSaveDialog = false }) {
                    Text(stringResource(R.string.action_save))
                }
            }
        )
    }

    renameTarget?.let { tpl ->
        var name by remember { mutableStateOf(tpl.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = ext.surfaceElevated,
            title = { Text("Rename Template") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("New Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.action_cancel)) } },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = { viewModel.renameEqTemplate(tpl, name); renameTarget = null }) { Text(stringResource(R.string.action_save)) }
            }
        )
    }

    if (showCustomFreqDialog) {
        var raw by remember { mutableStateOf(dsp.bands.joinToString(", ") { it.frequencyHz.roundToInt().toString() }) }
        AlertDialog(
            onDismissRequest = { showCustomFreqDialog = false },
            containerColor = ext.surfaceElevated,
            title = { Text("Custom Band Frequencies (Hz)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter 3 to 18 comma-separated frequencies between 20 and 19500 Hz.", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    OutlinedTextField(value = raw, onValueChange = { raw = it }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { showCustomFreqDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
            confirmButton = {
                Button(onClick = {
                    val parsed = raw.split(',', ' ').mapNotNull { it.trim().toFloatOrNull() }.filter { it in 20f..19500f }.take(18)
                    if (parsed.size >= 3) {
                        viewModel.setCustomBandFrequencies(parsed)
                        showCustomFreqDialog = false
                    }
                }) { Text("Apply") }
            }
        )
    }
}

@Composable
private fun FrequencyResponseGraph(
    bands: List<EqBand>,
    compareBands: List<EqBand>?,
    maxDb: Float,
    enabled: Boolean,
    onDrawGainAtIndex: (Int, Float) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val ext = LocalAuralisExtended.current
    val curve = remember(bands) { FrequencyResponseCalculator.computeCurve(bands, pointCount = 96) }
    val cmpCurve = remember(compareBands) { compareBands?.let { FrequencyResponseCalculator.computeCurve(it, pointCount = 96) } }
    val logMin = remember { ln(20.0).toFloat() }
    val logMax = remember { ln(20_000.0).toFloat() }

    fun applyTouch(pos: Offset, w: Float, h: Float) {
        if (bands.isEmpty() || w <= 0f || h <= 0f) return
        val xFrac = (pos.x / w).coerceIn(0f, 1f)
        val freq = exp((logMin + (logMax - logMin) * xFrac).toDouble()).toFloat()
        val nearestIdx = bands.indices.minByOrNull { kotlin.math.abs(ln(bands[it].frequencyHz) - ln(freq)) } ?: return
        val yFrac = (pos.y / h).coerceIn(0f, 1f)
        val gain = (1f - yFrac * 2f) * maxDb
        onDrawGainAtIndex(nearestIdx, gain)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ext.backgroundStart.copy(alpha = 0.7f))
            .pointerInput(bands, maxDb) {
                detectTapGestures { offset -> applyTouch(offset, size.width.toFloat(), size.height.toFloat()) }
            }
            .pointerInput(bands, maxDb) {
                detectDragGestures { change, _ ->
                    change.consume()
                    applyTouch(change.position, size.width.toFloat(), size.height.toFloat())
                }
            }
    ) {
        val midY = size.height / 2f
        // Horizontal dB grid lines
        listOf(-0.5f, 0f, 0.5f).forEach { frac ->
            val y = midY - frac * (size.height * 0.44f)
            drawLine(
                color = if (frac == 0f) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (frac == 0f) 1.5f else 1f
            )
        }
        // Vertical log-frequency grid lines
        listOf(50f, 100f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f).forEach { f ->
            val x = ((ln(f) - logMin) / (logMax - logMin)) * size.width
            drawLine(Color.White.copy(alpha = 0.07f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        }

        // Comparison curve overlay (dashed cyan)
        if (cmpCurve != null) {
            val cp = Path()
            for (i in cmpCurve.indices) {
                val x = i.toFloat() / (cmpCurve.lastIndex.coerceAtLeast(1)) * size.width
                val y = midY - (cmpCurve[i] / maxDb).coerceIn(-1.1f, 1.1f) * (size.height * 0.44f)
                if (i == 0) cp.moveTo(x, y) else cp.lineTo(x, y)
            }
            drawPath(
                path = cp,
                color = ext.enhanceColor.copy(alpha = 0.8f),
                style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            )
        }

        // Active frequency response curve
        val lineColor = if (enabled) primary else ext.mutedText
        val path = Path()
        val fillPath = Path()
        for (i in curve.indices) {
            val x = i.toFloat() / (curve.lastIndex.coerceAtLeast(1)) * size.width
            val y = midY - (curve[i] / maxDb).coerceIn(-1.1f, 1.1f) * (size.height * 0.44f)
            if (i == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, midY)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, midY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f), lineColor.copy(alpha = 0.2f)))
        )
        drawPath(path = path, color = lineColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))

        // Control node dots
        bands.forEach { b ->
            val x = ((ln(b.frequencyHz.coerceIn(20f, 20_000f)) - logMin) / (logMax - logMin)) * size.width
            val y = midY - (b.gainDb / maxDb).coerceIn(-1.05f, 1.05f) * (size.height * 0.44f)
            drawCircle(color = lineColor, radius = 6f, center = Offset(x, y))
            drawCircle(color = Color(0xFF0A0B0E), radius = 2.5f, center = Offset(x, y))
        }
    }
}

@Composable
private fun VerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        modifier = modifier
            .graphicsLayer {
                rotationZ = 270f
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxHeight
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(-placeable.width, 0)
                }
            }
    )
}
