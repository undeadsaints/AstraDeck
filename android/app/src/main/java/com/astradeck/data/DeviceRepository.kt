package com.astradeck.data

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import androidx.compose.ui.graphics.Color
import com.astradeck.model.ArtMotif
import com.astradeck.model.GpuInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

data class NetworkState(
    val connected: Boolean = false,
    val transport: String = "Offline",
    val validated: Boolean = false,
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
    val privateAddress: String? = null,
    val dnsServers: List<String> = emptyList(),
    val interfaceName: String? = null,
) {
    val label: String
        get() = when {
            !connected -> "Offline"
            !validated -> "$transport · no internet"
            else -> transport
        }
}

data class DeviceState(
    val manufacturer: String = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() },
    val model: String = Build.MODEL.orEmpty(),
    val soc: String = Build.SOC_MODEL.orEmpty(),
    val socManufacturer: String = Build.SOC_MANUFACTURER.orEmpty(),
    val abi: String = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
    val androidRelease: String = Build.VERSION.RELEASE.orEmpty(),
    val sdkInt: Int = Build.VERSION.SDK_INT,
    val gpu: GpuInfo = GpuInfo(
        soc = Build.SOC_MODEL.orEmpty(),
        gpu = "Detecting GPU",
        glEs = "—",
        vulkan = "—",
        driver = "—",
        status = "Checking",
        statusDetail = "Reading the active graphics driver from EGL.",
        thermal = "Unknown",
    ),
    val batteryPercent: Int = 0,
    val charging: Boolean = false,
    val batteryTempC: Float? = null,
    val thermalStatus: String = "Unknown",
    val totalRamGb: Double = 0.0,
    val availableRamGb: Double = 0.0,
    val storageTotalGb: Double = 0.0,
    val storageFreeGb: Double = 0.0,
    val network: NetworkState = NetworkState(),
    val vpnActive: Boolean = false,
    val isEmulator: Boolean = false,
) {
    val storageUsedGb: Double get() = (storageTotalGb - storageFreeGb).coerceAtLeast(0.0)
    val displayName: String
        get() = listOf(manufacturer, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Android device" }
}

class DeviceRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connectivity = context.connectivityManager()
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    private val _state = MutableStateFlow(DeviceState())
    val state: StateFlow<DeviceState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var gpuCache: GpuInfo? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = refresh()
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refresh()
        override fun onLost(network: Network) = refresh()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = refresh()
        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = refresh()
    }

    fun start() {
        scope.launch {
            gpuCache = probeGpu()
            refresh()
        }
        runCatching {
            context.registerReceiver(
                batteryReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                    addAction(Intent.ACTION_POWER_CONNECTED)
                    addAction(Intent.ACTION_POWER_DISCONNECTED)
                },
            )
        }
        runCatching { connectivity.registerDefaultNetworkCallback(networkCallback) }
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                refresh()
                delay(15_000)
            }
        }
    }

    fun refresh() {
        val batteryIntent = runCatching {
            context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
        }.getOrNull()

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val temperature = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            plugged != 0

        val memory = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memory)

        val storage = runCatching { StatFs(Environment.getDataDirectory().absolutePath) }.getOrNull()
        val totalBytes = storage?.blockCountLong?.times(storage.blockSizeLong) ?: 0L
        val freeBytes = storage?.availableBlocksLong?.times(storage.blockSizeLong) ?: 0L

        val network = readNetwork()
        val vpnActive = runCatching {
            connectivity.allNetworks.any { networkHandle ->
                connectivity.getNetworkCapabilities(networkHandle)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }.getOrDefault(false)

        val thermal = when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Nominal"
            PowerManager.THERMAL_STATUS_LIGHT -> "Light"
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
            PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
            else -> "Unknown"
        }

        val current = _state.value
        _state.value = current.copy(
            manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() },
            model = Build.MODEL.orEmpty(),
            soc = Build.SOC_MODEL.orEmpty().ifBlank { Build.HARDWARE.orEmpty() },
            socManufacturer = Build.SOC_MANUFACTURER.orEmpty(),
            abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            gpu = gpuCache ?: current.gpu,
            batteryPercent = batteryPercent,
            charging = charging,
            batteryTempC = if (temperature > 0) temperature / 10f else null,
            thermalStatus = thermal,
            totalRamGb = memory.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0),
            availableRamGb = memory.availMem.toDouble() / (1024.0 * 1024.0 * 1024.0),
            storageTotalGb = totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0),
            storageFreeGb = freeBytes.toDouble() / (1024.0 * 1024.0 * 1024.0),
            network = network,
            vpnActive = vpnActive,
            isEmulator = isProbablyEmulator(),
        )
    }

    private fun readNetwork(): NetworkState {
        val active = connectivity.activeNetwork ?: return NetworkState()
        val capabilities = connectivity.getNetworkCapabilities(active)
            ?: return NetworkState()
        val link = connectivity.getLinkProperties(active)
        val dns = link?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return NetworkState(
            connected = true,
            transport = capabilities.transportLabel(),
            validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            downstreamKbps = capabilities.linkDownstreamBandwidthKbps,
            upstreamKbps = capabilities.linkUpstreamBandwidthKbps,
            privateAddress = link?.privateIpv4(),
            dnsServers = dns,
            interfaceName = link?.interfaceName,
        )
    }

    private fun probeGpu(): GpuInfo {
        val soc = Build.SOC_MODEL.orEmpty().ifBlank { Build.HARDWARE.orEmpty() }
        var renderer = "Unknown GPU"
        var glVersion = "—"
        var eglDriver = ""
        var display: android.opengl.EGLDisplay? = null
        var surface: android.opengl.EGLSurface? = null
        var eglContext: android.opengl.EGLContext? = null
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display != EGL14.EGL_NO_DISPLAY) {
                val version = IntArray(2)
                if (EGL14.eglInitialize(display, version, 0, version, 1)) {
                    val configs = arrayOfNulls<EGLConfig>(1)
                    val configCount = IntArray(1)
                    val attribs = intArrayOf(
                        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                        EGL14.EGL_RED_SIZE, 8,
                        EGL14.EGL_GREEN_SIZE, 8,
                        EGL14.EGL_BLUE_SIZE, 8,
                        EGL14.EGL_ALPHA_SIZE, 8,
                        EGL14.EGL_NONE,
                    )
                    if (EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, configCount, 0) && configCount[0] > 0) {
                        val contextAttribs = intArrayOf(
                            EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                            EGL14.EGL_NONE,
                        )
                        eglContext = EGL14.eglCreateContext(
                            display,
                            configs[0],
                            EGL14.EGL_NO_CONTEXT,
                            contextAttribs,
                            0,
                        )
                        val surfaceAttribs = intArrayOf(
                            EGL14.EGL_WIDTH, 1,
                            EGL14.EGL_HEIGHT, 1,
                            EGL14.EGL_NONE,
                        )
                        surface = EGL14.eglCreatePbufferSurface(display, configs[0], surfaceAttribs, 0)
                        if (eglContext != EGL14.EGL_NO_CONTEXT &&
                            surface != EGL14.EGL_NO_SURFACE &&
                            EGL14.eglMakeCurrent(display, surface, surface, eglContext)
                        ) {
                            renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: renderer
                            glVersion = GLES20.glGetString(GLES20.GL_VERSION) ?: glVersion
                            eglDriver = EGL14.eglQueryString(display, EGL14.EGL_EXTENSIONS)
                                ?.contains("EGL_ANDROID_blob_cache")
                                ?.let { if (it) "Blob cache" else "" }
                                .orEmpty()
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // The device may reject pbuffer contexts. Fall back to feature flags.
        } finally {
            runCatching {
                if (display != null && display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(
                        display,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_CONTEXT,
                    )
                    if (surface != null) EGL14.eglDestroySurface(display, surface)
                    if (eglContext != null) EGL14.eglDestroyContext(display, eglContext)
                    EGL14.eglTerminate(display)
                }
            }
        }

        if (renderer == "Unknown GPU") {
            renderer = when {
                Build.HARDWARE.contains("qcom", ignoreCase = true) -> "Qualcomm Adreno"
                Build.HARDWARE.contains("exynos", ignoreCase = true) -> "Samsung Xclipse/Mali"
                Build.HARDWARE.contains("mt", ignoreCase = true) -> "ARM Mali"
                else -> Build.HARDWARE.ifBlank { "Unknown GPU" }
            }
        }

        val vulkan = readVulkanVersion()
        val adreno = renderer.contains("Adreno", ignoreCase = true) ||
            Build.HARDWARE.contains("qcom", ignoreCase = true)
        val status = if (adreno) "Supported" else "Unsupported"
        val detail = if (adreno) {
            "Adreno detected. Turnip AdrenoTools packs can be downloaded into Astra's private staging area. No emulator can import them yet; Wine container packs arrive with the runtime pipeline."
        } else {
            "Astra's current driver catalog targets Qualcomm Adreno. This device keeps its system graphics driver."
        }
        val driver = buildString {
            append(if (eglDriver.isNotBlank()) "$eglDriver · " else "")
            append(glVersion.substringBefore(" ").ifBlank { glVersion })
        }
        return GpuInfo(
            soc = soc,
            gpu = renderer,
            glEs = glVersion,
            vulkan = vulkan,
            driver = driver,
            status = status,
            statusDetail = detail,
            thermal = "Read from PowerManager",
        )
    }

    private fun readVulkanVersion(): String {
        val features = runCatching {
            context.packageManager.systemAvailableFeatures.toList()
        }.getOrDefault(emptyList())
        val versionFeature = features.firstOrNull {
            it.name == android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION
        }
        val raw = versionFeature?.version ?: 0
        if (raw <= 0) return "Not reported"
        val major = (raw shr 22) and 0x7F
        val minor = (raw shr 12) and 0x3FF
        val patch = raw and 0xFFF
        return if (major > 0) {
            if (patch > 0) "$major.$minor.$patch" else "$major.$minor"
        } else {
            "Not reported"
        }
    }

    private fun isProbablyEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase(Locale.US)
        return fingerprint.startsWith("generic") ||
            fingerprint.contains("emulator") ||
            Build.MODEL.contains("Emulator", ignoreCase = true) ||
            Build.MODEL.contains("Android SDK built for", ignoreCase = true) ||
            Build.HARDWARE.contains("goldfish") ||
            Build.HARDWARE.contains("ranchu")
    }
}

/** Deterministic palette/motif helpers shared by the real-library mapper. */
internal fun paletteFor(id: String): List<Color> {
    val palettes = listOf(
        listOf(Color(0xFF1B3A4B), Color(0xFF0B1620), Color(0xFFE9A25B)),
        listOf(Color(0xFF2A1145), Color(0xFF0B0F2A), Color(0xFFFF3D8B)),
        listOf(Color(0xFF0E2A1F), Color(0xFF06120E), Color(0xFF5BE49B)),
        listOf(Color(0xFF0E2A3A), Color(0xFF061018), Color(0xFFBFE9FF)),
        listOf(Color(0xFF231A4F), Color(0xFF0B0E24), Color(0xFF9B8CFF)),
        listOf(Color(0xFF3A1410), Color(0xFF16090A), Color(0xFFFF8A4C)),
    )
    return palettes[(id.hashCode() and Int.MAX_VALUE) % palettes.size]
}

internal fun motifFor(id: String): ArtMotif =
    ArtMotif.entries[(id.hashCode() and Int.MAX_VALUE) % ArtMotif.entries.size]
