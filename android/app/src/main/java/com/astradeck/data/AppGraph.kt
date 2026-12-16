package com.astradeck.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.astradeck.emulation.EmbeddedCoreCatalog
import com.astradeck.model.DownloadKind
import com.astradeck.model.DownloadTask
import java.io.File

/**
 * Process-wide composition root. Application-scoped so downloads and package
 * receiver callbacks outlive individual screens.
 */
class AppGraph private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("astradeck_data", Context.MODE_PRIVATE)

    val device = DeviceRepository(appContext)
    val controllers = ControllerRepository(appContext)
    val emulators = EmulatorRepository(appContext)
    val playStats = PlayStatsRepository(appContext, preferences)
    val achievements = RetroAchievementsRepository(appContext, preferences)
    val sessions = PlaySessionRepository(appContext, preferences) { gameId, durationMs ->
        if (gameId != null) playStats.record(gameId, durationMs)
        achievements.refresh()
    }
    val library = LibraryRepository(
        appContext,
        preferences,
        emulators,
        sessions,
        playStats,
        achievements,
    )
    val boxArt = BoxArtRepository(appContext, preferences)
    val catalog = CatalogRepository(appContext)
    val drivers = DriverStore(appContext, preferences)
    val cores = CoreStore(appContext, preferences)
    val downloads = DownloadRepository(appContext, preferences, drivers, cores) {
        library.refresh()
    }
    val bios = BiosRepository(appContext)
    val arcadeFinder = ArcadeBiosFinder(appContext, library)
    val network = NetworkRepository(appContext, preferences)
    val themePacks = ThemePackRepository(
        appContext,
        appContext.getSharedPreferences("astradeck_ui", Context.MODE_PRIVATE),
    )
    val pegasusThemes = PegasusThemeImporter(appContext)

    init {
        EmbeddedCoreCatalog.setDownloadedCoreProvider { cores.installedEmbeddedCores() }
        EmbeddedCoreCatalog.setBundledLibraryDir(File(appContext.applicationInfo.nativeLibraryDir))
    }

    @Volatile
    private var started = false

    fun start() {
        if (started) return
        started = true
        device.start()
        cores.refresh()
        bios.refresh()
        library.refresh()
        downloads.start()
        downloads.ensureService()
        catalog.refresh()
        emulators.refresh()
        achievements.start()
    }

    fun emulatorDownload(item: EmulatorState): DownloadTask? {
        val release = item.latest ?: return null
        if (item.installed && item.installedVersion == release.version) return null
        val fileName = "emulator-${item.def.id}-${release.version}.apk"
        return DownloadTask(
            id = "emulator-${item.def.id}-${release.version}",
            name = "${item.def.name} ${release.version}",
            detail = "${release.sourceLabel} · Android package",
            kind = DownloadKind.EMULATOR_APK,
            url = release.url,
            sha256 = release.sha256,
            expectedBytes = release.sizeBytes,
            sourceId = item.def.id,
            packageName = item.def.packageName,
            versionName = release.version,
            localPath = File(appContext.filesDir, "downloads/$fileName").absolutePath,
        )
    }

    fun driverDownload(entry: DriverCatalogEntry): DownloadTask = DownloadTask(
        id = "driver-${entry.id}",
        name = entry.name,
        detail = "${entry.vendor} · Turnip ${entry.version}",
        kind = DownloadKind.DRIVER,
        url = entry.url,
        sha256 = entry.sha256,
        expectedBytes = entry.sizeBytes,
        sourceId = entry.id,
    )

    fun runtimeDownload(entry: RuntimeCatalogEntry): DownloadTask = DownloadTask(
        id = "runtime-${entry.id}",
        name = entry.name,
        detail = "${entry.version} · ARM64 payload · staged only",
        kind = DownloadKind.RUNTIME,
        url = entry.url,
        sha256 = entry.sha256,
        expectedBytes = entry.sizeBytes,
        sourceId = entry.id,
    )

    fun coreDownload(core: DownloadableCore): DownloadTask = DownloadTask(
        id = "core-${core.id}-${System.currentTimeMillis()}",
        name = "${core.name} core",
        detail = "libretro core · ${core.license} · installs as a signed core pack",
        kind = DownloadKind.CORE,
        url = core.zipUrl,
        sha256 = null,
        expectedBytes = 0L,
        sourceId = core.id,
        packageName = core.packPackage,
    )

    fun removeCore(core: DownloadableCore) {
        runCatching {
            appContext.startActivity(
                Intent(Intent.ACTION_DELETE)
                    .setData(Uri.parse("package:${core.packPackage}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    companion object {
        @Volatile
        private var instance: AppGraph? = null

        fun get(context: Context): AppGraph =
            instance ?: synchronized(this) {
                instance ?: AppGraph(context).also { instance = it }
            }
    }
}
