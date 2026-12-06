package com.example.scanner

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.diagnostics.DiagnosticLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class GameDirectoryScanner(
    private val context: Context,
    private val logStore: DiagnosticLogStore
) {

    suspend fun scanSafTree(
        treeUri: Uri,
        onProgress: (ScanProgress) -> Unit
    ): GameScanReport = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootLabel = rootDocId.substringAfter(':').ifBlank { rootDocId }
        logStore.info("Scanner", "Starting SAF directory scan at tree: $rootLabel")

        val executables = mutableListOf<PeInspectionResult>()
        val dllFiles = mutableListOf<String>()
        val pakArchives = mutableListOf<PakInspectionResult>()
        val iniFiles = mutableListOf<IniInspectionResult>()
        val saveFiles = mutableListOf<SaveInspectionResult>()
        val warnings = mutableListOf<String>()

        var ioStoreCount = 0
        var wwiseCount = 0
        var binkCount = 0
        var totalFiles = 0
        var totalDirs = 0
        var totalBytes = 0L

        val queue = ArrayDeque<Pair<String, String>>() // (documentId, relativePath)
        queue.add(rootDocId to "")

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        // Cap deep recursive directory crawl to avoid stalling if user picks root /storage/emulated/0/
        val maxEntriesToTraverse = 8000

        while (queue.isNotEmpty() && totalFiles + totalDirs < maxEntriesToTraverse) {
            val (parentDocId, relDir) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)

            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)

                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(idCol) ?: continue
                        val name = cursor.getString(nameCol) ?: continue
                        val mime = cursor.getString(mimeCol) ?: ""
                        val size = if (!cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                        val relPath = if (relDir.isEmpty()) name else "$relDir/$name"

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            totalDirs++
                            // Skip unrelated Android OS directories if user accidentally selected storage root
                            if (relDir.isEmpty() && name in setOf("Android", "DCIM", "Pictures", "Music", "Alarms")) {
                                continue
                            }
                            queue.add(docId to relPath)
                        } else {
                            totalFiles++
                            totalBytes += size
                            val lower = name.lowercase()
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                            when {
                                lower.endsWith(".exe") -> {
                                    onProgress(ScanProgress(totalFiles, totalDirs, "Parsing PE: $name"))
                                    executables.add(BinaryParsers.parsePeFile(context, docUri, name, relPath, size))
                                }
                                lower.endsWith(".dll") -> {
                                    dllFiles.add(relPath)
                                }
                                lower.endsWith(".pak") -> {
                                    onProgress(ScanProgress(totalFiles, totalDirs, "Reading Pak footer: $name"))
                                    pakArchives.add(BinaryParsers.parseUePakFooter(context, docUri, name, relPath, size))
                                }
                                lower.endsWith(".utoc") || lower.endsWith(".ucas") -> {
                                    ioStoreCount++
                                }
                                lower.endsWith(".ini") && iniFiles.size < 25 -> {
                                    iniFiles.add(BinaryParsers.parseIniHints(context, docUri, name, relPath))
                                }
                                lower.endsWith(".sav") -> {
                                    onProgress(ScanProgress(totalFiles, totalDirs, "Inspecting Save: $name"))
                                    saveFiles.add(BinaryParsers.parseGvasSave(context, docUri, name, relPath, size))
                                }
                                lower.endsWith(".bnk") || lower.endsWith(".wem") -> {
                                    wwiseCount++
                                }
                                lower.endsWith(".bik") || lower.endsWith(".bk2") -> {
                                    binkCount++
                                }
                            }

                            if (totalFiles % 25 == 0) {
                                onProgress(ScanProgress(totalFiles, totalDirs, relPath))
                            }
                        }
                    }
                }
            }.onFailure { err ->
                warnings.add("Failed querying '$relDir': ${err.message}")
            }
        }

        if (totalFiles + totalDirs >= maxEntriesToTraverse) {
            warnings.add("Traversal stopped at $maxEntriesToTraverse entries; ensure you selected the /TM/ game root rather than internal storage root.")
        }

        val shippingExe = executables.firstOrNull {
            it.fileName.contains("Shipping", ignoreCase = true) ||
                it.fileName.contains("Medium", ignoreCase = true)
        } ?: executables.maxByOrNull { it.fileSizeBytes }

        val inferredUe = shippingExe?.detectedUeVersion
            ?: saveFiles.firstNotNullOfOrNull { it.engineVersionString }?.let { "Unreal Engine $it (from GVAS save)" }
            ?: pakArchives.firstOrNull { it.pakVersion != null }?.let { "UE4 Pak v${it.pakVersion} (Version string not in header slice)" }
            ?: "Not detected (missing shipping .exe or .sav)"

        val inferredArch = shippingExe?.let { "${it.machineArch} / ${it.peFormat}" } ?: "No PE executable found"
        val hasPayload = executables.isNotEmpty() && pakArchives.isNotEmpty()

        if (executables.isEmpty()) {
            warnings.add("No Windows .exe binary detected in selected folder.")
        }
        if (pakArchives.isEmpty()) {
            warnings.add("No Unreal Engine .pak archives detected under Content/Paks.")
        }

        val duration = System.currentTimeMillis() - startMs
        logStore.info(
            "Scanner",
            "Scan finished in ${duration}ms: $totalFiles files, ${executables.size} EXEs, ${pakArchives.size} Paks, ${saveFiles.size} Saves."
        )

        GameScanReport(
            rootLabel = rootLabel,
            rootUriString = treeUri.toString(),
            totalFilesScanned = totalFiles,
            totalDirectoriesScanned = totalDirs,
            totalSizeBytes = totalBytes,
            executables = executables.sortedByDescending { it.fileSizeBytes },
            dllFiles = dllFiles.sorted(),
            pakArchives = pakArchives.sortedByDescending { it.fileSizeBytes },
            ioStoreFilesCount = ioStoreCount,
            iniFiles = iniFiles,
            saveFiles = saveFiles,
            wwiseBanksCount = wwiseCount,
            binkVideosCount = binkCount,
            inferredUeVersion = inferredUe,
            inferredArchitecture = inferredArch,
            inferredShippingExe = shippingExe?.relativePath,
            hasCompleteGamePayload = hasPayload,
            scanDurationMs = duration,
            warnings = warnings
        )
    }

    suspend fun inspectSingleFile(uri: Uri, displayName: String, sizeBytes: Long): GameScanReport =
        withContext(Dispatchers.IO) {
            val startMs = System.currentTimeMillis()
            val lower = displayName.lowercase()
            val executables = mutableListOf<PeInspectionResult>()
            val pakArchives = mutableListOf<PakInspectionResult>()
            val iniFiles = mutableListOf<IniInspectionResult>()
            val saveFiles = mutableListOf<SaveInspectionResult>()
            val warnings = mutableListOf<String>()

            when {
                lower.endsWith(".exe") || lower.endsWith(".dll") -> {
                    executables.add(BinaryParsers.parsePeFile(context, uri, displayName, displayName, sizeBytes))
                }
                lower.endsWith(".pak") -> {
                    pakArchives.add(BinaryParsers.parseUePakFooter(context, uri, displayName, displayName, sizeBytes))
                }
                lower.endsWith(".sav") -> {
                    saveFiles.add(BinaryParsers.parseGvasSave(context, uri, displayName, displayName, sizeBytes))
                }
                lower.endsWith(".ini") -> {
                    iniFiles.add(BinaryParsers.parseIniHints(context, uri, displayName, displayName))
                }
                else -> {
                    warnings.add("Unsupported single-file extension for deep inspection: $displayName. Supported: .exe, .dll, .pak, .sav, .ini")
                }
            }

            val exe = executables.firstOrNull()
            val sav = saveFiles.firstOrNull()
            val pak = pakArchives.firstOrNull()

            val inferredUe = exe?.detectedUeVersion
                ?: sav?.engineVersionString?.let { "Unreal Engine $it (GVAS)" }
                ?: pak?.pakVersion?.let { "UE4 Pak v$it" }
                ?: "Single-file mode ($displayName)"

            val inferredArch = exe?.let { "${it.machineArch} / ${it.peFormat}" } ?: "N/A (not a PE binary)"
            logStore.info("Scanner", "Single-file inspection completed: $displayName")

            GameScanReport(
                rootLabel = "Single File: $displayName",
                rootUriString = uri.toString(),
                totalFilesScanned = 1,
                totalDirectoriesScanned = 0,
                totalSizeBytes = sizeBytes,
                executables = executables,
                dllFiles = emptyList(),
                pakArchives = pakArchives,
                ioStoreFilesCount = 0,
                iniFiles = iniFiles,
                saveFiles = saveFiles,
                wwiseBanksCount = 0,
                binkVideosCount = 0,
                inferredUeVersion = inferredUe,
                inferredArchitecture = inferredArch,
                inferredShippingExe = exe?.fileName,
                hasCompleteGamePayload = false,
                scanDurationMs = System.currentTimeMillis() - startMs,
                warnings = warnings
            )
        }

    suspend fun backupSaveFileToSandbox(save: SaveInspectionResult): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val backupDir = File(context.filesDir, "save_backups").apply { mkdirs() }
            val safeName = save.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = File(backupDir, safeName)
            val sourceUri = save.uri ?: error("Save file does not have a readable SAF URI.")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to read source save URI.")
            logStore.info("Saves", "Backed up ${save.fileName} (${target.length()} bytes) to app sandbox.")
            target
        }
    }

    fun listSandboxBackups(): List<File> {
        val backupDir = File(context.filesDir, "save_backups")
        return backupDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }
}
