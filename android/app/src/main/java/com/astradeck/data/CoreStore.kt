package com.astradeck.data

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.util.Log
import com.astradeck.emulation.EmbeddedCore
import com.astradeck.emulation.EmbeddedCoreCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.util.Locale

/**
 * Registry of installed core packs. A pack is only trusted when Android
 * reports our package name, our signing certificate, and the expected
 * `lib*.so` in the pack's native library directory. The installed APK's
 * SHA-256 is pinned in app-private preferences and only re-pinned when
 * Android reports an update that still carries our signature.
 */
data class InstalledCorePack(
    val core: DownloadableCore,
    val packageName: String,
    val libraryPath: String,
    val apkPath: String,
    val apkSha256: String,
    val installedAtEpochMs: Long,
) {
    fun toEmbeddedCore(): EmbeddedCore = EmbeddedCore(
        id = core.id,
        name = core.name,
        platforms = core.platforms,
        libraryFileName = core.libraryFileName,
        license = core.license,
        sourceUrl = core.sourceUrl,
        libraryPathOverride = libraryPath,
    )
}

class CoreStore(
    private val context: Context,
    private val preferences: SharedPreferences,
) {
    private val _installed = MutableStateFlow<List<InstalledCorePack>>(emptyList())
    val installed: StateFlow<List<InstalledCorePack>> = _installed.asStateFlow()

    private val trustedCertificate: X509Certificate? by lazy {
        runCatching { CorePackBuilder.trustedCertificate(context) }
            .onFailure { Log.w(CORE_LOG, "Core-pack certificate unavailable", it) }
            .getOrNull()
    }

    init {
        refresh()
    }

    /**
     * Reconciles the registry with Android's installed packages. A changed
     * APK is adopted only when it is signed by the Astra core-pack key and
     * still contains the expected native library.
     */
    fun refresh() {
        val records = readRecords()
        var changed = false
        val result = mutableListOf<InstalledCorePack>()

        DownloadableCoreCatalog.cores.forEach { core ->
            val info = installedInfo(core.packPackage) ?: run {
                Log.i(CORE_LOG, "${core.packPackage}: package not visible")
                if (records.remove(core.id) != null) changed = true
                return@forEach
            }
            val app = info.applicationInfo ?: run {
                Log.i(CORE_LOG, "${core.packPackage}: no applicationInfo")
                if (records.remove(core.id) != null) changed = true
                return@forEach
            }
            val library = File(app.nativeLibraryDir.orEmpty(), core.libraryFileName)
            val signed = signedByUs(info)
            val libraryReady = library.isFile && library.length() > 0L
            Log.i(
                CORE_LOG,
                "${core.packPackage}: signed=$signed library=$library ready=$libraryReady " +
                    "nativeDir=${app.nativeLibraryDir}",
            )
            if (!signed || !libraryReady) {
                if (records.remove(core.id) != null) changed = true
                return@forEach
            }

            val record = records[core.id]
            val pinned = record?.optString("sha256").orEmpty()
            val pinnedUpdate = record?.optLong("lastUpdateTime", -1L) ?: -1L
            val sha = if (pinned.isNotBlank() && pinnedUpdate == info.lastUpdateTime) {
                pinned
            } else {
                runCatching { sha256(File(app.sourceDir)) }.getOrNull()
            }
            Log.i(CORE_LOG, "${core.packPackage}: sha=${sha ?: "unreadable"} source=${app.sourceDir}")
            if (sha.isNullOrBlank()) {
                if (records.remove(core.id) != null) changed = true
                return@forEach
            }

            val installedAt = record?.optLong("installedAt", 0L)
                ?.takeIf { it > 0L }
                ?: System.currentTimeMillis()
            if (record == null || pinned != sha || pinnedUpdate != info.lastUpdateTime ||
                record.optLong("installedAt", 0L) != installedAt
            ) {
                records[core.id] = JSONObject().apply {
                    put("id", core.id)
                    put("sha256", sha)
                    put("lastUpdateTime", info.lastUpdateTime)
                    put("installedAt", installedAt)
                }
                changed = true
            }
            result += InstalledCorePack(
                core = core,
                packageName = core.packPackage,
                libraryPath = library.absolutePath,
                apkPath = app.sourceDir,
                apkSha256 = sha,
                installedAtEpochMs = installedAt,
            )
        }

        if (records.size != result.size) changed = true
        _installed.value = result
        if (changed) writeRecords(records)
    }

    fun byCoreId(id: String?): InstalledCorePack? =
        id?.let { key -> _installed.value.firstOrNull { it.core.id == key } }

    /** Installed packs in catalog order, for deterministic core preference. */
    fun installedEmbeddedCores(): List<EmbeddedCore> =
        DownloadableCoreCatalog.cores.mapNotNull { core ->
            _installed.value.firstOrNull { it.core.id == core.id }?.toEmbeddedCore()
        }

    /**
     * The preferred embedded core for a platform: an installed pack first,
     * otherwise the core bundled with Astra.
     */
    fun embeddedCoreFor(platformKey: String?): EmbeddedCore? {
        if (platformKey == null) return null
        return installedEmbeddedCores().firstOrNull { platformKey in it.platforms }
            ?: EmbeddedCoreCatalog.bundledCores().firstOrNull { platformKey in it.platforms }
    }

    /**
     * Every embedded core the player may use for this platform, with installed
     * packs ahead of the bundled fallback.
     */
    fun embeddedCoreOptions(platformKey: String?): List<EmbeddedCore> {
        if (platformKey == null) return emptyList()
        val packs = installedEmbeddedCores().filter { platformKey in it.platforms }
        val bundled = EmbeddedCoreCatalog.bundledCores().filter { platformKey in it.platforms }
        return (packs + bundled).distinctBy { it.id }
    }

    /** Called when Android reports a package change for a core pack. */
    fun onPackageChanged(packageName: String) {
        if (DownloadableCoreCatalog.byPackPackage(packageName) != null) refresh()
    }

    /** Drops the registry entry. The package itself is uninstalled by Android. */
    fun forget(coreId: String) {
        _installed.value = _installed.value.filterNot { it.core.id == coreId }
        val records = readRecords()
        if (records.remove(coreId) != null) writeRecords(records)
    }

    private fun installedInfo(packageName: String): PackageInfo? = runCatching {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(
            packageName,
            PackageManager.GET_SIGNING_CERTIFICATES,
        )
    }.getOrNull()

    private fun signedByUs(info: PackageInfo): Boolean {
        val trusted = trustedCertificate ?: return false
        return runCatching {
            val signing = info.signingInfo ?: return false
            val signer = signing.apkContentsSigners.firstOrNull()
                ?: signing.signingCertificateHistory.firstOrNull()
                ?: return false
            signer.toByteArray().contentEquals(trusted.encoded)
        }.getOrDefault(false)
    }

    private fun readRecords(): MutableMap<String, JSONObject> = runCatching {
        val raw = preferences.getString(KEY_PACKS, null) ?: return mutableMapOf()
        val array = JSONArray(raw)
        val map = mutableMapOf<String, JSONObject>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id")
            if (id.isNotBlank()) map[id] = item
        }
        map
    }.getOrDefault(mutableMapOf())

    private fun writeRecords(records: Map<String, JSONObject>) {
        val array = JSONArray()
        DownloadableCoreCatalog.cores.forEach { core ->
            records[core.id]?.let { array.put(it) }
        }
        preferences.edit().putString(KEY_PACKS, array.toString()).apply()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { String.format(Locale.US, "%02x", it) }
    }

    private companion object {
        const val KEY_PACKS = "installed_core_packs"
        const val CORE_LOG = "AstraCores"
    }
}
