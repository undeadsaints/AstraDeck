package com.astradeck.model

import androidx.compose.ui.graphics.Color
import com.astradeck.emulation.EmbeddedCoreCatalog
import java.util.Locale

enum class GameSource(val label: String) {
    WINDOWS("Windows"),
    ANDROID("Android"),
    EMULATOR("Emulator"),
}

enum class GameCategory(val label: String) {
    GAME("Game"),
    APP("App"),
    EMULATOR("Emulator"),
}

enum class Compatibility(val label: String) {
    VERIFIED("Verified"),
    PLAYABLE("Playable"),
    EXPERIMENTAL("Experimental"),
}

/** Procedural art direction for a library item. No external artwork is bundled. */
enum class ArtMotif {
    PEAKS,
    CITY,
    ORBIT,
    FOREST,
    WAVES,
    EMBER,
}

data class Game(
    val id: String,
    val title: String,
    val source: GameSource,
    val developer: String,
    val releaseYear: Int,
    val playtimeMinutes: Int,
    val playSessionCount: Int = 0,
    val achievement: AchievementProgress? = null,
    val lastPlayed: String,
    val sizeGb: Double,
    val compatibility: Compatibility,
    val installed: Boolean,
    val tagline: String,
    val description: String,
    val palette: List<Color>,
    val motif: ArtMotif,
    val genre: String,
    val engine: String,
    val runtime: String,
    val driver: String,
    val network: String,
    val controls: String,
    val storage: String,
    val lastFps: Int? = null,
    val resumePercent: Int? = null,
    val packageName: String? = null,
    val versionName: String? = null,
    val category: GameCategory = GameCategory.GAME,
    val lastPlayedEpochMs: Long = 0L,
    val installPath: String? = null,
    val installedAtEpochMs: Long = 0L,
    val romUri: String? = null,
    val romFileName: String? = null,
    val emulatorPackage: String? = null,
    val emulatorName: String? = null,
    val romTreeUri: String? = null,
    val romSafPath: String? = null,
    val romPlatformKey: String? = null,
    val retroArchCore: String? = null,
    val retroArchCoreName: String? = null,
    val retroArchCoreDefault: String? = null,
    val retroArchCoreDefaultName: String? = null,
    val embeddedCoreId: String? = null,
    val embeddedCoreName: String? = null,
    val embeddedCoreDefaultId: String? = null,
    val embeddedCoreDefaultName: String? = null,
) {
    /** Stable key for launch history. ROMs are tracked by their own URI, not the emulator. */
    val launchKey: String
        get() = romUri?.let { "rom:$id" } ?: packageName.orEmpty()

    /** True when the ROM is handed to RetroArch's exported direct-play activity. */
    val usesRetroArch: Boolean
        get() = emulatorPackage?.startsWith("com.retroarch") == true

    /** True when Astra ships a libretro core that can play this ROM in-process. */
    val usesEmbeddedCore: Boolean
        get() = embeddedCore != null

    /** Selected core for this ROM, or null when an external emulator is required. */
    val embeddedCore: com.astradeck.emulation.EmbeddedCore?
        get() = if (romUri != null) {
            EmbeddedCoreCatalog.byId(embeddedCoreId)
        } else {
            null
        }

    /** True when the player picked an on-device core other than the platform match. */
    val embeddedCoreIsOverride: Boolean
        get() = embeddedCoreId != null &&
            embeddedCoreDefaultId != null &&
            embeddedCoreId != embeddedCoreDefaultId

    /** True when the player picked a core other than the platform match. */
    val retroArchCoreIsOverride: Boolean
        get() = retroArchCore != null &&
            retroArchCoreDefault != null &&
            retroArchCore != retroArchCoreDefault

    val playtimeLabel: String
        get() = when {
            playtimeMinutes > 0 && playtimeMinutes < 60 -> "$playtimeMinutes min"
            playtimeMinutes >= 60 -> String.format(Locale.US, "%.1f h", playtimeMinutes / 60f)
            lastPlayedEpochMs > 0L -> lastPlayed
            else -> "Not played"
        }

    val sessionLabel: String
        get() = when (playSessionCount) {
            0 -> ""
            1 -> "1 play"
            else -> "$playSessionCount plays"
        }

    /** Compact "time · sessions" caption used on cards. */
    val activityLabel: String
        get() = buildString {
            if (playtimeMinutes > 0) {
                append(playtimeLabel)
            } else if (lastPlayedEpochMs > 0L) {
                append(lastPlayed)
            } else {
                append("Not played")
            }
            if (sessionLabel.isNotBlank()) {
                append(" · ")
                append(sessionLabel)
            }
        }

    val shortDriver: String
        get() = driver.substringBefore(" (").substringBefore(" · ")
}

/**
 * A selectable emulation category. Categories are ordinary platform labels;
 * they never imply a bundled emulator, core, or ROM.
 */
data class RomSystemCategory(
    val key: String,
    val label: String,
    val tagline: String,
)

/**
 * Shared labels used by the Emulation category grid and the Library platform
 * filter. Keys match LibraryRepository's ROM platform matcher.
 */
object RomSystemCatalog {
    val entries: List<RomSystemCategory> = listOf(
        RomSystemCategory("nes", "NES", "8-bit foundations"),
        RomSystemCategory("snes", "SNES", "16-bit classics"),
        RomSystemCategory("n64", "Nintendo 64", "The 3D era"),
        RomSystemCategory("gb", "Game Boy", "Pocket monochrome"),
        RomSystemCategory("gba", "Game Boy Advance", "32-bit handheld"),
        RomSystemCategory("genesis", "Genesis", "Mega Drive library"),
        RomSystemCategory("sms", "Master System", "Sega 8-bit console"),
        RomSystemCategory("gamegear", "Game Gear", "Sega handheld"),
        RomSystemCategory("ps1", "PlayStation", "32-bit disc era"),
        RomSystemCategory("psp", "PSP", "Widescreen handheld"),
        RomSystemCategory("gamecube", "GameCube", "Disc-era Nintendo"),
        RomSystemCategory("wii", "Wii", "Motion-era Nintendo"),
        RomSystemCategory("gcwii", "GameCube / Wii", "RVZ disc images"),
        RomSystemCategory("3ds", "Nintendo 3DS", "Dual-screen handheld"),
        RomSystemCategory("archive", "Compressed ROM", "ZIP archives"),
    )

    private val byKey = entries.associateBy { it.key }

    fun get(key: String?): RomSystemCategory? = key?.let(byKey::get)

    fun label(key: String?): String = get(key)?.label ?: "Other system"
}

data class LaunchEvent(
    val packageName: String,
    val title: String,
    val launchedAtEpochMs: Long,
    val detail: String,
)

data class TunnelProfile(
    val id: String,
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val latencyMs: Int? = null,
    val statusText: String = "Not tested",
    val autoConnect: String = "None",
    val active: Boolean = false,
    val configText: String? = null,
    val lastCheckedAtEpochMs: Long = 0L,
) {
    val detail: String get() = "$host:$port"
}

enum class DownloadKind {
    DRIVER,
    RUNTIME,
    EMULATOR_APK,
    CORE,
}

enum class DownloadState {
    QUEUED,
    DOWNLOADING,
    VERIFYING,
    EXTRACTING,
    INSTALLING,
    PAUSED,
    COMPLETE,
    FAILED,
    ;

    val isActive: Boolean
        get() = this == QUEUED || this == DOWNLOADING || this == VERIFYING ||
            this == EXTRACTING || this == INSTALLING
}

data class DownloadTask(
    val id: String,
    val name: String,
    val detail: String,
    val kind: DownloadKind,
    val url: String,
    val sha256: String?,
    val expectedBytes: Long,
    val bytesDownloaded: Long = 0L,
    val state: DownloadState = DownloadState.QUEUED,
    val error: String? = null,
    val speedBps: Long = 0L,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val sourceId: String? = null,
    val packageName: String? = null,
    val versionName: String? = null,
    val localPath: String? = null,
) {
    val progress: Float
        get() = when {
            state == DownloadState.COMPLETE && expectedBytes <= 0L -> 1f
            expectedBytes > 0L -> (bytesDownloaded.toDouble() / expectedBytes).toFloat().coerceIn(0f, 1f)
            else -> 0f
        }

    val sizeLabel: String
        get() = if (expectedBytes > 0L) {
            "${formatBytes(bytesDownloaded)} / ${formatBytes(expectedBytes)}"
        } else {
            formatBytes(bytesDownloaded)
        }

    val speedLabel: String
        get() = if (speedBps > 0L) "${formatBytes(speedBps)}/s" else "—"

    val etaLabel: String
        get() {
            if (speedBps <= 0L || expectedBytes <= bytesDownloaded) return "—"
            val seconds = (expectedBytes - bytesDownloaded) / speedBps
            return when {
                seconds < 60 -> "${seconds}s left"
                seconds < 3600 -> "${seconds / 60}m left"
                else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m left"
            }
        }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index += 1
    }
    return if (value >= 100.0 || index == 0) {
        String.format(Locale.US, "%.0f %s", value, units[index])
    } else {
        String.format(Locale.US, "%.1f %s", value, units[index])
    }
}

enum class DriverVariant(val label: String) {
    CONTAINER("Container"),
    NATIVE("AdrenoTools"),
}

enum class DriverRole(val label: String) {
    DEFAULT("Default"),
    ROLLBACK("Rollback"),
    EMULATORS("Emulators"),
}

data class DriverPack(
    val id: String,
    val name: String,
    val variant: DriverVariant,
    val role: DriverRole? = null,
    val mesa: String,
    val vulkan: String,
    val sizeLabel: String,
    val gpuFamilies: String,
    val status: String,
    val notes: String,
    val installed: Boolean,
    val active: Boolean = false,
    val experimental: Boolean = false,
    val sourceUrl: String = "",
    val sha256: String? = null,
)

data class GpuInfo(
    val soc: String,
    val gpu: String,
    val glEs: String,
    val vulkan: String,
    val driver: String,
    val status: String,
    val statusDetail: String,
    val thermal: String,
)
