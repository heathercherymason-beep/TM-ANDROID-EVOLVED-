package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.compatibility.CompatStatus
import com.example.ui.MainUiState
import com.example.ui.theme.ConcreteSurfaceHigh
import com.example.ui.theme.MaterialCopper
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.SpectralTeal
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn

@Composable
fun CompatibilityScreen(
    uiState: MainUiState,
    onRefreshHardware: () -> Unit,
    modifier: Modifier = Modifier
) {
    val device = uiState.deviceProfile
    val compat = uiState.compatibility

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = "Device Hardware & Vulkan Probe",
                subtitle = "Live Android NDK/EGL/PackageManager telemetry"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = SpectralTeal)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = device?.manufacturerModel ?: "Probing device...",
                            style = MaterialTheme.typography.titleSmall,
                            color = ParchmentText
                        )
                    }
                    IconButton(
                        onClick = onRefreshHardware,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("refresh_hardware_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh hardware probe", tint = SpectralTeal)
                    }
                }

                if (device != null) {
                    TelemetryRow("OS / Kernel", device.androidVersionLabel)
                    TelemetryRow("SoC / Hardware", device.socName)
                    TelemetryRow("ABIs", device.supportedAbis.joinToString(", "), valueColor = if (device.isArm64) StatusPass else StatusWarn)
                    TelemetryRow(
                        "CPU Topology",
                        "${device.cpuCores} cores" + (device.maxClusterClockMhz?.let { " (Max $it MHz)" } ?: "")
                    )
                    TelemetryRow(
                        "System RAM",
                        "${formatBytes(device.totalRamBytes)} total / ${formatBytes(device.availableRamBytes)} free"
                    )
                    TelemetryRow(
                        "Internal Storage",
                        "${formatBytes(device.freeStorageBytes)} free of ${formatBytes(device.totalStorageBytes)}"
                    )
                    TelemetryRow(
                        "Vulkan API",
                        if (device.vulkanSupported) "${device.vulkanVersionString} (Level ${device.vulkanLevel}, Compute ${device.vulkanComputeLevel})" else "Not Advertised",
                        valueColor = if (device.vulkanSupported) SpectralTeal else StatusWarn
                    )
                    TelemetryRow("GPU Renderer", "${device.gpuVendor} • ${device.gpuRenderer}")
                    TelemetryRow("GLES Driver", device.glesVersion)
                    TelemetryRow("Thermal State", device.thermalStatusLabel)
                }
            }
        }

        item {
            SectionCard(
                title = "Port Readiness Index: ${compat.readinessScore}%",
                subtitle = compat.blockerReason,
                accentColor = MaterialCopper
            ) {
                LinearProgressIndicator(
                    progress = { compat.readinessScore / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = SpectralTeal,
                    trackColor = ConcreteSurfaceHigh
                )
            }
        }

        item {
            Text(
                text = "TECHNICAL FEASIBILITY & ARCHITECTURE MATRIX",
                style = MaterialTheme.typography.labelMedium,
                color = SpectralTeal
            )
        }

        items(compat.checks, key = { it.id }) { check ->
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = check.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = ParchmentText,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(status = check.status)
                }
                Text(
                    text = check.observedValue,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (check.status) {
                        CompatStatus.PASS -> SpectralTeal
                        CompatStatus.WARN -> StatusWarn
                        CompatStatus.BLOCKER -> MaterialCopper
                        CompatStatus.PENDING -> MutedSlateText
                    }
                )
                Text(
                    text = check.engineeringAnalysis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlateText
                )
                Column {
                    Text(
                        text = "MITIGATION / NEXT STEP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialCopper
                    )
                    Text(
                        text = check.recommendedAction,
                        style = MaterialTheme.typography.bodySmall,
                        color = ParchmentText
                    )
                }
            }
        }
    }
}
