package com.astradeck.data

import android.content.Context
import com.astradeck.model.DriverVariant
import com.astradeck.model.formatBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class DriverCatalogEntry(
    val id: String,
    val name: String,
    val releaseTag: String,
    val variant: DriverVariant,
    val sizeBytes: Long,
    val sha256: String?,
    val url: String,
    val vendor: String,
    val version: String,
    val experimental: Boolean,
    val notes: String,
) {
    val sizeLabel: String get() = formatBytes(sizeBytes)
}

data class RuntimeCatalogEntry(
    val id: String,
    val name: String,
    val version: String,
    val sizeBytes: Long,
    val sha256: String?,
    val url: String,
    val notes: String,
) {
    val sizeLabel: String get() = formatBytes(sizeBytes)
}

data class CatalogState(
    val drivers: List<DriverCatalogEntry> = emptyList(),
    val runtimes: List<RuntimeCatalogEntry> = emptyList(),
    val loading: Boolean = false,
    val driverError: String? = null,
    val runtimeError: String? = null,
    val updatedAtEpochMs: Long = 0L,
)

class CatalogRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshing = AtomicBoolean(false)
    private val cacheFile = File(context.filesDir, "catalog/catalog.json")

    private val _state = MutableStateFlow(loadCache())
    val state: StateFlow<CatalogState> = _state.asStateFlow()

    fun refresh() {
        if (!refreshing.compareAndSet(false, true)) return
        scope.launch {
            _state.value = _state.value.copy(loading = true, driverError = null, runtimeError = null)
            coroutineScope {
                val drivers = async { runCatching { fetchDrivers() } }
                val runtime = async { runCatching { fetchRuntime() } }
                val driverResult = drivers.await()
                val runtimeResult = runtime.await()
                val current = _state.value
                val next = current.copy(
                    drivers = driverResult.getOrNull() ?: current.drivers,
                    runtimes = runtimeResult.getOrNull() ?: current.runtimes,
                    loading = false,
                    driverError = driverResult.exceptionOrNull()?.let { friendlyError(it) },
                    runtimeError = runtimeResult.exceptionOrNull()?.let { friendlyError(it) },
                    updatedAtEpochMs = if (driverResult.isSuccess || runtimeResult.isSuccess) {
                        System.currentTimeMillis()
                    } else {
                        current.updatedAtEpochMs
                    },
                )
                _state.value = next
                writeCache(next)
            }
            refreshing.set(false)
        }
    }

    private suspend fun fetchDrivers(): List<DriverCatalogEntry> = withContext(Dispatchers.IO) {
        val releases = JSONArray(
            Http.getText(
                "https://api.github.com/repos/K11MCH1/AdrenoToolsDrivers/releases?per_page=10",
                accept = "application/vnd.github+json",
            ),
        )
        val entries = ArrayList<DriverCatalogEntry>()
        for (releaseIndex in 0 until releases.length()) {
            val release = releases.optJSONObject(releaseIndex) ?: continue
            val tag = release.optString("tag_name")
            val published = release.optString("published_at")
            val prerelease = release.optBoolean("prerelease")
            val assets = release.optJSONArray("assets") ?: continue
            for (assetIndex in 0 until assets.length()) {
                val asset = assets.optJSONObject(assetIndex) ?: continue
                val assetName = asset.optString("name")
                if (!assetName.startsWith("Turnip_") && !assetName.startsWith("turnip_")) continue
                if (!assetName.endsWith(".zip", ignoreCase = true)) continue
                val baseName = assetName.substringBeforeLast(".")
                val variant = when {
                    baseName.contains("Gmem", ignoreCase = true) -> "Gmem"
                    baseName.contains("Sysmem", ignoreCase = true) -> "Sysmem"
                    baseName.contains("a8xx", ignoreCase = true) -> "A8xx beta"
                    else -> "Default"
                }
                val displayVersion = baseName
                    .removePrefix("Turnip_")
                    .removePrefix("turnip_")
                    .replace('_', ' ')
                    .trim()
                val displayName = "Turnip $displayVersion" +
                    if (variant != "Default") " · $variant" else ""
                val digest = asset.optString("digest").removePrefix("sha256:").ifBlank { null }
                val id = "turnip-" + tag.lowercase(Locale.US) + "-" + baseName
                    .lowercase(Locale.US)
                    .replace(Regex("[^a-z0-9]+"), "-")
                    .trim('-')
                entries += DriverCatalogEntry(
                    id = id,
                    name = displayName,
                    releaseTag = tag,
                    variant = DriverVariant.NATIVE,
                    sizeBytes = asset.optLong("size", 0L),
                    sha256 = digest,
                    url = asset.optString("browser_download_url"),
                    vendor = "Mesa",
                    version = displayVersion,
                    experimental = prerelease || tag.contains("rc", ignoreCase = true),
                    notes = "Published $published. AdrenoTools-format Turnip package from " +
                        "K11MCH1/AdrenoToolsDrivers. Downloaded into Astra's private " +
                        "staging area; no emulator import path ships yet.",
                )
            }
        }
        entries
            .distinctBy { it.url }
            .sortedWith(compareByDescending<DriverCatalogEntry> { !it.experimental }.thenByDescending { it.releaseTag })
            .take(18)
    }

    private suspend fun fetchRuntime(): List<RuntimeCatalogEntry> = withContext(Dispatchers.IO) {
        val release = JSONObject(
            Http.getText(
                "https://api.github.com/repos/AndreRH/hangover/releases/latest",
                accept = "application/vnd.github+json",
            ),
        )
        val tag = release.optString("tag_name")
        val assets = release.optJSONArray("assets") ?: error("Runtime release has no assets")
        var chosen: JSONObject? = null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            if (name.endsWith("_arm64.tar") && name.contains("debian12_bookworm")) {
                chosen = asset
                break
            }
        }
        if (chosen == null) {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (name.endsWith("_arm64.tar")) {
                    chosen = asset
                    break
                }
            }
        }
        val asset = chosen ?: error("No ARM64 runtime tarball in latest Hangover release")
        val digest = asset.optString("digest").removePrefix("sha256:").ifBlank { null }
        val version = tag.removePrefix("hangover-")
        listOf(
            RuntimeCatalogEntry(
                id = "hangover-$version",
                name = "Hangover $version · Debian 12 ARM64",
                version = version,
                sizeBytes = asset.optLong("size", 0L),
                sha256 = digest,
                url = asset.optString("browser_download_url"),
                notes = "Upstream Wine ARM64 payload from Hangover. Astra downloads and " +
                    "SHA-256 verifies the tarball into private storage. Extraction and execution " +
                    "belong to the PRoot runtime engine, which is not part of this build.",
            ),
        )
    }

    private fun loadCache(): CatalogState {
        val raw = runCatching { cacheFile.readText() }.getOrNull() ?: return CatalogState()
        return runCatching {
            val root = JSONObject(raw)
            CatalogState(
                drivers = root.optJSONArray("drivers").toDrivers(),
                runtimes = root.optJSONArray("runtimes").toRuntimes(),
                updatedAtEpochMs = root.optLong("updatedAt", 0L),
            )
        }.getOrDefault(CatalogState())
    }

    private fun writeCache(state: CatalogState) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val root = JSONObject().apply {
                put("updatedAt", state.updatedAtEpochMs)
                put("drivers", JSONArray().apply {
                    state.drivers.forEach { entry ->
                        put(JSONObject().apply {
                            put("id", entry.id)
                            put("name", entry.name)
                            put("releaseTag", entry.releaseTag)
                            put("variant", entry.variant.name)
                            put("sizeBytes", entry.sizeBytes)
                            put("sha256", entry.sha256)
                            put("url", entry.url)
                            put("vendor", entry.vendor)
                            put("version", entry.version)
                            put("experimental", entry.experimental)
                            put("notes", entry.notes)
                        })
                    }
                })
                put("runtimes", JSONArray().apply {
                    state.runtimes.forEach { entry ->
                        put(JSONObject().apply {
                            put("id", entry.id)
                            put("name", entry.name)
                            put("version", entry.version)
                            put("sizeBytes", entry.sizeBytes)
                            put("sha256", entry.sha256)
                            put("url", entry.url)
                            put("notes", entry.notes)
                        })
                    }
                })
            }
            val temp = File(cacheFile.parentFile, "catalog.json.tmp")
            temp.writeText(root.toString())
            if (!temp.renameTo(cacheFile)) {
                cacheFile.writeText(root.toString())
                temp.delete()
            }
        }
    }

    private fun JSONArray?.toDrivers(): List<DriverCatalogEntry> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                val item = optJSONObject(index) ?: continue
                add(
                    DriverCatalogEntry(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        releaseTag = item.optString("releaseTag"),
                        variant = runCatching {
                            DriverVariant.valueOf(item.optString("variant"))
                        }.getOrDefault(DriverVariant.NATIVE),
                        sizeBytes = item.optLong("sizeBytes"),
                        sha256 = item.optString("sha256").ifBlank { null },
                        url = item.optString("url"),
                        vendor = item.optString("vendor"),
                        version = item.optString("version"),
                        experimental = item.optBoolean("experimental"),
                        notes = item.optString("notes"),
                    ),
                )
            }
        }
    }

    private fun JSONArray?.toRuntimes(): List<RuntimeCatalogEntry> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                val item = optJSONObject(index) ?: continue
                add(
                    RuntimeCatalogEntry(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        version = item.optString("version"),
                        sizeBytes = item.optLong("sizeBytes"),
                        sha256 = item.optString("sha256").ifBlank { null },
                        url = item.optString("url"),
                        notes = item.optString("notes"),
                    ),
                )
            }
        }
    }

    private fun friendlyError(error: Throwable): String {
        val message = error.message.orEmpty()
        return when {
            message.contains("403") -> "GitHub API rate limit reached. Cached catalog kept."
            message.contains("404") -> "Catalog source returned 404."
            message.contains("timed out", ignoreCase = true) -> "Catalog request timed out."
            message.isBlank() -> "Could not refresh catalog."
            else -> message
        }
    }
}
