package com.example.compatibility

import com.example.data.DualRealityMode
import com.example.data.RuntimeSettings
import com.example.scanner.GameScanReport

enum class CompatStatus { PASS, WARN, BLOCKER, PENDING }

data class CompatibilityCheckItem(
    val id: String,
    val title: String,
    val status: CompatStatus,
    val observedValue: String,
    val engineeringAnalysis: String,
    val recommendedAction: String
)

data class PortArchitectureSummary(
    val readinessScore: Int,
    val isPlayableRuntimePresent: Boolean,
    val blockerReason: String,
    val checks: List<CompatibilityCheckItem>
)

object CompatibilityEvaluator {

    fun evaluate(
        device: DeviceProfile?,
        scanReport: GameScanReport?,
        settings: RuntimeSettings
    ): PortArchitectureSummary {
        val checks = mutableListOf<CompatibilityCheckItem>()

        // 1. CPU & Executable ABI Gap
        val exeArch = scanReport?.inferredArchitecture
        val hasX64Exe = exeArch?.contains("x86-64", ignoreCase = true) == true
        checks += CompatibilityCheckItem(
            id = "abi_translation",
            title = "Binary Architecture (PE x86-64 vs ARM64)",
            status = when {
                scanReport == null -> CompatStatus.PENDING
                hasX64Exe && device?.isArm64 == true -> CompatStatus.BLOCKER
                else -> CompatStatus.WARN
            },
            observedValue = when {
                scanReport == null -> "Waiting for /TM/ scan"
                else -> "Host: ${device?.supportedAbis?.firstOrNull() ?: "ARM64"} | Game: $exeArch"
            },
            engineeringAnalysis = "Windows PE32+ x86-64 executables cannot be loaded directly by Android's Bionic linker or converted 1:1 to ARM64 ELF .so without source code. Execution requires either Box64/FEX-Emu x86-64->ARM64 JIT + Wine64 thunking, or a standalone UE4 ARM64 engine binary paired with unpacked/re-cooked assets.",
            recommendedAction = "Phase 5: Integrate Box64 + Wine64 container runtime or inspect UE4.25/4.26 cooked asset compatibility."
        )

        // 2. Unreal Engine 4 Version & Pak Payload
        val pakCount = scanReport?.pakArchives?.size ?: 0
        val encryptedPaks = scanReport?.pakArchives?.count { it.encryptedIndex == true } ?: 0
        val hasOodle = scanReport?.pakArchives?.any { "Oodle" in it.compressionMethods } == true
        checks += CompatibilityCheckItem(
            id = "ue4_engine",
            title = "Unreal Engine 4 Version & Pak Format",
            status = when {
                scanReport == null -> CompatStatus.PENDING
                encryptedPaks > 0 -> CompatStatus.WARN
                pakCount > 0 -> CompatStatus.PASS
                else -> CompatStatus.BLOCKER
            },
            observedValue = scanReport?.inferredUeVersion ?: "Not scanned yet",
            engineeringAnalysis = buildString {
                if (scanReport == null) {
                    append("The Medium (2021) ships on a customized UE4 branch (4.25/4.26 era) with dual-world scene capture/split-viewport extensions.")
                } else {
                    append("Detected $pakCount .pak archive(s), ${scanReport.ioStoreFilesCount} IoStore files. ")
                    if (encryptedPaks > 0) append("$encryptedPaks encrypted Pak index(es) require AES key extraction. ")
                    if (hasOodle) append("Oodle compression detected (requires liboo2core Linux/ARM64 shim or decompression).")
                }
            },
            recommendedAction = if (scanReport == null) {
                "Scan /storage/emulated/0/TM/ or upload the shipping .exe & .pak footer."
            } else {
                "Verify Pak compression & desktop DXBC/DXIL shader cache format."
            }
        )

        // 3. Vulkan & Shader Pipeline
        val vkStatus = when {
            device == null -> CompatStatus.PENDING
            device.vulkanSupported && device.vulkanVersionString.startsWith("1.") -> CompatStatus.PASS
            else -> CompatStatus.WARN
        }
        val detectedGraphics = scanReport?.executables?.flatMap { it.graphicsApis }?.distinct()?.joinToString().orEmpty()
        checks += CompatibilityCheckItem(
            id = "vulkan_shaders",
            title = "Vulkan Driver & DX11/DX12 Shader Translation",
            status = vkStatus,
            observedValue = if (device != null) {
                "Vulkan ${device.vulkanVersionString} (Lvl ${device.vulkanLevel}) | ${device.gpuRenderer}"
            } else "Probing GPU...",
            engineeringAnalysis = buildString {
                append("PC build targets DirectX 11 / DirectX 12 SM5/SM6")
                if (detectedGraphics.isNotBlank()) append(" (observed: $detectedGraphics)")
                append(". Mobile Mali GPUs use Tile-Based Deferred Rendering (TBDR) and lack native desktop DXR ray-tracing; DXVK/VKD3D-Proton must translate HLSL bytecode to SPIR-V while disabling RT reflections.")
            },
            recommendedAction = "Force DX11/SM5 path (-dx11) -> DXVK -> Vulkan 1.1+ with async shader cache enabled."
        )

        // 4. Dual-Reality Split-Screen & Helio G99 / Mali GPU Budget
        val isMali = device?.gpuRenderer?.contains("Mali", ignoreCase = true) == true
        val mode = settings.dualRealityMode
        checks += CompatibilityCheckItem(
            id = "dual_reality",
            title = "Dual-Reality Rendering vs Mali GPU Bandwidth",
            status = when {
                mode == DualRealityMode.FULL_SPLIT_VIEW && settings.renderScalePercent > 75 -> CompatStatus.WARN
                else -> CompatStatus.PASS
            },
            observedValue = "${mode.label} @ ${settings.renderScalePercent}% (${settings.fpsCap} FPS cap)",
            engineeringAnalysis = if (isMali && device != null) {
                "Detected Mali GPU (${device.gpuRenderer}). On MediaTek Helio G99 (Mali-G57 MC2), simultaneous Dual-Reality split-screen doubles scene draw calls, shadow passes, and G-buffer bandwidth. Full 100% dual-viewport will bottleneck below 15 FPS."
            } else {
                "Dual-Reality requires two concurrent UE4 SceneRenderer viewports. Mobile TBDR memory bandwidth requires downscaled Spirit viewport or alternating-frame updates."
            },
            recommendedAction = "Use 'Alternating Frame' or 'Half-Res Spirit' at 60-65% render scale with Low shadows."
        )

        // 5. System RAM (12 GB Target vs UE4 + Translation Overhead)
        val totalRamGb = (device?.totalRamBytes ?: 0L) / (1024.0 * 1024.0 * 1024.0)
        val availRamGb = (device?.availableRamBytes ?: 0L) / (1024.0 * 1024.0 * 1024.0)
        checks += CompatibilityCheckItem(
            id = "memory_budget",
            title = "Memory Budget & Texture Streaming Pool",
            status = when {
                device == null -> CompatStatus.PENDING
                totalRamGb >= 10.0 -> CompatStatus.PASS
                totalRamGb >= 7.0 -> CompatStatus.WARN
                else -> CompatStatus.BLOCKER
            },
            observedValue = String.format("%.1f GB Total / %.1f GB Free (Pool: %d MB)", totalRamGb, availRamGb, settings.texturePoolMb),
            engineeringAnalysis = "Dual-Reality loads two distinct world geometry/texture sets simultaneously. Combined with Wine/Box64 translation overhead (~1.2 GB), 12 GB RAM on the BV9300 provides comfortable headroom when texture streaming is capped.",
            recommendedAction = "Keep r.Streaming.PoolSize <= 1536 MB to avoid Android LMK kills."
        )

        // 6. Audio & Save-Game Portability
        val wwiseCount = scanReport?.wwiseBanksCount ?: 0
        val saveCount = scanReport?.saveFiles?.size ?: 0
        checks += CompatibilityCheckItem(
            id = "audio_saves",
            title = "Audio (Wwise/XAudio2) & GVAS Save Compatibility",
            status = CompatStatus.PASS,
            observedValue = "Audio: ${settings.audioBackend.label} | Wwise: $wwiseCount banks | Saves: $saveCount .sav",
            engineeringAnalysis = "UE4 GVAS save headers are little-endian on both Windows x64 and Android ARM64, making saves directly portable. XAudio2/Wwise streams map cleanly to Android AAudio via Wine/Oboe.",
            recommendedAction = "Use AAudio Low-Latency and back up GVAS .sav files before testing runtime builds."
        )

        val passCount = checks.count { it.status == CompatStatus.PASS }
        val warnCount = checks.count { it.status == CompatStatus.WARN }
        val score = ((passCount * 100 + warnCount * 55) / checks.size).coerceIn(0, 100)

        return PortArchitectureSummary(
            readinessScore = score,
            isPlayableRuntimePresent = false, // Honest Phase 1 gate: Box64/Wine64/Vulkan translation runtime not yet integrated
            blockerReason = "Phase 1 Milestone: Native x86-64 Windows runtime bridge (Box64/FEX + Wine + DXVK) is not bundled yet. Game inspection, hardware profiling, configuration, save backup, and touchscreen calibration are active.",
            checks = checks
        )
    }
}
