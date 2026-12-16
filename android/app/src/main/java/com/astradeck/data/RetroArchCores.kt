package com.astradeck.data

/**
 * A curated subset of RetroArch's Android libretro builds. The file name is
 * passed to RetroArch's direct-play activity; the display name is only used by
 * Astra. RetroArch keeps installed cores in private app storage, so
 * Astra cannot verify presence and must not claim a core is installed.
 */
data class RetroArchCore(
    val file: String,
    val name: String,
    val note: String,
)

object RetroArchCoreCatalog {
    /**
     * The first core for each platform is the automatic match. Only cores
     * published by the official Android buildbot are listed here. Filenames
     * use the `_libretro_android.so` suffix RetroArch stores on Android.
     */
    private val byPlatform: Map<String, List<RetroArchCore>> = mapOf(
        "nes" to listOf(
            RetroArchCore(
                "nestopia_libretro_android.so",
                "Nestopia",
                "Hand-off verified on this device",
            ),
            RetroArchCore(
                "fceumm_libretro_android.so",
                "FCEUmm",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "quicknes_libretro_android.so",
                "QuickNES",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "mesen_libretro_android.so",
                "Mesen",
                "Install in RetroArch's Core Downloader",
            ),
        ),
        "snes" to listOf(
            RetroArchCore(
                "snes9x2010_libretro_android.so",
                "Snes9x 2010",
                "Hand-off verified on this device",
            ),
            RetroArchCore(
                "snes9x_libretro_android.so",
                "Snes9x",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "snes9x2005_libretro_android.so",
                "Snes9x 2005",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "bsnes_libretro_android.so",
                "bsnes",
                "Install in RetroArch's Core Downloader",
            ),
        ),
        "n64" to listOf(
            RetroArchCore(
                "parallel_n64_libretro_android.so",
                "ParaLLEl N64",
                "Installed on this device",
            ),
            RetroArchCore(
                "mupen64plus_next_gles3_libretro_android.so",
                "Mupen64Plus-Next GLES3",
                "Installed on this device",
            ),
            RetroArchCore(
                "mupen64plus_next_gles2_libretro_android.so",
                "Mupen64Plus-Next GLES2",
                "Installed on this device",
            ),
        ),
        "genesis" to listOf(
            RetroArchCore(
                "genesis_plus_gx_libretro_android.so",
                "Genesis Plus GX",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "picodrive_libretro_android.so",
                "PicoDrive",
                "Install in RetroArch's Core Downloader",
            ),
        ),
        "gb" to listOf(
            RetroArchCore(
                "gambatte_libretro_android.so",
                "Gambatte",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "sameboy_libretro_android.so",
                "SameBoy",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "gearboy_libretro_android.so",
                "Gearboy",
                "Install in RetroArch's Core Downloader",
            ),
        ),
        "gba" to listOf(
            RetroArchCore(
                "mgba_libretro_android.so",
                "mGBA",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "vbam_libretro_android.so",
                "VBA-M",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "gpsp_libretro_android.so",
                "gpSP",
                "Install in RetroArch's Core Downloader",
            ),
        ),
        "ps1" to listOf(
            RetroArchCore(
                "pcsx_rearmed_libretro_android.so",
                "PCSX-ReARMed",
                "Install in RetroArch's Core Downloader",
            ),
            RetroArchCore(
                "swanstation_libretro_android.so",
                "SwanStation",
                "Install in RetroArch's Core Downloader",
            ),
        ),
    )

    fun forPlatform(platformKey: String?): List<RetroArchCore> =
        byPlatform[platformKey].orEmpty()

    fun defaultFor(platformKey: String?): RetroArchCore? =
        byPlatform[platformKey]?.firstOrNull()

    fun find(file: String?): RetroArchCore? {
        if (file.isNullOrBlank()) return null
        return byPlatform.values.firstNotNullOfOrNull { cores ->
            cores.firstOrNull { it.file == file }
        }
    }
}
