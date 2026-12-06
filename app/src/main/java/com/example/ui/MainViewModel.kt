package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MediumApplication
import com.example.compatibility.CompatibilityEvaluator
import com.example.compatibility.DeviceProfile
import com.example.compatibility.DeviceProfiler
import com.example.compatibility.PortArchitectureSummary
import com.example.data.AudioBackend
import com.example.data.DualRealityMode
import com.example.data.GraphicsBackend
import com.example.data.QualityTier
import com.example.data.RuntimeSettings
import com.example.diagnostics.DiagnosticLogEntry
import com.example.scanner.GameDirectoryScanner
import com.example.scanner.GameScanReport
import com.example.scanner.SaveInspectionResult
import com.example.scanner.ScanProgress
import com.example.scanner.ScanStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class MainUiState(
    val settings: RuntimeSettings = RuntimeSettings(),
    val deviceProfile: DeviceProfile? = null,
    val scanStatus: ScanStatus = ScanStatus.IDLE,
    val scanProgress: ScanProgress = ScanProgress(),
    val scanReport: GameScanReport? = null,
    val scanError: String? = null,
    val compatibility: PortArchitectureSummary = CompatibilityEvaluator.evaluate(null, null, RuntimeSettings()),
    val sandboxBackups: List<File> = emptyList(),
    val logs: List<DiagnosticLogEntry> = emptyList(),
    val lastCrashReport: String? = null,
    val transientBanner: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MediumApplication
    private val settingsRepo = app.settingsRepository
    private val logStore = app.logStore
    private val scanner = GameDirectoryScanner(application.applicationContext, logStore)

    private val _deviceProfile = MutableStateFlow<DeviceProfile?>(null)
    private val _scanStatus = MutableStateFlow(ScanStatus.IDLE)
    private val _scanProgress = MutableStateFlow(ScanProgress())
    private val _scanReport = MutableStateFlow<GameScanReport?>(null)
    private val _scanError = MutableStateFlow<String?>(null)
    private val _sandboxBackups = MutableStateFlow<List<File>>(scanner.listSandboxBackups())
    private val _banner = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MainUiState> = combine(
        settingsRepo.settingsFlow,
        _deviceProfile,
        _scanStatus,
        _scanProgress,
        _scanReport,
        _scanError,
        _sandboxBackups,
        logStore.entries,
        logStore.lastCrashReport,
        _banner
    ) { values ->
        val settings = values[0] as RuntimeSettings
        val device = values[1] as DeviceProfile?
        val status = values[2] as ScanStatus
        val progress = values[3] as ScanProgress
        val report = values[4] as GameScanReport?
        val err = values[5] as String?
        @Suppress("UNCHECKED_CAST")
        val backups = values[6] as List<File>
        @Suppress("UNCHECKED_CAST")
        val logEntries = values[7] as List<DiagnosticLogEntry>
        val crash = values[8] as String?
        val banner = values[9] as String?

        MainUiState(
            settings = settings,
            deviceProfile = device,
            scanStatus = status,
            scanProgress = progress,
            scanReport = report,
            scanError = err,
            compatibility = CompatibilityEvaluator.evaluate(device, report, settings),
            sandboxBackups = backups,
            logs = logEntries,
            lastCrashReport = crash,
            transientBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        refreshHardwareProfile()
        autoRescanLinkedUri()
    }

    fun refreshHardwareProfile() {
        viewModelScope.launch {
            val profile = DeviceProfiler.probe(app.applicationContext)
            _deviceProfile.value = profile
            logStore.info(
                "Hardware",
                "Probed ${profile.manufacturerModel} | SoC: ${profile.socName} | GPU: ${profile.gpuRenderer} | Vulkan: ${profile.vulkanVersionString}"
            )
        }
    }

    private fun autoRescanLinkedUri() {
        viewModelScope.launch {
            val saved = settingsRepo.settingsFlow.first().linkedTreeUri
            if (saved.isNotBlank()) {
                val uri = Uri.parse(saved)
                val hasPerm = app.contentResolver.persistedUriPermissions.any {
                    it.uri == uri && it.isReadPermission
                }
                if (hasPerm) {
                    scanTree(uri)
                } else {
                    logStore.warn("Scanner", "Previously linked folder permission expired; re-selection required.")
                }
            }
        }
    }

    fun onDirectoryPicked(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }.onFailure {
                logStore.warn("SAF", "Could not persist read permission: ${it.message}")
            }
            settingsRepo.setLinkedTreeUri(uri.toString())
            scanTree(uri)
        }
    }

    fun rescanLinkedDirectory() {
        viewModelScope.launch {
            val uriStr = uiState.value.settings.linkedTreeUri
            if (uriStr.isBlank()) {
                _banner.value = "No game folder linked yet. Select /storage/emulated/0/TM/ first."
                return@launch
            }
            scanTree(Uri.parse(uriStr))
        }
    }

    private suspend fun scanTree(uri: Uri) {
        _scanStatus.value = ScanStatus.SCANNING
        _scanError.value = null
        _scanProgress.value = ScanProgress()
        runCatching {
            scanner.scanSafTree(uri) { progress ->
                _scanProgress.value = progress
            }
        }.onSuccess { report ->
            _scanReport.value = report
            _scanStatus.value = ScanStatus.COMPLETED
            _banner.value = "Scanned ${report.totalFilesScanned} files in ${report.scanDurationMs} ms."
        }.onFailure { err ->
            _scanStatus.value = ScanStatus.ERROR
            _scanError.value = err.message ?: "Directory scan failed."
            logStore.error("Scanner", "Scan failed: ${err.message}")
        }
    }

    fun onSingleFilePicked(uri: Uri) {
        viewModelScope.launch {
            _scanStatus.value = ScanStatus.SCANNING
            _scanError.value = null
            var name = uri.lastPathSegment ?: "unknown_file"
            var size = 0L
            runCatching {
                app.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (c.moveToFirst()) {
                        if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                        if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
                    }
                }
            }
            _scanProgress.value = ScanProgress(1, 0, "Inspecting $name")
            runCatching {
                scanner.inspectSingleFile(uri, name, size)
            }.onSuccess { report ->
                _scanReport.value = report
                _scanStatus.value = ScanStatus.COMPLETED
                _banner.value = "Inspected single file: $name"
            }.onFailure { err ->
                _scanStatus.value = ScanStatus.ERROR
                _scanError.value = err.message ?: "File inspection failed."
                logStore.error("Scanner", "Single-file inspection error: ${err.message}")
            }
        }
    }

    fun backupSave(save: SaveInspectionResult) {
        viewModelScope.launch {
            scanner.backupSaveFileToSandbox(save)
                .onSuccess { file ->
                    _sandboxBackups.value = scanner.listSandboxBackups()
                    _banner.value = "Backed up ${file.name} to sandbox."
                }
                .onFailure { err ->
                    _banner.value = "Backup failed: ${err.message}"
                    logStore.error("Saves", "Save backup error: ${err.message}")
                }
        }
    }

    fun updateGraphics(
        renderScalePercent: Int? = null,
        dualRealityMode: DualRealityMode? = null,
        graphicsBackend: GraphicsBackend? = null,
        fpsCap: Int? = null,
        texturePoolMb: Int? = null,
        shadowQuality: QualityTier? = null,
        postProcessing: QualityTier? = null,
        asyncShaderCompile: Boolean? = null,
        fsrUpscaling: Boolean? = null
    ) {
        viewModelScope.launch {
            settingsRepo.updateGraphics(
                renderScalePercent, dualRealityMode, graphicsBackend, fpsCap,
                texturePoolMb, shadowQuality, postProcessing, asyncShaderCompile, fsrUpscaling
            )
        }
    }

    fun updateAudio(
        masterVolume: Float? = null,
        voiceVolume: Float? = null,
        musicVolume: Float? = null,
        sfxVolume: Float? = null,
        audioBackend: AudioBackend? = null,
        spatialDualMix: Boolean? = null
    ) {
        viewModelScope.launch {
            settingsRepo.updateAudio(
                masterVolume, voiceVolume, musicVolume, sfxVolume, audioBackend, spatialDualMix
            )
        }
    }

    fun updateControls(
        hapticFeedback: Boolean? = null,
        joystickScale: Float? = null,
        cameraSensitivity: Float? = null,
        controlOpacity: Float? = null,
        invertCameraY: Boolean? = null
    ) {
        viewModelScope.launch {
            settingsRepo.updateControls(
                hapticFeedback, joystickScale, cameraSensitivity, controlOpacity, invertCameraY
            )
        }
    }

    fun applyHelioG99Preset() {
        viewModelScope.launch {
            settingsRepo.applyHelioG99Preset()
            logStore.info("Config", "Applied Blackview BV9300 / Helio G99 (Mali-G57 MC2) preset.")
            _banner.value = "Applied Helio G99 / Mali-G57 MC2 tuned preset."
        }
    }

    fun logEvent(tag: String, message: String) {
        logStore.info(tag, message)
    }

    fun clearLogs() = logStore.clearSessionLogs()

    fun clearLastCrash() = logStore.clearLastCrashReport()

    fun buildDiagnosticExport(): String = logStore.buildExportDump()

    fun clearBanner() {
        _banner.value = null
    }
}
