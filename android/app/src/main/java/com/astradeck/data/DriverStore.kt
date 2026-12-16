package com.astradeck.data

import android.content.Context
import android.content.SharedPreferences
import com.astradeck.model.formatBytes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

data class InstalledDriver(
    val id: String,
    val name: String,
    val vendor: String,
    val driverVersion: String,
    val libraryName: String,
    val minApi: Int,
    val sizeBytes: Long,
    val installedAtEpochMs: Long,
    val sourceUrl: String,
    val sha256: String?,
    val directory: String,
) {
    val sizeLabel: String get() = formatBytes(sizeBytes)
}

/**
 * Owns the private driver staging area. Astra never injects a driver into
 * another process. Packs stay in app-private storage; no emulator can import
 * them until the export handoff ships.
 */
class DriverStore(
    context: Context,
    private val preferences: SharedPreferences,
) {
    private val root = File(context.filesDir, "drivers").apply { mkdirs() }

    private val _installed = MutableStateFlow(scan())
    val installed: StateFlow<List<InstalledDriver>> = _installed.asStateFlow()

    private val _activeId = MutableStateFlow(preferences.getString(KEY_ACTIVE, null))
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    private val _overrides = MutableStateFlow(readOverrides())
    val overrides: StateFlow<Map<String, String>> = _overrides.asStateFlow()

    fun installZip(
        zip: File,
        sourceId: String,
        sourceUrl: String,
        sha256: String?,
    ): InstalledDriver {
        require(zip.isFile) { "Driver package is missing" }
        val work = File(root, ".staging-${System.currentTimeMillis()}")
        work.mkdirs()
        try {
            unzip(zip, work)
            val metaFile = findMeta(work) ?: error("meta.json is missing from the driver pack")
            val packRoot = metaFile.parentFile ?: work
            val meta = JSONObject(metaFile.readText())
            val libraryName = meta.optString("libraryName").ifBlank { "vulkan.ad07xx.so" }
            require(libraryName.endsWith(".so")) { "Driver pack has no Vulkan library" }
            require(File(packRoot, libraryName).isFile) {
                "Driver library $libraryName is missing from the pack"
            }
            val name = meta.optString("name").ifBlank { "Turnip pack" }
            val id = slug(sourceId.ifBlank { name })
            val destination = File(root, id)
            if (destination.exists()) destination.deleteRecursively()
            if (!packRoot.renameTo(destination)) {
                packRoot.copyRecursively(destination, overwrite = true)
            }
            val size = destination.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            val installed = InstalledDriver(
                id = id,
                name = name,
                vendor = meta.optString("vendor").ifBlank { "Mesa" },
                driverVersion = meta.optString("driverVersion").ifBlank { "Unknown" },
                libraryName = libraryName,
                minApi = meta.optInt("minApi", 27),
                sizeBytes = size,
                installedAtEpochMs = System.currentTimeMillis(),
                sourceUrl = sourceUrl,
                sha256 = sha256,
                directory = destination.absolutePath,
            )
            File(destination, INSTALL_RECORD).writeText(
                JSONObject().apply {
                    put("id", installed.id)
                    put("name", installed.name)
                    put("vendor", installed.vendor)
                    put("driverVersion", installed.driverVersion)
                    put("libraryName", installed.libraryName)
                    put("minApi", installed.minApi)
                    put("sizeBytes", installed.sizeBytes)
                    put("installedAtEpochMs", installed.installedAtEpochMs)
                    put("sourceUrl", installed.sourceUrl)
                    put("sha256", installed.sha256)
                }.toString(),
            )
            _installed.value = scan()
            if (_activeId.value == null) setActive(id)
            return installed
        } finally {
            work.deleteRecursively()
            zip.delete()
        }
    }

    fun setActive(id: String?) {
        _activeId.value = id
        preferences.edit().putString(KEY_ACTIVE, id).apply()
    }

    fun remove(id: String): Boolean {
        val target = _installed.value.firstOrNull { it.id == id } ?: return false
        File(target.directory).deleteRecursively()
        if (_activeId.value == id) {
            setActive(_installed.value.firstOrNull { it.id != id }?.id)
        }
        if (_overrides.value.values.any { it == id }) {
            setOverrides(_overrides.value.filterValues { it != id })
        }
        _installed.value = scan()
        return true
    }

    fun setGameOverride(packageName: String, driverId: String?) {
        val next = _overrides.value.toMutableMap()
        if (driverId == null) next.remove(packageName) else next[packageName] = driverId
        setOverrides(next)
    }

    private fun setOverrides(map: Map<String, String>) {
        _overrides.value = map
        preferences.edit()
            .putString(
                KEY_OVERRIDES,
                JSONObject(map as Map<*, *>).toString(),
            )
            .apply()
    }

    private fun scan(): List<InstalledDriver> {
        val dirs = root.listFiles { file -> file.isDirectory && !file.name.startsWith(".") }
            ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val recordFile = File(dir, INSTALL_RECORD)
            if (recordFile.isFile) {
                runCatching {
                    val json = JSONObject(recordFile.readText())
                    InstalledDriver(
                        id = json.optString("id").ifBlank { dir.name },
                        name = json.optString("name").ifBlank { dir.name },
                        vendor = json.optString("vendor"),
                        driverVersion = json.optString("driverVersion"),
                        libraryName = json.optString("libraryName"),
                        minApi = json.optInt("minApi", 27),
                        sizeBytes = json.optLong("sizeBytes", dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }),
                        installedAtEpochMs = json.optLong("installedAtEpochMs"),
                        sourceUrl = json.optString("sourceUrl"),
                        sha256 = json.optString("sha256").ifBlank { null },
                        directory = dir.absolutePath,
                    )
                }.getOrNull()
            } else {
                val meta = File(dir, "meta.json")
                if (!meta.isFile) return@mapNotNull null
                runCatching {
                    val json = JSONObject(meta.readText())
                    InstalledDriver(
                        id = dir.name,
                        name = json.optString("name").ifBlank { dir.name },
                        vendor = json.optString("vendor"),
                        driverVersion = json.optString("driverVersion"),
                        libraryName = json.optString("libraryName"),
                        minApi = json.optInt("minApi", 27),
                        sizeBytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() },
                        installedAtEpochMs = dir.lastModified(),
                        sourceUrl = "",
                        sha256 = null,
                        directory = dir.absolutePath,
                    )
                }.getOrNull()
            }
        }.sortedByDescending { it.installedAtEpochMs }
    }

    private fun readOverrides(): Map<String, String> {
        val raw = preferences.getString(KEY_OVERRIDES, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { key -> put(key, json.optString(key)) }
            }
        }.getOrDefault(emptyMap())
    }

    private fun findMeta(root: File): File? {
        val direct = File(root, "meta.json")
        if (direct.isFile) return direct
        return root.listFiles()?.firstNotNullOfOrNull { child ->
            if (child.isDirectory) findMeta(child) else null
        }
    }

    private fun unzip(zip: File, destination: File) {
        ZipFile(zip).use { archive ->
            val entries = archive.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val target = File(destination, entry.name)
                val canonical = target.canonicalFile
                require(canonical.path.startsWith(destination.canonicalPath + File.separator) ||
                    canonical == destination.canonicalFile) {
                    "Driver pack contains an unsafe path"
                }
                if (entry.isDirectory) {
                    canonical.mkdirs()
                } else {
                    canonical.parentFile?.mkdirs()
                    archive.getInputStream(entry).use { input ->
                        canonical.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        }
    }

    private fun slug(value: String): String =
        value.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(80)
            .ifBlank { "driver-${System.currentTimeMillis()}" }

    companion object {
        private const val KEY_ACTIVE = "driver_active_id"
        private const val KEY_OVERRIDES = "driver_overrides"
        private const val INSTALL_RECORD = "astradeck-install.json"
    }
}
