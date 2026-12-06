package com.example.compatibility

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class DeviceProfile(
    val manufacturerModel: String,
    val socName: String,
    val supportedAbis: List<String>,
    val isArm64: Boolean,
    val cpuCores: Int,
    val maxClusterClockMhz: Int?,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val totalStorageBytes: Long,
    val freeStorageBytes: Long,
    val androidVersionLabel: String,
    val vulkanSupported: Boolean,
    val vulkanLevel: Int,
    val vulkanVersionString: String,
    val vulkanComputeLevel: Int,
    val gpuRenderer: String,
    val gpuVendor: String,
    val glesVersion: String,
    val thermalStatusLabel: String
)

object DeviceProfiler {

    suspend fun probe(context: Context): DeviceProfile = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStorage = stat.totalBytes
        val freeStorage = stat.availableBytes

        val abis = Build.SUPPORTED_ABIS.toList()
        val isArm64 = abis.any { it.equals("arm64-v8a", ignoreCase = true) }

        val socName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
                ?: readCpuInfoHardware()
                ?: Build.HARDWARE
        } else {
            readCpuInfoHardware() ?: Build.HARDWARE
        }

        val maxFreqMhz = readMaxCpuFreqMhz()

        val pm = context.packageManager
        val features = pm.systemAvailableFeatures
        val vkLevelFeature = features.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL }
        val vkVersionFeature = features.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }
        val vkComputeFeature = features.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_COMPUTE }

        val vulkanSupported = vkVersionFeature != null || vkLevelFeature != null
        val vulkanLevel = vkLevelFeature?.version ?: -1
        val vkVersionRaw = vkVersionFeature?.version ?: 0
        val vkVersionStr = if (vkVersionRaw > 0) {
            val major = (vkVersionRaw ushr 22) and 0x7F
            val minor = (vkVersionRaw ushr 12) and 0x3FF
            val patch = vkVersionRaw and 0xFFF
            "$major.$minor.$patch"
        } else {
            "Unavailable"
        }

        val (renderer, vendor, glesVer) = probeEglGpuStrings()

        val thermalLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val powerMgr = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            when (powerMgr?.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal (No throttling)"
                PowerManager.THERMAL_STATUS_LIGHT -> "Light warmth"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate throttling"
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe thermal throttling"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical thermal state"
                else -> "Unknown"
            }
        } else {
            "API < 29"
        }

        DeviceProfile(
            manufacturerModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            socName = socName,
            supportedAbis = abis,
            isArm64 = isArm64,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            maxClusterClockMhz = maxFreqMhz,
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            totalStorageBytes = totalStorage,
            freeStorageBytes = freeStorage,
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            vulkanSupported = vulkanSupported,
            vulkanLevel = vulkanLevel,
            vulkanVersionString = vkVersionStr,
            vulkanComputeLevel = vkComputeFeature?.version ?: 0,
            gpuRenderer = renderer,
            gpuVendor = vendor,
            glesVersion = glesVer,
            thermalStatusLabel = thermalLabel
        )
    }

    private fun readCpuInfoHardware(): String? {
        return runCatching {
            File("/proc/cpuinfo").useLines { lines ->
                lines.firstOrNull { it.startsWith("Hardware", ignoreCase = true) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    private fun readMaxCpuFreqMhz(): Int? {
        return runCatching {
            var maxKhz = 0L
            for (core in 0..15) {
                val f = File("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq")
                if (!f.exists()) continue
                val khz = f.readText().trim().toLongOrNull() ?: continue
                if (khz > maxKhz) maxKhz = khz
            }
            if (maxKhz > 0L) (maxKhz / 1000L).toInt() else null
        }.getOrNull()
    }

    private fun probeEglGpuStrings(): Triple<String, String, String> {
        return runCatching {
            val dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (dpy == EGL14.EGL_NO_DISPLAY) return Triple("No EGL Display", "Unknown", "Unknown")
            val version = IntArray(2)
            if (!EGL14.eglInitialize(dpy, version, 0, version, 1)) {
                return Triple("EGL Init Failed", "Unknown", "Unknown")
            }

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            EGL14.eglChooseConfig(dpy, configAttribs, 0, configs, 0, 1, numConfigs, 0)
            val cfg = configs.firstOrNull() ?: run {
                EGL14.eglTerminate(dpy)
                return Triple("No EGL Config", "Unknown", "Unknown")
            }

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            val ctx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            val surfAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            val surf = EGL14.eglCreatePbufferSurface(dpy, cfg, surfAttribs, 0)

            var renderer = "Unknown"
            var vendor = "Unknown"
            var glVersion = "Unknown"
            if (EGL14.eglMakeCurrent(dpy, surf, surf, ctx)) {
                renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "Unknown"
                vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Unknown"
                glVersion = GLES20.glGetString(GLES20.GL_VERSION) ?: "Unknown"
                EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            }

            EGL14.eglDestroySurface(dpy, surf)
            EGL14.eglDestroyContext(dpy, ctx)
            EGL14.eglTerminate(dpy)
            Triple(renderer, vendor, glVersion)
        }.getOrElse {
            Triple("Probe Error: ${it.message}", "Unknown", "Unknown")
        }
    }
}
