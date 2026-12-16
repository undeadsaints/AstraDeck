package com.astradeck.data

/**
 * Cores offered from the Downloads destination.
 *
 * A downloadable core is a libretro `.so`, but Android 10+ will not let an app
 * dlopen native code from writable app storage or public storage. The only
 * supported home for downloaded native code is an installed APK's
 * `nativeLibraryDir`. Each entry therefore maps to a tiny "core pack" APK that
 * contains the `.so`; installing the pack gives Astra a read-only,
 * platform-approved path to load it from. Packs are generated and signed on
 * device, so the catalog does not depend on a file host.
 *
 * `fileName` is the official libretro Android buildbot artifact. The pack
 * library is renamed with a `lib` prefix because PackageManager only extracts
 * `lib*.so` entries from an APK.
 *
 * The base URL is the same index RetroArch's Android Online Updater uses
 * (`core_updater_buildbot_cores_url`): the arm64-v8a nightly buildbot. Core
 * filenames are stable there; their contents are rebuilt nightly, which is
 * why verification uses the ZIP entry CRC instead of a pinned SHA-256.
 */
enum class CoreDownloadGroup(val label: String) {
    ARCADE("Arcade"),
    CONSOLE("Consoles"),
}

data class DownloadableCore(
    val id: String,
    val name: String,
    val fileName: String,
    val group: CoreDownloadGroup,
    val platforms: Set<String>,
    val note: String,
    val caveat: String?,
    val approxSize: String,
    val license: String,
    val sourceUrl: String,
) {
    /** Library name inside the core pack APK. Must start with `lib`. */
    val libraryFileName: String
        get() = "lib" + fileName.removePrefix("lib")

    /**
     * Separate package so each core can be installed and removed on its own.
     * Android package segments only allow letters, digits, and underscores, so
     * ids such as `mesen-s` become `mesen_s` in the package name.
     */
    val packPackage: String
        get() = PACK_PREFIX + id.map { if (it.isLetterOrDigit() || it == '_') it else '_' }
            .joinToString("")

    val zipUrl: String
        get() = "$BUILDBOT_BASE/$fileName.zip"

    companion object {
        const val PACK_PREFIX = "com.astradeck.corepack."
        private const val BUILDBOT_BASE =
            "https://buildbot.libretro.com/nightly/android/latest/arm64-v8a"
    }
}

object DownloadableCoreCatalog {
    val cores: List<DownloadableCore> = listOf(
        DownloadableCore(
            id = "mame2010",
            name = "MAME 2010",
            fileName = "mame2010_libretro_android.so",
            group = CoreDownloadGroup.ARCADE,
            platforms = setOf("arcade", "archive"),
            note = "Astra's default arcade core. MAME 0.139 sets, including most " +
                "late-90s boards.",
            caveat = "Needs a 0.139 set. NeoGeo games also need neogeo.zip.",
            approxSize = "~17 MB",
            license = "MAME 0.139 non-commercial",
            sourceUrl = "https://github.com/libretro/mame2010-libretro",
        ),
        DownloadableCore(
            id = "mame2003_plus",
            name = "MAME 2003-Plus",
            fileName = "mame2003_plus_libretro_android.so",
            group = CoreDownloadGroup.ARCADE,
            platforms = setOf("arcade", "archive"),
            note = "MAME 0.78-era arcade sets, with selected drivers backported.",
            caveat = "Needs a matching 0.78 set. NeoGeo games also need neogeo.zip.",
            approxSize = "~10 MB",
            license = "MAME 0.78 non-commercial",
            sourceUrl = "https://github.com/libretro/mame2003-plus-libretro",
        ),
        DownloadableCore(
            id = "mamearcade",
            name = "MAME (current)",
            fileName = "mamearcade_libretro_android.so",
            group = CoreDownloadGroup.ARCADE,
            platforms = setOf("arcade", "archive"),
            note = "Current MAME. Best match for recently dumped arcade sets.",
            caveat = "Large download, and the ROM set must match current MAME.",
            approxSize = "~58 MB",
            license = "GPL-2.0-or-later",
            sourceUrl = "https://github.com/libretro/mame",
        ),
        DownloadableCore(
            id = "mesen",
            name = "Mesen",
            fileName = "mesen_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("nes"),
            note = "NES and Famicom Disk System with high-accuracy PPU timing.",
            caveat = null,
            approxSize = "~1 MB",
            license = "GPL-3.0",
            sourceUrl = "https://github.com/libretro/Mesen",
        ),
        DownloadableCore(
            id = "mesen-s",
            name = "Mesen-S",
            fileName = "mesen-s_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("snes"),
            note = "SNES with cycle-accurate CPU and PPU options.",
            caveat = null,
            approxSize = "~800 KB",
            license = "GPL-3.0",
            sourceUrl = "https://github.com/libretro/Mesen-S",
        ),
        DownloadableCore(
            id = "mgba",
            name = "mGBA",
            fileName = "mgba_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("gb", "gba"),
            note = "Game Boy, Game Boy Color, and Game Boy Advance.",
            caveat = null,
            approxSize = "~400 KB",
            license = "MPL-2.0",
            sourceUrl = "https://github.com/libretro/mgba",
        ),
        DownloadableCore(
            id = "blastem",
            name = "BlastEm",
            fileName = "blastem_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("genesis"),
            note = "Genesis and Mega Drive. GPL-licensed, so it can be bundled.",
            caveat = "Pair with GearSystem for Master System and Game Gear.",
            approxSize = "~2.4 MB",
            license = "GPL-3.0",
            sourceUrl = "https://github.com/libretro/blastem",
        ),
        DownloadableCore(
            id = "gearsystem",
            name = "GearSystem",
            fileName = "gearsystem_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("sms", "gamegear"),
            note = "Master System, Game Gear, and SG-1000.",
            caveat = null,
            approxSize = "~300 KB",
            license = "GPL-3.0",
            sourceUrl = "https://github.com/drhelius/Gearsystem",
        ),
        DownloadableCore(
            id = "mupen64plus_next",
            name = "Mupen64Plus-Next",
            fileName = "mupen64plus_next_gles3_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("n64"),
            note = "Nintendo 64 with GLideN64 rendering through Astra's GLES3 host.",
            caveat = "Needs a GLES3-capable GPU. Save data uses the usual .srm file.",
            approxSize = "~6 MB",
            license = "GPL-2.0",
            sourceUrl = "https://github.com/libretro/mupen64plus-libretro-nx",
        ),
        DownloadableCore(
            id = "pcsx_rearmed",
            name = "PCSX-ReARMed",
            fileName = "pcsx_rearmed_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("ps1"),
            note = "PlayStation 1 discs. CUE/BIN, CHD, PBP, and M3U playlists.",
            caveat = "A PlayStation BIOS dump is optional but recommended.",
            approxSize = "~500 KB",
            license = "GPL-2.0",
            sourceUrl = "https://github.com/libretro/pcsx_rearmed",
        ),
        DownloadableCore(
            id = "ppsspp",
            name = "PPSSPP",
            fileName = "ppsspp_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("psp"),
            note = "PSP ISO and CSO images with Vulkan or OpenGL rendering.",
            caveat = "Astra stages the disc inside private storage before launch.",
            approxSize = "~8 MB",
            license = "GPL-2.0-or-later",
            sourceUrl = "https://github.com/hrydgard/ppsspp",
        ),
        DownloadableCore(
            id = "gambatte",
            name = "Gambatte",
            fileName = "gambatte_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("gb"),
            note = "Game Boy and Game Boy Color. Lighter than the bundled mGBA.",
            caveat = null,
            approxSize = "~450 KB",
            license = "GPL-2.0-or-later",
            sourceUrl = "https://github.com/libretro/gambatte-libretro",
        ),
        DownloadableCore(
            id = "genesis_plus_gx",
            name = "Genesis Plus GX",
            fileName = "genesis_plus_gx_libretro_android.so",
            group = CoreDownloadGroup.CONSOLE,
            platforms = setOf("genesis", "sms", "gamegear"),
            note = "Genesis, Mega Drive, 32X, Master System, and Game Gear.",
            caveat = "Non-commercial license. Sega CD games need BIOS files.",
            approxSize = "~1.2 MB",
            license = "Genesis Plus GX non-commercial",
            sourceUrl = "https://github.com/libretro/Genesis-Plus-GX",
        ),
    )

    /**
     * Cores the one-tap installer provisions. Bundled cores are skipped at
     * runtime; MAME 2010 stays a download because its license forbids shipping
     * it in the APK.
     */
    val essentials: List<String> = listOf(
        "mesen",
        "mesen-s",
        "mgba",
        "blastem",
        "gearsystem",
        "mupen64plus_next",
        "pcsx_rearmed",
        "ppsspp",
        "mame2010",
    )

    fun byId(id: String?): DownloadableCore? =
        id?.let { key -> cores.firstOrNull { it.id == key } }

    fun byPlatform(platformKey: String?): List<DownloadableCore> =
        platformKey?.let { key -> cores.filter { key in it.platforms } }.orEmpty()

    fun byPackPackage(packageName: String?): DownloadableCore? =
        packageName?.let { pkg -> cores.firstOrNull { it.packPackage == pkg } }

    /** Arcade cores in preference order for automatic matching. */
    fun defaultForPlatform(platformKey: String?): DownloadableCore? =
        byPlatform(platformKey).firstOrNull()
}
