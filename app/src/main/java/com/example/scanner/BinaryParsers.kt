package com.example.scanner

import android.content.Context
import android.net.Uri
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object BinaryParsers {

    private val KNOWN_GRAPHICS_DLLS = listOf(
        "d3d12.dll", "d3d11.dll", "dxgi.dll", "d3dcompiler_47.dll",
        "vulkan-1.dll", "opengl32.dll", "nvapi64.dll", "amd_ags_x64.dll"
    )

    private val KNOWN_AUDIO_DLLS = listOf(
        "XAudio2_9.dll", "XAudio2_8.dll", "XAudio2_7.dll", "xaudio2_9redist.dll",
        "AkSoundEngine.dll", "AkHarmonizer.dll", "Wwise", "fmod64.dll"
    )

    private val KNOWN_MIDDLEWARE_DLLS = listOf(
        "KERNEL32.dll", "USER32.dll", "ADVAPI32.dll", "SHELL32.dll",
        "ole32.dll", "WINMM.dll", "WS2_32.dll", "bcrypt.dll", "dbghelp.dll",
        "VCRUNTIME140.dll", "VCRUNTIME140_1.dll", "MSVCP140.dll",
        "XINPUT1_3.dll", "XINPUT1_4.dll", "PhysX3_x64.dll", "PhysX3Common_x64.dll",
        "APEXFramework_x64.dll", "NvCloth_x64.dll", "oo2core_", "bink2w64.dll"
    )

    private val KNOWN_DRM_SDKS = listOf(
        "steam_api64.dll", "EOSSDK-Win64-Shipping.dll", "Galaxy64.dll",
        "amd_fidelityfx", "nvngx_dlss.dll", "sl.interposer.dll"
    )

    private val UE4_RELEASE_REGEX = Regex("""\+\+UE4\+Release-(\d+\.\d+(?:\.\d+)?)""")
    private val UE4_GENERIC_REGEX = Regex("""4\.(2[0-7])\.\d+-\d+\+\+\+UE4""")

    fun parsePeFile(
        context: Context,
        uri: Uri,
        fileName: String,
        relativePath: String,
        reportedSize: Long
    ): PeInspectionResult {
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { fis ->
                    parsePeChannel(fis.channel, fileName, relativePath, reportedSize)
                }
            } ?: invalidPe(fileName, relativePath, reportedSize, "Unable to open file descriptor.")
        }.getOrElse { err ->
            invalidPe(fileName, relativePath, reportedSize, err.message ?: "PE parse failure")
        }
    }

    fun parsePeChannel(
        channel: FileChannel,
        fileName: String,
        relativePath: String,
        reportedSize: Long
    ): PeInspectionResult {
        return runCatching {
            val fileSize = maxOf(reportedSize, channel.size())
                    val headerCap = minOf(fileSize, 64L * 1024L).toInt()
                    if (headerCap < 64) {
                        return invalidPe(fileName, relativePath, fileSize, "File smaller than 64-byte DOS header.")
                    }

                    val headerBytes = ByteArray(headerCap)
                    val headerBuf = ByteBuffer.wrap(headerBytes)
                    channel.position(0)
                    while (headerBuf.hasRemaining()) {
                        if (channel.read(headerBuf) <= 0) break
                    }

                    val le = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
                    val mz = le.getShort(0).toInt() and 0xFFFF
                    if (mz != 0x5A4D) {
                        return invalidPe(fileName, relativePath, fileSize, "Missing DOS 'MZ' signature (got 0x${mz.toString(16)}).")
                    }

                    val peOffset = le.getInt(0x3C)
                    if (peOffset < 0 || peOffset + 24 >= headerCap) {
                        return invalidPe(fileName, relativePath, fileSize, "Invalid e_lfanew PE header offset: $peOffset.")
                    }

                    val peSig = le.getInt(peOffset)
                    if (peSig != 0x00004550) {
                        return invalidPe(fileName, relativePath, fileSize, "Invalid PE signature at 0x${peOffset.toString(16)}.")
                    }

                    val coffStart = peOffset + 4
                    val machine = le.getShort(coffStart).toInt() and 0xFFFF
                    val numSections = le.getShort(coffStart + 2).toInt() and 0xFFFF
                    val timeDateStamp = le.getInt(coffStart + 4).toLong() and 0xFFFFFFFFL
                    val optHeaderSize = le.getShort(coffStart + 16).toInt() and 0xFFFF

                    val machineLabel = when (machine) {
                        0x8664 -> "x86-64 (AMD64)"
                        0x014C -> "x86 (i386)"
                        0xAA64 -> "ARM64 (AArch64)"
                        0x01C4 -> "ARMv7 Thumb-2"
                        else -> "Unknown (0x${machine.toString(16)})"
                    }

                    val optStart = coffStart + 20
                    var peFormat = "Unknown"
                    var subsystemLabel = "Unknown"
                    if (optStart + 2 <= headerCap) {
                        val optMagic = le.getShort(optStart).toInt() and 0xFFFF
                        peFormat = when (optMagic) {
                            0x020B -> "PE32+ (64-bit)"
                            0x010B -> "PE32 (32-bit)"
                            else -> "Unknown (0x${optMagic.toString(16)})"
                        }
                        if (optStart + 70 <= headerCap && optHeaderSize >= 70) {
                            val subsys = le.getShort(optStart + 68).toInt() and 0xFFFF
                            subsystemLabel = when (subsys) {
                                2 -> "Windows GUI"
                                3 -> "Windows CUI (Console)"
                                else -> "Subsystem #$subsys"
                            }
                        }
                    }

                    // Bounded ASCII scan across up to 28 MB of the binary to capture imports & UE4 version strings
                    // without blowing RAM on 12 GB devices or smaller test devices.
                    val scanLimit = minOf(fileSize, 28L * 1024L * 1024L)
                    val foundDlls = LinkedHashSet<String>()
                    val foundGraphics = LinkedHashSet<String>()
                    val foundAudio = LinkedHashSet<String>()
                    val foundDrm = LinkedHashSet<String>()
                    var detectedUeVersion: String? = null

                    scanAsciiChunks(channel, scanLimit) { textChunk ->
                        if (detectedUeVersion == null) {
                            UE4_RELEASE_REGEX.find(textChunk)?.let {
                                detectedUeVersion = "Unreal Engine ${it.groupValues[1]} (${it.value})"
                            } ?: UE4_GENERIC_REGEX.find(textChunk)?.let {
                                detectedUeVersion = "Unreal Engine 4.${it.groupValues[1]} (${it.value})"
                            }
                        }
                        KNOWN_GRAPHICS_DLLS.forEach { dll ->
                            if (textChunk.contains(dll, ignoreCase = true)) {
                                foundGraphics.add(dll)
                                foundDlls.add(dll)
                            }
                        }
                        KNOWN_AUDIO_DLLS.forEach { dll ->
                            if (textChunk.contains(dll, ignoreCase = true)) {
                                foundAudio.add(dll)
                                foundDlls.add(dll)
                            }
                        }
                        KNOWN_MIDDLEWARE_DLLS.forEach { dll ->
                            if (textChunk.contains(dll, ignoreCase = true)) {
                                foundDlls.add(dll)
                            }
                        }
                        KNOWN_DRM_SDKS.forEach { sdk ->
                            if (textChunk.contains(sdk, ignoreCase = true)) {
                                foundDrm.add(sdk)
                            }
                        }
                    }

                    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val timestampStr = if (timeDateStamp > 0L) {
                        dateFormat.format(Date(timeDateStamp * 1000L))
                    } else {
                        "Zeroed / Reproducible"
                    }

                    PeInspectionResult(
                        fileName = fileName,
                        relativePath = relativePath,
                        fileSizeBytes = fileSize,
                        isValidPe = true,
                        peFormat = peFormat,
                        machineArch = machineLabel,
                        subsystem = subsystemLabel,
                        compileTimestampUtc = timestampStr,
                        sectionCount = numSections,
                        detectedUeVersion = detectedUeVersion,
                        detectedDllDependencies = foundDlls.toList().sorted(),
                        graphicsApis = foundGraphics.toList().sorted(),
                        audioMiddleware = foundAudio.toList().sorted(),
                        drmOrOnlineSdks = foundDrm.toList().sorted()
                    )
        }.getOrElse { err ->
            invalidPe(fileName, relativePath, reportedSize, err.message ?: "PE parse failure")
        }
    }

    private fun scanAsciiChunks(channel: FileChannel, limitBytes: Long, onChunk: (String) -> Unit) {
        val chunkSize = 1024 * 1024 // 1 MB chunks
        val buffer = ByteBuffer.allocate(chunkSize)
        var pos = 0L
        channel.position(0)
        while (pos < limitBytes) {
            buffer.clear()
            val read = channel.read(buffer)
            if (read <= 0) break
            val bytes = buffer.array()
            val sb = StringBuilder(read)
            for (i in 0 until read) {
                val b = bytes[i].toInt() and 0xFF
                sb.append(if (b in 32..126) b.toChar() else ' ')
            }
            onChunk(sb.toString())
            pos += read
            // Overlap 128 bytes so boundary strings aren't split
            if (pos < limitBytes && read == chunkSize) {
                pos -= 128L
                channel.position(pos)
            }
        }
    }

    private fun invalidPe(
        fileName: String,
        relativePath: String,
        size: Long,
        reason: String
    ) = PeInspectionResult(
        fileName = fileName,
        relativePath = relativePath,
        fileSizeBytes = size,
        isValidPe = false,
        peFormat = "Invalid",
        machineArch = "Unknown",
        subsystem = "Unknown",
        compileTimestampUtc = "N/A",
        sectionCount = 0,
        detectedUeVersion = null,
        detectedDllDependencies = emptyList(),
        graphicsApis = emptyList(),
        audioMiddleware = emptyList(),
        drmOrOnlineSdks = emptyList(),
        errorDetail = reason
    )

    fun parseUePakFooter(
        context: Context,
        uri: Uri,
        fileName: String,
        relativePath: String,
        reportedSize: Long
    ): PakInspectionResult {
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { fis ->
                    parseUePakChannel(fis.channel, fileName, relativePath, reportedSize)
                }
            } ?: PakInspectionResult(
                fileName, relativePath, reportedSize, false, null, null, null, null,
                emptyList(), "Unable to open descriptor."
            )
        }.getOrElse { err ->
            PakInspectionResult(
                fileName, relativePath, reportedSize, false, null, null, null, null,
                emptyList(), "Pak footer read error: ${err.message}"
            )
        }
    }

    fun parseUePakChannel(
        channel: FileChannel,
        fileName: String,
        relativePath: String,
        reportedSize: Long
    ): PakInspectionResult {
        return runCatching {
            val fileSize = maxOf(reportedSize, channel.size())
            val tailSize = minOf(fileSize, 512L).toInt()
            if (tailSize < 44) {
                return PakInspectionResult(
                    fileName, relativePath, fileSize, false, null, null, null, null,
                    emptyList(), "File smaller than minimum 44-byte UE4 Pak footer."
                )
            }

            val tailBytes = ByteArray(tailSize)
            val buf = ByteBuffer.wrap(tailBytes)
            channel.position(fileSize - tailSize)
            while (buf.hasRemaining()) {
                if (channel.read(buf) <= 0) break
            }

            val le = ByteBuffer.wrap(tailBytes).order(ByteOrder.LITTLE_ENDIAN)
            // UE4 Pak Magic = 0x5A6F12E1 (bytes E1 12 6F 5A)
            var magicOffset = -1
            for (i in 0..(tailSize - 24)) {
                if (le.getInt(i) == 0x5A6F12E1) {
                    magicOffset = i
                    break
                }
            }

            if (magicOffset < 0) {
                return PakInspectionResult(
                    fileName, relativePath, fileSize, false, null, null, null, null,
                    emptyList(), "UE4 Pak magic 0x5A6F12E1 not found in trailing 512 bytes (may be encrypted/IoStore/non-standard)."
                )
            }

            val version = le.getInt(magicOffset + 4)
            val indexOffset = le.getLong(magicOffset + 8)
            val indexSize = le.getLong(magicOffset + 16)
            val encryptedIndex = if (version >= 4 && magicOffset >= 1) {
                tailBytes[magicOffset - 1].toInt() != 0
            } else {
                null
            }

            val tailAscii = String(
                tailBytes.map { b ->
                    val v = b.toInt() and 0xFF
                    if (v in 32..126) v.toChar() else ' '
                }.toCharArray()
            )
            val compression = buildList {
                if (tailAscii.contains("Oodle", ignoreCase = true)) add("Oodle")
                if (tailAscii.contains("Zlib", ignoreCase = true)) add("Zlib")
                if (tailAscii.contains("Zstd", ignoreCase = true)) add("Zstd")
                if (tailAscii.contains("LZ4", ignoreCase = true)) add("LZ4")
            }

            PakInspectionResult(
                fileName = fileName,
                relativePath = relativePath,
                fileSizeBytes = fileSize,
                hasValidMagic = true,
                pakVersion = version,
                indexOffset = indexOffset,
                indexSize = indexSize,
                encryptedIndex = encryptedIndex,
                compressionMethods = compression,
                note = if (encryptedIndex == true) {
                    "Encrypted Pak index detected (AES key required for extraction)."
                } else {
                    "Standard UE4 Pak footer verified."
                }
            )
        }.getOrElse { err ->
            PakInspectionResult(
                fileName, relativePath, reportedSize, false, null, null, null, null,
                emptyList(), "Pak footer read error: ${err.message}"
            )
        }
    }

    fun parseGvasSave(
        context: Context,
        uri: Uri,
        fileName: String,
        relativePath: String,
        reportedSize: Long
    ): SaveInspectionResult {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                parseGvasStream(input, uri, fileName, relativePath, reportedSize)
            } ?: SaveInspectionResult(fileName, relativePath, uri, reportedSize, false, null, null, null, null)
        }.getOrElse {
            SaveInspectionResult(fileName, relativePath, uri, reportedSize, false, null, null, null, null)
        }
    }

    fun parseGvasStream(
        input: java.io.InputStream,
        uri: Uri?,
        fileName: String,
        relativePath: String,
        reportedSize: Long
    ): SaveInspectionResult {
        return runCatching {
            val maxRead = 2048
            val bytes = ByteArray(maxRead)
            val read = input.read(bytes)
            if (read < 28) {
                return SaveInspectionResult(fileName, relativePath, uri, reportedSize, false, null, null, null, null)
            }
            val le = ByteBuffer.wrap(bytes, 0, read).order(ByteOrder.LITTLE_ENDIAN)
            // "GVAS" = 0x53415647
            val magic = le.getInt(0)
            if (magic != 0x53415647) {
                return SaveInspectionResult(fileName, relativePath, uri, reportedSize, false, null, null, null, null)
            }
            val saveVersion = le.getInt(4)
            val packageVersion = le.getInt(8)
            val major = le.getShort(12).toInt() and 0xFFFF
            val minor = le.getShort(14).toInt() and 0xFFFF
            val patch = le.getShort(16).toInt() and 0xFFFF
            val changelist = le.getInt(18).toLong() and 0xFFFFFFFFL

            var cursor = 22
            val branchName = readUeFString(le, cursor)?.also { cursor = it.second }?.first ?: ""
            var saveClass: String? = null
            if (saveVersion >= 2 && cursor + 4 <= read) {
                val customCount = le.getInt(cursor)
                cursor += 4
                if (customCount in 0..64) {
                    val skipBytes = customCount * 20
                    if (cursor + skipBytes + 4 <= read) {
                        cursor += skipBytes
                        saveClass = readUeFString(le, cursor)?.first
                    }
                }
            }
            val engineStr = "$major.$minor.$patch-$changelist ${branchName.trim()}".trim()
            SaveInspectionResult(
                fileName = fileName,
                relativePath = relativePath,
                uri = uri,
                fileSizeBytes = reportedSize,
                isGvas = true,
                saveGameVersion = saveVersion,
                packageUe4Version = packageVersion,
                engineVersionString = engineStr,
                saveClassName = saveClass
            )
        }.getOrElse {
            SaveInspectionResult(fileName, relativePath, uri, reportedSize, false, null, null, null, null)
        }
    }

    private fun readUeFString(buf: ByteBuffer, offset: Int): Pair<String, Int>? {
        if (offset + 4 > buf.limit()) return null
        val len = buf.getInt(offset)
        if (len == 0) return "" to (offset + 4)
        if (len < 0 || len > 512) return null
        val strStart = offset + 4
        if (strStart + len > buf.limit()) return null
        val raw = ByteArray(len)
        for (i in 0 until len) raw[i] = buf.get(strStart + i)
        val clean = String(raw, Charsets.UTF_8).trimEnd('\u0000')
        return clean to (strStart + len)
    }

    fun parseIniHints(
        context: Context,
        uri: Uri,
        fileName: String,
        relativePath: String
    ): IniInspectionResult {
        val lines = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                val collected = mutableListOf<String>()
                var count = 0
                while (count < 120) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty() && !trimmed.startsWith(";")) {
                        collected.add(trimmed)
                    }
                    count++
                }
                collected
            } ?: emptyList()
        }.getOrDefault(emptyList())

        val hints = mutableListOf<String>()
        lines.forEach { line ->
            when {
                line.contains("D3D12", ignoreCase = true) -> hints.add(line)
                line.contains("D3D11", ignoreCase = true) -> hints.add(line)
                line.contains("Vulkan", ignoreCase = true) -> hints.add(line)
                line.contains("DefaultGraphicsRHI", ignoreCase = true) -> hints.add(line)
                line.contains("ResolutionSize", ignoreCase = true) -> hints.add(line)
                line.contains("Dual", ignoreCase = true) -> hints.add(line)
            }
        }
        return IniInspectionResult(
            fileName = fileName,
            relativePath = relativePath,
            detectedRhiHints = hints.distinct().take(12),
            previewLines = lines.take(14)
        )
    }
}
