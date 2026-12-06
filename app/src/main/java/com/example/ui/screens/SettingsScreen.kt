package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AudioBackend
import com.example.data.DualRealityMode
import com.example.data.GraphicsBackend
import com.example.data.QualityTier
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ConcreteSurfaceHigh
import com.example.ui.theme.MaterialCopper
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.SpectralTeal
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val s = uiState.settings

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = "Target Hardware Profile Preset",
                subtitle = "All settings persist locally in DataStore for Phase 5+ UE4/DXVK injection",
                accentColor = MaterialCopper
            ) {
                Button(
                    onClick = { viewModel.applyHelioG99Preset() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("apply_g99_preset_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialCopper,
                        contentColor = ObsidianBg
                    )
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Apply Blackview BV9300 (Helio G99 / Mali-G57) Preset")
                }
            }
        }

        item {
            SectionCard(
                title = "Graphics & Dual-Reality Configuration",
                subtitle = "Controls split-viewport render cost and Vulkan shader translation"
            ) {
                Text(
                    text = "Internal Render Scale: ${s.renderScalePercent}%",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentText
                )
                Slider(
                    value = s.renderScalePercent.toFloat(),
                    onValueChange = { viewModel.updateGraphics(renderScalePercent = it.roundToInt()) },
                    valueRange = 45f..100f,
                    steps = 10,
                    colors = SliderDefaults.colors(thumbColor = SpectralTeal, activeTrackColor = SpectralTeal)
                )

                Text(
                    text = "Dual-Reality Viewport Strategy",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentText
                )
                DualRealityMode.entries.forEach { mode ->
                    val selected = s.dualRealityMode == mode
                    Surface(
                        onClick = { viewModel.updateGraphics(dualRealityMode = mode) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) ConcreteSurfaceHigh else ObsidianBg,
                        border = BorderStroke(1.dp, if (selected) SpectralTeal else BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) SpectralTeal else ParchmentText
                            )
                            Text(
                                text = mode.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlateText
                            )
                        }
                    }
                }

                Text(
                    text = "Graphics Backend",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentText
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GraphicsBackend.entries.forEach { backend ->
                        FilterChip(
                            selected = s.graphicsBackend == backend,
                            onClick = { viewModel.updateGraphics(graphicsBackend = backend) },
                            label = { Text(backend.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SpectralTeal.copy(alpha = 0.2f),
                                selectedLabelColor = SpectralTeal
                            )
                        )
                    }
                }

                Text(
                    text = "Frame Rate Cap",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentText
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 45, 60).forEach { fps ->
                        FilterChip(
                            selected = s.fpsCap == fps,
                            onClick = { viewModel.updateGraphics(fpsCap = fps) },
                            label = { Text("$fps FPS") }
                        )
                    }
                }

                Text(
                    text = "Texture Streaming Pool (r.Streaming.PoolSize)",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentText
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(512, 1024, 1536, 2048, 3072).forEach { mb ->
                        FilterChip(
                            selected = s.texturePoolMb == mb,
                            onClick = { viewModel.updateGraphics(texturePoolMb = mb) },
                            label = { Text("${mb}MB") }
                        )
                    }
                }

                Text(
                    text = "Shadow Quality",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentText
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QualityTier.entries.forEach { tier ->
                        FilterChip(
                            selected = s.shadowQuality == tier,
                            onClick = { viewModel.updateGraphics(shadowQuality = tier) },
                            label = { Text(tier.label) }
                        )
                    }
                }

                SettingToggleRow(
                    title = "Async Vulkan Shader Pre-Cache",
                    subtitle = "Reduces dual-world transition stutter on Mali drivers",
                    checked = s.asyncShaderCompile,
                    onCheckedChange = { viewModel.updateGraphics(asyncShaderCompile = it) }
                )

                SettingToggleRow(
                    title = "FSR 1.0 Spatial Upscaling",
                    subtitle = "Reconstructs 1080p output from 60-65% render scale",
                    checked = s.fsrUpscaling,
                    onCheckedChange = { viewModel.updateGraphics(fsrUpscaling = it) }
                )
            }
        }

        item {
            SectionCard(
                title = "Audio & Wwise/XAudio2 Configuration",
                subtitle = "Low-latency Android audio routing for dual-reality mixing"
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioBackend.entries.forEach { backend ->
                        FilterChip(
                            selected = s.audioBackend == backend,
                            onClick = { viewModel.updateAudio(audioBackend = backend) },
                            label = { Text(backend.label) }
                        )
                    }
                }

                VolumeSlider("Master Volume", s.masterVolume) { viewModel.updateAudio(masterVolume = it) }
                VolumeSlider("Dialogue / Voice", s.voiceVolume) { viewModel.updateAudio(voiceVolume = it) }
                VolumeSlider("Dual-World Music", s.musicVolume) { viewModel.updateAudio(musicVolume = it) }
                VolumeSlider("Ambient & SFX", s.sfxVolume) { viewModel.updateAudio(sfxVolume = it) }

                SettingToggleRow(
                    title = "Spatial Dual-Reality Crossfade",
                    subtitle = "Balances Material vs Spirit audio buses dynamically",
                    checked = s.spatialDualMix,
                    onCheckedChange = { viewModel.updateAudio(spatialDualMix = it) }
                )
            }
        }

        item {
            SectionCard(
                title = "Touchscreen Controls Calibration",
                subtitle = "Customize virtual joystick & camera parameters"
            ) {
                Text(
                    text = "Virtual Joystick Scale: ${String.format("%.2fx", s.joystickScale)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentText
                )
                Slider(
                    value = s.joystickScale,
                    onValueChange = { viewModel.updateControls(joystickScale = it) },
                    valueRange = 0.75f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = MaterialCopper, activeTrackColor = MaterialCopper)
                )

                Text(
                    text = "Camera Touch Sensitivity: ${String.format("%.2fx", s.cameraSensitivity)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentText
                )
                Slider(
                    value = s.cameraSensitivity,
                    onValueChange = { viewModel.updateControls(cameraSensitivity = it) },
                    valueRange = 0.4f..2.5f,
                    colors = SliderDefaults.colors(thumbColor = MaterialCopper, activeTrackColor = MaterialCopper)
                )

                Text(
                    text = "HUD Opacity: ${(s.controlOpacity * 100).roundToInt()}%",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentText
                )
                Slider(
                    value = s.controlOpacity,
                    onValueChange = { viewModel.updateControls(controlOpacity = it) },
                    valueRange = 0.35f..1.0f
                )

                SettingToggleRow(
                    title = "Haptic Tactile Feedback",
                    subtitle = "Vibrate on Spirit Ability, Focus, and Interaction taps",
                    checked = s.hapticFeedback,
                    onCheckedChange = { viewModel.updateControls(hapticFeedback = it) }
                )
                SettingToggleRow(
                    title = "Invert Camera Y-Axis",
                    subtitle = "Reverses vertical touch-look delta",
                    checked = s.invertCameraY,
                    onCheckedChange = { viewModel.updateControls(invertCameraY = it) }
                )
            }
        }
    }
}

@Composable
private fun VolumeSlider(
    label: String,
    value: Float,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = ParchmentText)
            Text(text = "${(value * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = SpectralTeal)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = SpectralTeal, activeTrackColor = SpectralTeal)
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = ParchmentText)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedSlateText)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
