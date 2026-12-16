package com.astradeck.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

/**
 * BIOS files used by the embedded cores. Astra never ships or downloads these:
 * they are firmware dumps that must come from hardware the player owns. The
 * repository only tracks what is present in the app-private system folder and
 * copies user-picked files into it.
 */
enum class BiosRequirement(val label: String) {
    REQUIRED("Required"),
    RECOMMENDED("Recommended"),
}

data class BiosAsset(
    val id: String,
    val system: String,
    val label: String,
    /** Accepted on-disk names. Import keeps the first matching spelling. */
    val fileNames: List<String>,
    val summary: String,
    val requirement: BiosRequirement,
)

data class BiosFileState(
    val asset: BiosAsset,
    val installedFile: File?,
) {
    val installed: Boolean get() = installedFile != null
    val bytes: Long get() = installedFile?.length() ?: 0L
}

object BiosCatalog {
    val assets: List<BiosAsset> = listOf(
        BiosAsset(
            id = "neogeo",
            system = "Arcade",
            label = "Neo Geo BIOS",
            fileNames = listOf("neogeo.zip"),
            summary = "Required by MAME for Neo Geo sets such as samsho, mslug, and kof98.",
            requirement = BiosRequirement.REQUIRED,
        ),
        BiosAsset(
            id = "naomi",
            system = "Arcade",
            label = "Naomi BIOS",
            fileNames = listOf("naomi.zip"),
            summary = "Required by MAME for Naomi board sets. Keep it beside the ROM folder.",
            requirement = BiosRequirement.REQUIRED,
        ),
        BiosAsset(
            id = "awbios",
            system = "Arcade",
            label = "Atomiswave BIOS",
            fileNames = listOf("awbios.zip"),
            summary = "Required by MAME for Atomiswave sets such as Metal Slug 6.",
            requirement = BiosRequirement.REQUIRED,
        ),
        BiosAsset(
            id = "mie",
            system = "Arcade",
            label = "Naomi MIE firmware",
            fileNames = listOf("mie.zip"),
            summary = "MIE board firmware (315-6146 MCU). MAME current needs it for some " +
                "Naomi sets; MAME 2010 does not.",
            requirement = BiosRequirement.REQUIRED,
        ),
        BiosAsset(
            id = "jvs13551",
            system = "Arcade",
            label = "Sega JVS I/O firmware",
            fileNames = listOf("jvs13551.zip"),
            summary = "JVS I/O controller firmware (sp5001 / 315-6215). MAME current reads " +
                "it for Naomi and Atomiswave; it does not replace naomi.zip.",
            requirement = BiosRequirement.REQUIRED,
        ),
        BiosAsset(
            id = "psx",
            system = "PlayStation",
            label = "PlayStation BIOS",
            fileNames = listOf(
                "scph5500.bin",
                "scph5501.bin",
                "scph5502.bin",
                "SCPH1001.BIN",
                "SCPH7001.BIN",
                "SCPH7502.BIN",
            ),
            summary = "One region dump is enough. PCSX-ReARMed runs without it but " +
                "compatibility and accuracy improve with the real BIOS.",
            requirement = BiosRequirement.RECOMMENDED,
        ),
        BiosAsset(
            id = "segacd",
            system = "Sega CD",
            label = "Sega CD BIOS",
            fileNames = listOf("bios_CD_U.bin", "bios_CD_E.bin", "bios_CD_J.bin"),
            summary = "Required for Sega CD discs. Import the BIOS that matches the disc region.",
            requirement = BiosRequirement.REQUIRED,
        ),
        BiosAsset(
            id = "gba",
            system = "Game Boy Advance",
            label = "GBA BIOS",
            fileNames = listOf("gba_bios.bin"),
            summary = "Optional. mGBA uses a built-in replacement, but some games are " +
                "more accurate with the original dump.",
            requirement = BiosRequirement.RECOMMENDED,
        ),
    )

    fun byId(id: String?): BiosAsset? = id?.let { key -> assets.firstOrNull { it.id == key } }
}

class BiosRepository(private val context: Context) {
    private val _files = MutableStateFlow(read())
    val files: StateFlow<List<BiosFileState>> = _files.asStateFlow()

    fun refresh() {
        _files.value = read()
    }

    /** Copies one picked document into the system folder under a known name. */
    fun import(uri: Uri): Result<String> = runCatching {
        val resolver = context.contentResolver
        val picked = queryDisplayName(uri)?.let { File(it).name }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: error("That file has no usable name")
        val asset = BiosCatalog.assets.firstOrNull { entry ->
            entry.fileNames.any { it.equals(picked, ignoreCase = true) }
        } ?: error(
            "$picked is not a recognized BIOS file. Import one of: " +
                BiosCatalog.assets.joinToString(", ") { it.fileNames.first() } + ".",
        )
        val targetName = asset.fileNames.first { it.equals(picked, ignoreCase = true) }
        val systemDir = systemDir(context).apply { mkdirs() }
        val target = File(systemDir, targetName)
        val input = resolver.openInputStream(uri)
            ?: error("Astra lost access to that file")
        input.use { source ->
            target.outputStream().use { output -> source.copyTo(output) }
        }
        refresh()
        "Imported ${asset.label} as $targetName"
    }

    fun remove(asset: BiosAsset): Result<Unit> = runCatching {
        val systemDir = systemDir(context)
        asset.fileNames.forEach { name ->
            systemDir.listFiles()
                ?.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?.delete()
        }
        refresh()
    }

    private fun read(): List<BiosFileState> {
        val present = systemDir(context).listFiles()
            ?.filter { it.isFile }
            ?.associateBy { it.name.lowercase(Locale.US) }
            .orEmpty()
        return BiosCatalog.assets.map { asset ->
            val match = asset.fileNames.firstNotNullOfOrNull { name ->
                present[name.lowercase(Locale.US)]
            }
            BiosFileState(asset, match)
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    companion object {
        fun systemDir(context: Context): File = File(context.filesDir, "system")
    }
}
