package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.scanner.ScanStatus
import com.example.ui.MainUiState
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ConcreteSurfaceHigh
import com.example.ui.theme.MaterialCopper
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.SpectralTeal
import com.example.ui.theme.StatusFail
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn

@Composable
fun ScannerScreen(
    uiState: MainUiState,
    onDirectoryPicked: (Uri) -> Unit,
    onSingleFilePicked: (Uri) -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onDirectoryPicked(uri)
    }

    val singleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSingleFilePicked(uri)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = "Game-File Scanner & Binary Inspector",
                subtitle = "Read-only SAF inspection of /storage/emulated/0/TM/ (never alters original files)",
                accentColor = SpectralTeal
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { folderLauncher.launch(null) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_folder_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SpectralTeal,
                            contentColor = ObsidianBg
                        )
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.scanner_pick_folder))
                    }

                    OutlinedButton(
                        onClick = { singleFileLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_file_button"),
                        border = BorderStroke(1.dp, MaterialCopper.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialCopper, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.scanner_pick_file), color = ParchmentText)
                    }
                }

                if (uiState.settings.linkedTreeUri.isNotBlank()) {
                    OutlinedButton(
                        onClick = onRescan,
                        enabled = uiState.scanStatus != ScanStatus.SCANNING,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("rescan_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.scanner_rescan))
                    }
                }

                if (uiState.scanStatus == ScanStatus.SCANNING) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = SpectralTeal,
                            trackColor = ConcreteSurfaceHigh
                        )
                        Text(
                            text = "Scanned ${uiState.scanProgress.filesScanned} files (${uiState.scanProgress.dirsScanned} dirs): ${uiState.scanProgress.currentItem}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SpectralTeal
                        )
                    }
                }

                uiState.scanError?.let { err ->
                    Text(
                        text = "Scan Error: $err",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusFail
                    )
                }
            }
        }

        val report = uiState.scanReport
        if (report == null && uiState.scanStatus != ScanStatus.SCANNING) {
            item {
                SectionCard(
                    title = stringResource(R.string.scanner_empty_title),
                    subtitle = stringResource(R.string.scanner_empty_body)
                ) {
                    Text(
                        text = "Tip: Tap 'Select /TM/ Folder' above, browse to Internal Storage -> TM, and tap 'Use this folder'.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialCopper
                    )
                }
            }
        } else if (report != null) {
            item {
                SectionCard(
                    title = "Scan Summary: ${report.rootLabel}",
                    subtitle = "Completed in ${report.scanDurationMs} ms"
                ) {
                    TelemetryRow("Files / Directories", "${report.totalFilesScanned} files / ${report.totalDirectoriesScanned} dirs")
                    TelemetryRow("Total Footprint", formatBytes(report.totalSizeBytes))
                    TelemetryRow("UE4 Version", report.inferredUeVersion, valueColor = SpectralTeal)
                    TelemetryRow("Target Architecture", report.inferredArchitecture, valueColor = MaterialCopper)
                    TelemetryRow("Shipping Binary", report.inferredShippingExe ?: "Not found")
                    TelemetryRow(
                        "Middleware Counts",
                        "${report.pakArchives.size} .pak | ${report.ioStoreFilesCount} IoStore | ${report.wwiseBanksCount} Wwise | ${report.binkVideosCount} Bink"
                    )
                    if (report.warnings.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        report.warnings.forEach { warn ->
                            Text(
                                text = "! $warn",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusWarn
                            )
                        }
                    }
                }
            }

            if (report.executables.isNotEmpty()) {
                item {
                    Text(
                        text = "PE EXECUTABLES (${report.executables.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialCopper
                    )
                }
                items(report.executables) { exe ->
                    SectionCard(
                        title = exe.fileName,
                        subtitle = "${exe.relativePath} • ${formatBytes(exe.fileSizeBytes)}",
                        accentColor = if (exe.isValidPe) MaterialCopper else StatusFail
                    ) {
                        if (!exe.isValidPe) {
                            Text(
                                text = exe.errorDetail ?: "Invalid PE header",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusFail
                            )
                        } else {
                            TelemetryRow("PE Format / Arch", "${exe.peFormat} • ${exe.machineArch}")
                            TelemetryRow("Subsystem", "${exe.subsystem} (${exe.sectionCount} sections)")
                            TelemetryRow("Compile Timestamp", exe.compileTimestampUtc)
                            TelemetryRow("UE4 Signature", exe.detectedUeVersion ?: "Not in first 28 MB slice", valueColor = SpectralTeal)
                            if (exe.graphicsApis.isNotEmpty()) {
                                TelemetryRow("Graphics APIs", exe.graphicsApis.joinToString(", "))
                            }
                            if (exe.audioMiddleware.isNotEmpty()) {
                                TelemetryRow("Audio Middleware", exe.audioMiddleware.joinToString(", "))
                            }
                            if (exe.drmOrOnlineSdks.isNotEmpty()) {
                                TelemetryRow("Online / SDK DLLs", exe.drmOrOnlineSdks.joinToString(", "), valueColor = StatusWarn)
                            }
                            if (exe.detectedDllDependencies.isNotEmpty()) {
                                Text(
                                    text = "Imports: ${exe.detectedDllDependencies.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlateText
                                )
                            }
                        }
                    }
                }
            }

            if (report.pakArchives.isNotEmpty()) {
                item {
                    Text(
                        text = "UNREAL PAK ARCHIVES (${report.pakArchives.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SpectralTeal
                    )
                }
                items(report.pakArchives) { pak ->
                    SectionCard(
                        title = pak.fileName,
                        subtitle = "${pak.relativePath} • ${formatBytes(pak.fileSizeBytes)}"
                    ) {
                        TelemetryRow(
                            "Pak Magic (0x5A6F12E1)",
                            if (pak.hasValidMagic) "Verified (Pak v${pak.pakVersion})" else "Missing / Custom",
                            valueColor = if (pak.hasValidMagic) StatusPass else StatusWarn
                        )
                        pak.encryptedIndex?.let { enc ->
                            TelemetryRow(
                                "Index Encryption",
                                if (enc) "Encrypted (AES key needed)" else "Unencrypted",
                                valueColor = if (enc) StatusWarn else StatusPass
                            )
                        }
                        if (pak.compressionMethods.isNotEmpty()) {
                            TelemetryRow("Compression", pak.compressionMethods.joinToString(", "))
                        }
                        if (pak.indexSize != null) {
                            TelemetryRow("Index Offset / Size", "${pak.indexOffset} / ${formatBytes(pak.indexSize)}")
                        }
                        Text(text = pak.note, style = MaterialTheme.typography.bodySmall, color = MutedSlateText)
                    }
                }
            }

            if (report.iniFiles.isNotEmpty()) {
                item {
                    Text(
                        text = "ENGINE & CONFIG INI FILES (${report.iniFiles.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSlateText
                    )
                }
                items(report.iniFiles.take(8)) { ini ->
                    SectionCard(title = ini.fileName, subtitle = ini.relativePath) {
                        if (ini.detectedRhiHints.isNotEmpty()) {
                            Text(
                                text = "RHI / Render Hints:",
                                style = MaterialTheme.typography.labelMedium,
                                color = SpectralTeal
                            )
                            ini.detectedRhiHints.forEach { hint ->
                                Text(text = hint, style = MaterialTheme.typography.bodySmall, color = ParchmentText)
                            }
                        } else {
                            ini.previewLines.take(5).forEach { line ->
                                Text(text = line, style = MaterialTheme.typography.bodySmall, color = MutedSlateText)
                            }
                        }
                    }
                }
            }
        }

        // Always provide exact upload instructions for Phase 2 remote inspection
        item {
            SectionCard(
                title = stringResource(R.string.scanner_upload_guide_title),
                subtitle = "AI Studio runs in a cloud build container without access to your phone's /storage/emulated/0/TM/",
                accentColor = MaterialCopper
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, tint = MaterialCopper)
                    Text(
                        text = "To continue Phase 2 analysis directly in chat, share the scan summary or upload these small files (do NOT upload multi-GB .pak blobs):",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentText
                    )
                }
                val neededFiles = listOf(
                    "1. Directory tree listing of /storage/emulated/0/TM/ (filenames + sizes)",
                    "2. Main shipping executable (e.g., Medium/Binaries/Win64/Medium-Win64-Shipping.exe)",
                    "3. DLL list inside Medium/Binaries/Win64/ and Engine/Binaries/ThirdParty/",
                    "4. Config files: DefaultEngine.ini, Engine.ini, GameUserSettings.ini",
                    "5. Optional: One small .sav file (Saved/SaveGames/*.sav) & last 1 KB of a .pak file"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ConcreteSurfaceHigh)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    neededFiles.forEach { itemText ->
                        Text(text = itemText, style = MaterialTheme.typography.bodySmall, color = MutedSlateText)
                    }
                }
            }
        }
    }
}
