package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "medium_evolved_settings"
)

class AppSettingsRepository(private val context: Context) {

    private object Keys {
        val LINKED_TREE_URI = stringPreferencesKey("linked_tree_uri")
        val RENDER_SCALE = intPreferencesKey("render_scale_percent")
        val DUAL_REALITY_MODE = stringPreferencesKey("dual_reality_mode")
        val GRAPHICS_BACKEND = stringPreferencesKey("graphics_backend")
        val FPS_CAP = intPreferencesKey("fps_cap")
        val TEXTURE_POOL_MB = intPreferencesKey("texture_pool_mb")
        val SHADOW_QUALITY = stringPreferencesKey("shadow_quality")
        val POST_PROCESSING = stringPreferencesKey("post_processing")
        val ASYNC_SHADER = booleanPreferencesKey("async_shader_compile")
        val FSR_UPSCALING = booleanPreferencesKey("fsr_upscaling")
        val MASTER_VOLUME = floatPreferencesKey("master_volume")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val AUDIO_BACKEND = stringPreferencesKey("audio_backend")
        val SPATIAL_DUAL_MIX = booleanPreferencesKey("spatial_dual_mix")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val JOYSTICK_SCALE = floatPreferencesKey("joystick_scale")
        val CAMERA_SENSITIVITY = floatPreferencesKey("camera_sensitivity")
        val CONTROL_OPACITY = floatPreferencesKey("control_opacity")
        val INVERT_CAMERA_Y = booleanPreferencesKey("invert_camera_y")
    }

    val settingsFlow: Flow<RuntimeSettings> = context.settingsDataStore.data.map { prefs ->
        RuntimeSettings(
            linkedTreeUri = prefs[Keys.LINKED_TREE_URI] ?: "",
            renderScalePercent = prefs[Keys.RENDER_SCALE] ?: 65,
            dualRealityMode = enumOrDefault(prefs[Keys.DUAL_REALITY_MODE], DualRealityMode.HALF_RES_SPIRIT),
            graphicsBackend = enumOrDefault(prefs[Keys.GRAPHICS_BACKEND], GraphicsBackend.VULKAN_1_3),
            fpsCap = prefs[Keys.FPS_CAP] ?: 30,
            texturePoolMb = prefs[Keys.TEXTURE_POOL_MB] ?: 1536,
            shadowQuality = enumOrDefault(prefs[Keys.SHADOW_QUALITY], QualityTier.LOW),
            postProcessing = enumOrDefault(prefs[Keys.POST_PROCESSING], QualityTier.LOW),
            asyncShaderCompile = prefs[Keys.ASYNC_SHADER] ?: true,
            fsrUpscaling = prefs[Keys.FSR_UPSCALING] ?: true,
            masterVolume = prefs[Keys.MASTER_VOLUME] ?: 0.85f,
            voiceVolume = prefs[Keys.VOICE_VOLUME] ?: 1.0f,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.75f,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.90f,
            audioBackend = enumOrDefault(prefs[Keys.AUDIO_BACKEND], AudioBackend.AAUDIO_LOW_LATENCY),
            spatialDualMix = prefs[Keys.SPATIAL_DUAL_MIX] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            joystickScale = prefs[Keys.JOYSTICK_SCALE] ?: 1.0f,
            cameraSensitivity = prefs[Keys.CAMERA_SENSITIVITY] ?: 1.15f,
            controlOpacity = prefs[Keys.CONTROL_OPACITY] ?: 0.78f,
            invertCameraY = prefs[Keys.INVERT_CAMERA_Y] ?: false
        )
    }

    suspend fun setLinkedTreeUri(uri: String) {
        context.settingsDataStore.edit { it[Keys.LINKED_TREE_URI] = uri }
    }

    suspend fun updateGraphics(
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
        context.settingsDataStore.edit { prefs ->
            renderScalePercent?.let { prefs[Keys.RENDER_SCALE] = it.coerceIn(40, 100) }
            dualRealityMode?.let { prefs[Keys.DUAL_REALITY_MODE] = it.name }
            graphicsBackend?.let { prefs[Keys.GRAPHICS_BACKEND] = it.name }
            fpsCap?.let { prefs[Keys.FPS_CAP] = it }
            texturePoolMb?.let { prefs[Keys.TEXTURE_POOL_MB] = it }
            shadowQuality?.let { prefs[Keys.SHADOW_QUALITY] = it.name }
            postProcessing?.let { prefs[Keys.POST_PROCESSING] = it.name }
            asyncShaderCompile?.let { prefs[Keys.ASYNC_SHADER] = it }
            fsrUpscaling?.let { prefs[Keys.FSR_UPSCALING] = it }
        }
    }

    suspend fun updateAudio(
        masterVolume: Float? = null,
        voiceVolume: Float? = null,
        musicVolume: Float? = null,
        sfxVolume: Float? = null,
        audioBackend: AudioBackend? = null,
        spatialDualMix: Boolean? = null
    ) {
        context.settingsDataStore.edit { prefs ->
            masterVolume?.let { prefs[Keys.MASTER_VOLUME] = it.coerceIn(0f, 1f) }
            voiceVolume?.let { prefs[Keys.VOICE_VOLUME] = it.coerceIn(0f, 1f) }
            musicVolume?.let { prefs[Keys.MUSIC_VOLUME] = it.coerceIn(0f, 1f) }
            sfxVolume?.let { prefs[Keys.SFX_VOLUME] = it.coerceIn(0f, 1f) }
            audioBackend?.let { prefs[Keys.AUDIO_BACKEND] = it.name }
            spatialDualMix?.let { prefs[Keys.SPATIAL_DUAL_MIX] = it }
        }
    }

    suspend fun updateControls(
        hapticFeedback: Boolean? = null,
        joystickScale: Float? = null,
        cameraSensitivity: Float? = null,
        controlOpacity: Float? = null,
        invertCameraY: Boolean? = null
    ) {
        context.settingsDataStore.edit { prefs ->
            hapticFeedback?.let { prefs[Keys.HAPTIC_FEEDBACK] = it }
            joystickScale?.let { prefs[Keys.JOYSTICK_SCALE] = it.coerceIn(0.75f, 1.4f) }
            cameraSensitivity?.let { prefs[Keys.CAMERA_SENSITIVITY] = it.coerceIn(0.4f, 2.5f) }
            controlOpacity?.let { prefs[Keys.CONTROL_OPACITY] = it.coerceIn(0.3f, 1.0f) }
            invertCameraY?.let { prefs[Keys.INVERT_CAMERA_Y] = it }
        }
    }

    suspend fun applyHelioG99Preset() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.RENDER_SCALE] = 60
            prefs[Keys.DUAL_REALITY_MODE] = DualRealityMode.ALTERNATING_FRAME.name
            prefs[Keys.GRAPHICS_BACKEND] = GraphicsBackend.VULKAN_1_3.name
            prefs[Keys.FPS_CAP] = 30
            prefs[Keys.TEXTURE_POOL_MB] = 1536
            prefs[Keys.SHADOW_QUALITY] = QualityTier.LOW.name
            prefs[Keys.POST_PROCESSING] = QualityTier.LOW.name
            prefs[Keys.ASYNC_SHADER] = true
            prefs[Keys.FSR_UPSCALING] = true
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
