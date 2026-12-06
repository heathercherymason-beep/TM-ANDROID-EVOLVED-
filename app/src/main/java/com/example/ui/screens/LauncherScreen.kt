package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.MainUiState
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ConcreteSurface
import com.example.ui.theme.ConcreteSurfaceHigh
import com.example.ui.theme.MaterialCopper
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.SpectralTeal
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn

private data class MilestonePhase(
    val number: Int,
    val title: String,
    val detail: String,
    val isActiveOrDone: Boolean,
    val isCompleted: Boolean
)

@Composable
fun LauncherScreen(
    uiState: MainUiState,
    onNavigateToScanner: () -> Unit,
    onNavigateToCompatibility: () -> Unit,
    onOpenControlsOverlay: () -> Unit,
    onLogPlayAttempt: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPlayGateDialog by remember { mutableStateOf(false) }

    val phases = remember(uiState.scanReport) {
        val report = uiState.scanReport
        val scanned = report != null
        listOf(
            MilestonePhase(1, "Phase 1: File & Header Inspection", "SAF /TM/ scanner, PE32+ parser, UE4 Pak & GVAS reader", true, scanned),
            MilestonePhase(2, "Phase 2: UE4 Version & API Mapping", "Confirm exact UE4 branch, Oodle/Pak encryption & Win64 DLLs", true, report != null && report.executables.isNotEmpty()),
            MilestonePhase(3, "Phase 3: Android Port Architecture", "ARM64/Vulkan/Dual-Reality feasibility matrix", true, true),
            MilestonePhase(4, "Phase 4: Launcher & Config Host", "DataStore Graphics/Audio config, Save backup & Crash logs", true, true),
            MilestonePhase(5, "Phase 5: Runtime Bridge Integration", "Requires Box64/FEX + Wine64 + DXVK/VKD3D NDK layer", false, false),
            MilestonePhase(6, "Phase 6: Dual-Reality Vulkan Pass", "Validate split-viewport shader translation on Mali-G57 MC2", false, false),
            MilestonePhase(7, "Phase 7: Gameplay & Touch Input", "Bind touch overlay events to runtime input bridge", true, false),
            MilestonePhase(8, "Phase 8: Thermal Tuning & Release APK", "Profile BV9300 sustained FPS & package final build", false, false)
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            // Hero Dual-Reality Card
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = ConcreteSurface,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_banner),
                            contentDescription = "The Medium dual-reality split artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            ObsidianBg.copy(alpha = 0.55f),
                                            ConcreteSurface
                                        )
                                    )
                                )
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ObsidianBg.copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, SpectralTeal.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "EXPERIMENTAL PORT • PHASE 1–4 HOST",
                                style = MaterialTheme.typography.labelSmall,
                                color = SpectralTeal,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "THE MEDIUM EVOLVED",
                                style = MaterialTheme.typography.displaySmall,
                                color = ParchmentText
                            )
                            Text(
                                text = stringResource(R.string.launcher_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlateText
                            )
                        }
                    }

                    DualRealityDivider()

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.launcher_target_dir_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialCopper
                        )

                        Button(
                            onClick = {
                                onLogPlayAttempt()
                                showPlayGateDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("play_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpectralTeal,
                                contentColor = ObsidianBg
                            ),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.launcher_play),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onNavigateToScanner,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("launcher_scan_button"),
                                border = BorderStroke(1.dp, MaterialCopper.copy(alpha = 0.7f)),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    Icons.Filled.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialCopper,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan /TM/", color = ParchmentText)
                            }

                            OutlinedButton(
                                onClick = onOpenControlsOverlay,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("launcher_controls_button"),
                                border = BorderStroke(1.dp, SpectralTeal.copy(alpha = 0.7f)),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    Icons.Filled.Gamepad,
                                    contentDescription = null,
                                    tint = SpectralTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Touch HUD", color = ParchmentText)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Live Environment Snapshot",
                subtitle = "Real telemetry from Android hardware & linked SAF game folder"
            ) {
                val report = uiState.scanReport
                val device = uiState.deviceProfile
                TelemetryRow(
                    label = "Linked Game Folder",
                    value = report?.rootLabel ?: if (uiState.settings.linkedTreeUri.isNotBlank()) "Permission expired — re-select" else "Not linked (/storage/emulated/0/TM/)",
                    valueColor = if (report != null) StatusPass else StatusWarn
                )
                TelemetryRow(
                    label = "Detected Engine",
                    value = report?.inferredUeVersion ?: "Awaiting /TM/ directory scan"
                )
                TelemetryRow(
                    label = "Executable Target",
                    value = report?.inferredArchitecture ?: "Awaiting .exe PE header inspection"
                )
                TelemetryRow(
                    label = "Host SoC & GPU",
                    value = device?.let { "${it.socName} • ${it.gpuRenderer}" } ?: "Probing..."
                )
                TelemetryRow(
                    label = "Vulkan Support",
                    value = device?.let {
                        if (it.vulkanSupported) "Vulkan ${it.vulkanVersionString} (Level ${it.vulkanLevel})" else "No Vulkan hardware feature"
                    } ?: "Probing...",
                    valueColor = if (device?.vulkanSupported == true) SpectralTeal else StatusWarn
                )
                TelemetryRow(
                    label = "Active Profile",
                    value = "${uiState.settings.dualRealityMode.label} @ ${uiState.settings.renderScalePercent}% (${uiState.settings.fpsCap} FPS)"
                )

                TextButton(
                    onClick = onNavigateToCompatibility,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Open Full Compatibility Matrix", color = SpectralTeal)
                }
            }
        }

        item {
            SectionCard(
                title = "Experimental Port Development Phases",
                subtitle = "Honest milestone status — no simulated or fake execution"
            ) {
                phases.forEach { phase ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ConcreteSurfaceHigh)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val icon = when {
                            phase.isCompleted -> Icons.Filled.CheckCircle
                            phase.isActiveOrDone -> Icons.Filled.Build
                            else -> Icons.Filled.RadioButtonUnchecked
                        }
                        val tint = when {
                            phase.isCompleted -> StatusPass
                            phase.isActiveOrDone -> MaterialCopper
                            else -> MutedSlateText
                        }
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = phase.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ParchmentText
                            )
                            Text(
                                text = phase.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlateText
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPlayGateDialog) {
        AlertDialog(
            onDismissRequest = { showPlayGateDialog = false },
            containerColor = ConcreteSurface,
            icon = {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialCopper)
            },
            title = {
                Text(
                    text = stringResource(R.string.launcher_no_runtime_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = ParchmentText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.launcher_no_runtime_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlateText
                    )
                    Surface(
                        color = ConcreteSurfaceHigh,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Current Gate Status:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialCopper
                            )
                            Text(
                                text = "• Game Files: ${if (uiState.scanReport?.hasCompleteGamePayload == true) "PE + Pak Verified" else "Not yet verified"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ParchmentText
                            )
                            Text(
                                text = "• Box64 / Wine64 / DXVK Bridge: Not bundled (Phase 5)",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusWarn
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPlayGateDialog = false
                        onOpenControlsOverlay()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpectralTeal,
                        contentColor = ObsidianBg
                    )
                ) {
                    Text("Test Touch Controls HUD")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPlayGateDialog = false
                    onNavigateToScanner()
                }) {
                    Text("Inspect /TM/ Files", color = MaterialCopper)
                }
            }
        )
    }
}
