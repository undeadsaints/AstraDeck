package com.astradeck.emulation

import android.content.Context
import java.io.File

/**
 * Cores bundled with Astra. They live in jniLibs so Android extracts them
 * into the app's native library directory; dlopen from that directory is
 * permitted by the platform, unlike code in writable app storage.
 *
 * Downloaded cores live in an installed core-pack APK. Android extracts those
 * into the pack's own native library directory, so [libraryPathOverride]
 * points at that read-only location. Both kinds load through the same host.
 *
 * Only GPL-compatible cores ship here. Source links are recorded in
 * docs/libretro-cores.md for the GPL distribution. The F-Droid (libre) flavor
 * omits every bundled `.so`; [bundledAvailable] keeps those entries out of
 * platform matching so the app falls back to RetroArch or a downloaded pack.
 */
data class EmbeddedCore(
    val id: String,
    val name: String,
    val platforms: Set<String>,
    val libraryFileName: String,
    val license: String,
    val sourceUrl: String,
    val libraryPathOverride: String? = null,
) {
    fun libraryPath(context: Context): File =
        libraryPathOverride?.let(::File)
            ?: File(context.applicationInfo.nativeLibraryDir, libraryFileName)

    val isDownloaded: Boolean
        get() = libraryPathOverride != null
}

object EmbeddedCoreCatalog {
    val cores: List<EmbeddedCore> = listOf(
        EmbeddedCore(
            id = "mesen",
            name = "Mesen",
            platforms = setOf("nes"),
            libraryFileName = "libmesen_libretro.so",
            license = "GPL-3.0",
            sourceUrl = "https://github.com/libretro/Mesen",
        ),
        EmbeddedCore(
            id = "mesen-s",
            name = "Mesen-S",
            platforms = setOf("snes"),
            libraryFileName = "libmesen-s_libretro.so",
            license = "GPL-3.0",
            sourceUrl = "https://github.com/libretro/Mesen-S",
        ),
        EmbeddedCore(
            id = "mgba",
            name = "mGBA",
            platforms = setOf("gb", "gba"),
            libraryFileName = "libmgba_libretro.so",
            license = "MPL-2.0",
            sourceUrl = "https://github.com/libretro/mgba",
        ),
        EmbeddedCore(
            id = "blastem",
            name = "BlastEm",
            platforms = setOf("genesis"),
            libraryFileName = "libblastem_libretro.so",
            license = "GPL-3.0",
            sourceUrl = "https://github.com/libretro/blastem",
        ),
        EmbeddedCore(
            id = "gearsystem",
            name = "GearSystem",
            platforms = setOf("sms", "gamegear"),
            libraryFileName = "libgearsystem_libretro.so",
            license = "GPL-3.0",
            sourceUrl = "https://github.com/drhelius/Gearsystem",
        ),
        EmbeddedCore(
            id = "mupen64plus_next",
            name = "Mupen64Plus-Next",
            platforms = setOf("n64"),
            libraryFileName = "libmupen64plus_next_gles3_libretro_android.so",
            license = "GPL-2.0",
            sourceUrl = "https://github.com/libretro/mupen64plus-libretro-nx",
        ),
        EmbeddedCore(
            id = "pcsx_rearmed",
            name = "PCSX-ReARMed",
            platforms = setOf("ps1"),
            libraryFileName = "libpcsx_rearmed_libretro.so",
            license = "GPL-2.0",
            sourceUrl = "https://github.com/libretro/pcsx_rearmed",
        ),
        EmbeddedCore(
            id = "ppsspp",
            name = "PPSSPP",
            platforms = setOf("psp"),
            libraryFileName = "libppsspp_libretro.so",
            license = "GPL-2.0-or-later",
            sourceUrl = "https://github.com/hrydgard/ppsspp",
        ),
    )

    /**
     * Native library directory of the installed APK, wired by AppGraph. When
     * unset (unit tests, previews), bundled entries are treated as present.
     */
    @Volatile
    private var bundledLibraryDir: File? = null

    fun setBundledLibraryDir(dir: File?) {
        bundledLibraryDir = dir
    }

    private fun bundledAvailable(core: EmbeddedCore): Boolean {
        val dir = bundledLibraryDir ?: return true
        val file = File(dir, core.libraryFileName)
        return file.isFile && file.length() > 0L
    }

    /**
     * Installed core packs, wired once at process start by AppGraph. The model
     * layer asks through this provider so every Game stays current without a
     * rescan when a pack is installed.
     */
    @Volatile
    private var downloadedProvider: (() -> List<EmbeddedCore>)? = null

    fun setDownloadedCoreProvider(provider: (() -> List<EmbeddedCore>)?) {
        downloadedProvider = provider
    }

    fun downloadedCores(): List<EmbeddedCore> = downloadedProvider?.invoke().orEmpty()

    fun forPlatform(platformKey: String?): EmbeddedCore? {
        if (platformKey == null) return null
        return downloadedCores().firstOrNull { platformKey in it.platforms }
            ?: cores.firstOrNull { bundledAvailable(it) && platformKey in it.platforms }
    }

    fun byId(id: String?): EmbeddedCore? {
        if (id == null) return null
        return downloadedCores().firstOrNull { it.id == id }
            ?: cores.firstOrNull { it.id == id }
    }

    /** Installed packs first, then the bundled fallback for the platform. */
    fun optionsForPlatform(platformKey: String?): List<EmbeddedCore> {
        if (platformKey == null) return emptyList()
        val downloaded = downloadedCores().filter { platformKey in it.platforms }
        val bundled = cores.filter { bundledAvailable(it) && platformKey in it.platforms }
        return (downloaded + bundled).distinctBy { it.id }
    }

    /** Bundled cores whose `.so` is actually present in this build. */
    fun bundledCores(): List<EmbeddedCore> = cores.filter(::bundledAvailable)

    fun isAvailable(context: Context, core: EmbeddedCore): Boolean =
        core.libraryPath(context).let { it.isFile && it.length() > 0L }
}
