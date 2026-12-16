package com.astradeck.data

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import com.astradeck.model.formatBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

private const val RETRO_ACTIVITY =
    "com.retroarch.browser.retroactivity.RetroActivityFuture"

sealed class EmulatorSource {
    data class GitHubLatest(val repo: String, val assetPattern: Regex) : EmulatorSource()
    data class Fdroid(val packageName: String) : EmulatorSource()
    data class Direct(val url: String, val version: String) : EmulatorSource()
}

data class EmulatorDef(
    val id: String,
    val name: String,
    val packageName: String,
    val systems: String,
    val description: String,
    val source: EmulatorSource,
    val altPackages: List<String> = emptyList(),
) {
    val packageNames: List<String> get() = listOf(packageName) + altPackages
}

data class EmulatorRelease(
    val version: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String?,
    val sourceLabel: String,
)

data class EmulatorState(
    val def: EmulatorDef,
    val installed: Boolean = false,
    val installedVersion: String? = null,
    val installedPackage: String? = null,
    val latest: EmulatorRelease? = null,
    val resolving: Boolean = false,
    val error: String? = null,
) {
    val sizeLabel: String get() = latest?.let { formatBytes(it.sizeBytes) } ?: "—"
}

object EmulatorRegistry {
    val defs: List<EmulatorDef> = listOf(
        EmulatorDef(
            id = "retroarch",
            name = "RetroArch",
            packageName = "com.retroarch.aarch64",
            altPackages = listOf("com.retroarch"),
            systems = "NES · SNES · N64 · Genesis · GB/GBA · PS1",
            description = "Multi-system frontend with its own core downloader. Astra installs the official AArch64 build and launches ROMs through Android intents.",
            source = EmulatorSource.Direct(
                url = "https://buildbot.libretro.com/stable/1.22.2/android/RetroArch_aarch64.apk",
                version = "1.22.2",
            ),
        ),
        EmulatorDef(
            id = "ppsspp",
            name = "PPSSPP",
            packageName = "org.ppsspp.ppsspp",
            systems = "PlayStation Portable",
            description = "PSP emulator from the official PPSSPP project. ISO/CSO files are opened through the document picker and handed to PPSSPP.",
            source = EmulatorSource.Direct(
                url = "https://www.ppsspp.org/files/1_20_4/ppsspp.apk",
                version = "1.20.4",
            ),
        ),
        EmulatorDef(
            id = "dolphin",
            name = "Dolphin",
            packageName = "org.dolphinemu.dolphinemu",
            systems = "GameCube · Wii",
            description = "GameCube and Wii emulator distributed by F-Droid. Astra resolves the current F-Droid build and installs it through Android's package installer.",
            source = EmulatorSource.Fdroid("org.dolphinemu.dolphinemu"),
        ),
        EmulatorDef(
            id = "azahar",
            name = "Azahar",
            packageName = "org.azahar_emu.azahar",
            systems = "Nintendo 3DS",
            description = "Active Citra successor published on GitHub. The vanilla Android APK is used so no Google Play services are required.",
            source = EmulatorSource.GitHubLatest(
                repo = "azahar-emu/azahar",
                assetPattern = Regex("azahar-android-vanilla-.*\\.apk"),
            ),
        ),
    )

    fun forPackage(packageName: String): EmulatorDef? =
        defs.firstOrNull { packageName == it.packageName || packageName in it.altPackages }
}

class EmulatorRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(EmulatorRegistry.defs.map { EmulatorState(def = it) })
    val state: StateFlow<List<EmulatorState>> = _state.asStateFlow()

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.data?.scheme == "package") refresh()
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(packageReceiver, filter)
            }
        }
        refresh()
    }

    fun refresh() {
        scope.launch {
            val installed = readInstalled()
            _state.update { current ->
                current.map { item ->
                    val info = installed[item.def.id]
                    item.copy(
                        installed = info != null,
                        installedVersion = info?.second,
                        installedPackage = info?.first,
                        resolving = true,
                        error = null,
                    )
                }
            }
            coroutineScope {
                EmulatorRegistry.defs.map { def ->
                    async {
                        val release = runCatching { resolve(def) }
                        _state.update { current ->
                            current.map { item ->
                                if (item.def.id != def.id) item
                                else item.copy(
                                    latest = release.getOrNull() ?: item.latest,
                                    resolving = false,
                                    error = release.exceptionOrNull()?.let { friendlyError(it) },
                                )
                            }
                        }
                    }
                }.forEach { it.await() }
            }
        }
    }

    private fun readInstalled(): Map<String, Pair<String, String>> {
        val pm = context.packageManager
        return EmulatorRegistry.defs.mapNotNull { def ->
            val match = def.packageNames.firstNotNullOfOrNull { packageName ->
                runCatching {
                    val info = if (Build.VERSION.SDK_INT >= 33) {
                        pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(packageName, 0)
                    }
                    packageName to (info.versionName ?: info.versionCode.toString())
                }.getOrNull()
            }
            match?.let { def.id to it }
        }.toMap()
    }

    private suspend fun resolve(def: EmulatorDef): EmulatorRelease = when (val source = def.source) {
        is EmulatorSource.Direct -> {
            val size = runCatching { Http.headContentLength(source.url) }.getOrDefault(-1L)
            EmulatorRelease(
                version = source.version,
                url = source.url,
                sizeBytes = size.coerceAtLeast(0L),
                sha256 = null,
                sourceLabel = "Official project download",
            )
        }

        is EmulatorSource.Fdroid -> {
            val json = JSONObject(
                Http.getText("https://f-droid.org/api/v1/packages/${source.packageName}"),
            )
            val versionCode = json.optInt("suggestedVersionCode", 0)
            val versionName = json.optJSONArray("packages")
                ?.optJSONObject(0)
                ?.optString("versionName")
                .orEmpty()
                .ifBlank { versionCode.toString() }
            val url = "https://f-droid.org/repo/${source.packageName}_$versionCode.apk"
            val size = runCatching { Http.headContentLength(url) }.getOrDefault(-1L)
            EmulatorRelease(
                version = versionName,
                url = url,
                sizeBytes = size.coerceAtLeast(0L),
                sha256 = null,
                sourceLabel = "F-Droid",
            )
        }

        is EmulatorSource.GitHubLatest -> {
            val json = JSONObject(
                Http.getText(
                    "https://api.github.com/repos/${source.repo}/releases/latest",
                ),
            )
            val tag = json.optString("tag_name").ifBlank { "latest" }
            val assets = json.optJSONArray("assets") ?: error("Release has no assets")
            var chosen: JSONObject? = null
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                if (source.assetPattern.matches(asset.optString("name"))) {
                    chosen = asset
                    break
                }
            }
            val asset = chosen ?: error("No matching Android APK in $tag")
            val digest = asset.optString("digest").removePrefix("sha256:").ifBlank { null }
            EmulatorRelease(
                version = tag,
                url = asset.optString("browser_download_url"),
                sizeBytes = asset.optLong("size", 0L),
                sha256 = digest,
                sourceLabel = "GitHub · ${source.repo}",
            )
        }
    }

    fun launch(item: EmulatorState, romUri: Uri? = null): String? =
        launch(item.installedPackage ?: item.def.packageName, romUri)

    fun launch(packageName: String, romUri: Uri? = null): String? =
        if (romUri == null) {
            launchMain(packageName)
        } else {
            launchRom(packageName, romUri)
        }

    /**
     * RetroArch's exported direct-play activity does not use ACTION_VIEW data.
     * It reads the ROM, libretro core, and config paths from intent extras and
     * resolves a saf:// path through its own SAF content resolver. Passing a
     * core is required; launching with content but no core leaves RetroArch on
     * a black screen. A missing core file is owned by RetroArch's setup, so a
     * failed hand-off is reported instead of being treated as a launch.
     */
    fun launchRetroArch(
        packageName: String,
        romSafPath: String,
        coreFile: String,
        documentUri: Uri? = null,
        treeUri: Uri? = null,
    ): String? {
        if (context.packageManager.getLaunchIntentForPackage(packageName) == null) {
            return "RetroArch is not installed"
        }
        treeUri?.let { uri ->
            runCatching {
                context.grantUriPermission(
                    packageName,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
                )
            }
        }
        documentUri?.let { uri ->
            runCatching {
                context.grantUriPermission(
                    packageName,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            component = ComponentName(packageName, RETRO_ACTIVITY)
            putExtra("ROM", romSafPath)
            putExtra("LIBRETRO", "/data/user/0/$packageName/cores/$coreFile")
            putExtra(
                "CONFIGFILE",
                "/storage/emulated/0/Android/data/$packageName/files/retroarch.cfg",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        Log.i("AstraLaunch", "RetroArch core hand-off: $coreFile")
        return try {
            context.startActivity(intent)
            null
        } catch (_: ActivityNotFoundException) {
            "This RetroArch build does not expose its direct-play activity"
        } catch (error: Exception) {
            error.message ?: "Could not hand the ROM to RetroArch"
        }
    }

    /**
     * Hands a scoped document URI to a specific emulator. Emulators register
     * different MIME filters, so try the extension-derived type, the provider's
     * type, and finally a wildcard before falling back to the emulator's main
     * activity. A failed hand-off never claims the ROM was loaded.
     */
    fun launchRom(packageName: String, romUri: Uri, fileName: String? = null): String? {
        if (context.packageManager.getLaunchIntentForPackage(packageName) == null) {
            return "The selected emulator is not installed"
        }
        runCatching {
            context.grantUriPermission(
                packageName,
                romUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }

        val extension = fileName
            ?.substringAfterLast('.', "")
            ?.lowercase(Locale.US)
            .orEmpty()
        val candidates = buildList {
            mimeForExtension(extension)?.let { add(it) }
            runCatching { context.contentResolver.getType(romUri) }
                .getOrNull()
                ?.takeIf { it != "application/octet-stream" }
                ?.let { add(it) }
            add("*/*")
        }.distinct()

        var lastError: String? = null
        candidates.forEach { mime ->
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(romUri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage(packageName)
            }
            try {
                context.startActivity(intent)
                return null
            } catch (_: ActivityNotFoundException) {
                // Try the next MIME type.
            } catch (error: Exception) {
                lastError = error.message
            }
        }

        val mainIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (mainIntent != null) {
            runCatching {
                mainIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(mainIntent)
            }
        }
        return lastError ?: "The emulator opened, but did not accept this ROM"
    }

    private fun launchMain(packageName: String): String? {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return "No launch intent found"
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            null
        } catch (error: Exception) {
            error.message ?: "Could not open emulator"
        }
    }

    private fun mimeForExtension(extension: String): String? = when (extension) {
        "nes", "fds", "unf", "unif" -> "application/x-nes-rom"
        "sfc", "smc", "swc", "fig", "bs" -> "application/x-snes-rom"
        "n64", "z64", "v64" -> "application/x-n64-rom"
        "md", "gen", "smd", "32x" -> "application/x-genesis-rom"
        "gb", "gbc" -> "application/x-gameboy-rom"
        "gba" -> "application/x-gba-rom"
        "cue" -> "application/x-cue"
        "m3u" -> "audio/x-mpegurl"
        "chd" -> "application/x-chd"
        "iso" -> "application/x-iso9660-image"
        "cso", "cso2" -> "application/x-ciso"
        "pbp" -> "application/x-pbp"
        "gcm", "rvz", "wbfs", "wad" -> "application/octet-stream"
        "3ds", "cci", "cxi" -> "application/x-3ds-rom"
        "cia" -> "application/x-ctr-cia"
        "3dsx" -> "application/x-3dsx"
        "zip" -> "application/zip"
        "7z" -> "application/x-7z-compressed"
        else -> null
    }

    fun uninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun canInstallPackages(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(): Intent =
        Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun friendlyError(error: Throwable): String {
        val message = error.message.orEmpty()
        return when {
            message.contains("403") -> "GitHub rate limit reached. Try again later."
            message.contains("404") -> "Release source not found."
            message.contains("timed out", ignoreCase = true) -> "Source timed out."
            else -> message.ifBlank { "Could not resolve source." }
        }
    }
}
