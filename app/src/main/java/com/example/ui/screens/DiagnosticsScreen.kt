package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.diagnostics.LogSeverity
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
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
fun DiagnosticsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val saves = uiState.scanReport?.saveFiles ?: emptyList()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = "Save-Data Management (UE4 GVAS)",
                subtitle = "Non-destructive backup from /TM/Saved/SaveGames/ into app sandbox",
                accentColor = MaterialCopper
            ) {
                if (saves.isEmpty()) {
                    Text(
                        text = "No .sav files detected yet. Run a /TM/ folder scan or inspect a single .sav file in the Inspector tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlateText
                    )
                } else {
                    saves.forEach { save ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ConcreteSurfaceHigh,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = save.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentText
                                )
                                TelemetryRow(
                                    "GVAS Format",
                                    if (save.isGvas) "Valid GVAS v${save.saveGameVersion} (Pkg ${save.packageUe4Version})" else "Non-GVAS binary",
                                    valueColor = if (save.isGvas) StatusPass else StatusWarn
                                )
                                save.engineVersionString?.let {
                                    TelemetryRow("Engine Build", it, valueColor = SpectralTeal)
                                }
                                save.saveClassName?.let {
                                    TelemetryRow("Save Class", it)
                                }
                                TelemetryRow("Size", formatBytes(save.fileSizeBytes))
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = { viewModel.backupSave(save) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("backup_save_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialCopper,
                                        contentColor = ObsidianBg
                                    )
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Backup Copy to Sandbox")
                                }
                            }
                        }
                    }
                }

                if (uiState.sandboxBackups.isNotEmpty()) {
                    Text(
                        text = "SANDBOX BACKUPS (${uiState.sandboxBackups.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SpectralTeal
                    )
                    uiState.sandboxBackups.forEach { file ->
                        TelemetryRow(file.name, formatBytes(file.length()), valueColor = StatusPass)
                    }
                }
            }
        }

        uiState.lastCrashReport?.let { crash ->
            item {
                SectionCard(
                    title = "Last Uncaught Crash Trace",
                    subtitle = "Captured automatically by MediumApplication crash handler",
                    accentColor = StatusFail
                ) {
                    Text(
                        text = crash.take(1600),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusFail,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ConcreteSurfaceHigh)
                            .padding(10.dp)
                    )
                    TextButton(onClick = { viewModel.clearLastCrash() }) {
                        Text("Dismiss Crash Trace", color = MutedSlateText)
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Runtime & Scanner Diagnostic Log (${uiState.logs.size})",
                subtitle = "Persistent session log stored at files/diagnostics/session.log",
                accentColor = SpectralTeal
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("MediumEvolvedDiag", viewModel.buildDiagnosticExport()))
                            viewModel.logEvent("Diagnostics", "Copied full diagnostic report to clipboard.")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_diagnostics_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Report")
                    }

                    OutlinedButton(
                        onClick = { viewModel.clearLogs() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("clear_logs_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Logs")
                    }
                }
            }
        }

        items(uiState.logs.asReversed()) { entry ->
            val color = when (entry.severity) {
                LogSeverity.INFO -> SpectralTeal
                LogSeverity.WARN -> StatusWarn
                LogSeverity.ERROR -> StatusFail
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ConcreteSurfaceHigh)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "[${entry.timestamp}] [${entry.severity}] [${entry.tag}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = color
                )
                Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = ParchmentText
                )
            }
        }
    }
}
