package com.example.scanner

import android.net.Uri

enum class ScanStatus {
    IDLE,
    SCANNING,
    COMPLETED,
    ERROR
}

data class PeInspectionResult(
    val fileName: String,
    val relativePath: String,
    val fileSizeBytes: Long,
    val isValidPe: Boolean,
    val peFormat: String,
    val machineArch: String,
    val subsystem: String,
    val compileTimestampUtc: String,
    val sectionCount: Int,
    val detectedUeVersion: String?,
    val detectedDllDependencies: List<String>,
    val graphicsApis: List<String>,
    val audioMiddleware: List<String>,
    val drmOrOnlineSdks: List<String>,
    val errorDetail: String? = null
)

data class PakInspectionResult(
    val fileName: String,
    val relativePath: String,
    val fileSizeBytes: Long,
    val hasValidMagic: Boolean,
    val pakVersion: Int?,
    val indexOffset: Long?,
    val indexSize: Long?,
    val encryptedIndex: Boolean?,
    val compressionMethods: List<String>,
    val note: String
)

data class SaveInspectionResult(
    val fileName: String,
    val relativePath: String,
    val uri: Uri?,
    val fileSizeBytes: Long,
    val isGvas: Boolean,
    val saveGameVersion: Int?,
    val packageUe4Version: Int?,
    val engineVersionString: String?,
    val saveClassName: String?
)

data class IniInspectionResult(
    val fileName: String,
    val relativePath: String,
    val detectedRhiHints: List<String>,
    val previewLines: List<String>
)

data class GameScanReport(
    val rootLabel: String,
    val rootUriString: String,
    val totalFilesScanned: Int,
    val totalDirectoriesScanned: Int,
    val totalSizeBytes: Long,
    val executables: List<PeInspectionResult>,
    val dllFiles: List<String>,
    val pakArchives: List<PakInspectionResult>,
    val ioStoreFilesCount: Int,
    val iniFiles: List<IniInspectionResult>,
    val saveFiles: List<SaveInspectionResult>,
    val wwiseBanksCount: Int,
    val binkVideosCount: Int,
    val inferredUeVersion: String,
    val inferredArchitecture: String,
    val inferredShippingExe: String?,
    val hasCompleteGamePayload: Boolean,
    val scanDurationMs: Long,
    val warnings: List<String>
)

data class ScanProgress(
    val filesScanned: Int = 0,
    val dirsScanned: Int = 0,
    val currentItem: String = ""
)
