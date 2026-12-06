package com.example.data

enum class DualRealityMode(val label: String, val detail: String) {
    FULL_SPLIT_VIEW(
        label = "Full Split-Screen (Dual Viewport)",
        detail = "Authentic dual-scene render targets; ~2x GPU vertex & fragment load"
    ),
    ALTERNATING_FRAME(
        label = "Alternating Frame Pass",
        detail = "Updates Material & Spirit worlds on odd/even frames to halve Mali GPU load"
    ),
    HALF_RES_SPIRIT(
        label = "Half-Res Spirit Viewport",
        detail = "Material at 100%, Spirit pass at 50% scale with bilinear/FSR composite"
    )
}

enum class GraphicsBackend(val label: String, val detail: String) {
    VULKAN_1_3("Vulkan 1.3 / 1.1", "Primary SPIR-V / DXVK-VKD3D target"),
    VULKAN_MINIMAL("Vulkan 1.1 Safe Mode", "Disables descriptor indexing & async compute"),
    OPENGLES_3_2("OpenGL ES 3.2 Fallback", "Compatibility fallback for Mali driver quirks")
}

enum class QualityTier(val label: String) {
    OFF("Off"),
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

enum class AudioBackend(val label: String, val detail: String) {
    AAUDIO_LOW_LATENCY("AAudio (Low Latency)", "Direct Android 8.1+ Oboe/AAudio output"),
    OPENSL_ES("OpenSL ES", "Legacy compatibility path for Wwise/XAudio2 bridge")
}

data class RuntimeSettings(
    val linkedTreeUri: String = "",
    val renderScalePercent: Int = 65,
    val dualRealityMode: DualRealityMode = DualRealityMode.HALF_RES_SPIRIT,
    val graphicsBackend: GraphicsBackend = GraphicsBackend.VULKAN_1_3,
    val fpsCap: Int = 30,
    val texturePoolMb: Int = 1536,
    val shadowQuality: QualityTier = QualityTier.LOW,
    val postProcessing: QualityTier = QualityTier.LOW,
    val asyncShaderCompile: Boolean = true,
    val fsrUpscaling: Boolean = true,
    val masterVolume: Float = 0.85f,
    val voiceVolume: Float = 1.0f,
    val musicVolume: Float = 0.75f,
    val sfxVolume: Float = 0.90f,
    val audioBackend: AudioBackend = AudioBackend.AAUDIO_LOW_LATENCY,
    val spatialDualMix: Boolean = true,
    val hapticFeedback: Boolean = true,
    val joystickScale: Float = 1.0f,
    val cameraSensitivity: Float = 1.15f,
    val controlOpacity: Float = 0.78f,
    val invertCameraY: Boolean = false
)
