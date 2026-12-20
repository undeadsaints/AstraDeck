package com.astradeck.emulation

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.astradeck.data.BiosRepository
import java.io.Closeable
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/** Libretro joypad button ids. */
object RetroPad {
    const val B = 0
    const val Y = 1
    const val SELECT = 2
    const val START = 3
    const val UP = 4
    const val DOWN = 5
    const val LEFT = 6
    const val RIGHT = 7
    const val A = 8
    const val X = 9
    const val L = 10
    const val R = 11
    const val L2 = 12
    const val R2 = 13
    const val L3 = 14
    const val R3 = 15
}

/**
 * Owns one loaded core and one ROM. All core calls stay on the activity's
 * render thread except audio (AAudio) and the short save-on-pause path.
 */
class EmbeddedSession(
    context: Context,
    val core: EmbeddedCore,
    val gameId: String,
    val title: String,
    romUri: String,
    private val romTreeUri: String? = null,
    private val stickDeadzone: Float = ControllerMappingStore.DEFAULT_STICK_DEADZONE,
) : Closeable {

    var error: String? = null
        private set

    private val appContext = context.applicationContext
    private var handle: Long = 0L
    private var romFile: ParcelFileDescriptor? = null
    private val stagedFiles = ArrayList<File>()
    private val extraRomFiles = ArrayList<ParcelFileDescriptor>()
    private var closed = false
    private val buttons = AtomicInteger(0)

    @Volatile
    private var axisX = 0f

    @Volatile
    private var axisY = 0f

    @Volatile
    private var axisRX = 0f

    @Volatile
    private var axisRY = 0f

    val fps: Float
        get() = if (handle == 0L) 60f else NativeCore.fps(handle)

    init {
        error = open(context, romUri)
    }

    private fun open(context: Context, romUri: String): String? {
        val coreFile = core.libraryPath(context)
        if (!coreFile.isFile || coreFile.length() == 0L) {
            return "${core.name} is missing from this build"
        }

        val systemDir = BiosRepository.systemDir(context).apply { mkdirs() }
        val saveDir = File(context.filesDir, "saves").apply { mkdirs() }
        val saveName = gameId.replace(Regex("[^A-Za-z0-9._-]"), "_").take(96)
        val savePath = File(saveDir, "$saveName.srm")

        handle = NativeCore.create(systemDir.absolutePath, saveDir.absolutePath)
        if (handle == 0L) return "Could not create the core session"

        NativeCore.loadCore(handle, coreFile.absolutePath)?.let { message ->
            NativeCore.destroy(handle)
            handle = 0L
            return message
        }

        // BlastEm exposes its controller ports as core options. Both default to
        // a 6-button pad in current builds, but older packs can ship a 3-button
        // default. Setting the option explicitly keeps Genesis C/Z reachable
        // on the shoulder buttons. Unknown options are ignored by the host.
        if (core.id == "blastem") {
            NativeCore.setCoreVariable(handle, "blastem_io_1", "gamepad6.1")
            NativeCore.setCoreVariable(handle, "blastem_io_2", "gamepad6.2")
        }

        val (path, descriptor) = try {
            resolveRom(context, romUri, saveName)
        } catch (error: Exception) {
            extraRomFiles.forEach { runCatching { it.close() } }
            extraRomFiles.clear()
            NativeCore.destroy(handle)
            handle = 0L
            return error.message ?: "Could not open that ROM"
        }
        romFile = descriptor

        NativeCore.loadGame(handle, path, savePath.absolutePath)?.let { message ->
            descriptor?.close()
            romFile = null
            discardStagedRom()
            NativeCore.destroy(handle)
            handle = 0L
            return if (core.id.startsWith("mame")) {
                "$message\n\nMAME sets are tied to a core version (MAME 2010 expects " +
                    "0.139 sets). Clone sets also need their parent ZIP beside them."
            } else {
                message
            }
        }
        // PCSX starts with a digital pad unless the port is switched to its
        // DualShock device. Only then does it query the right stick and expose
        // L2/R2/L3/R3 to the emulated PlayStation controller.
        if (core.id == "pcsx_rearmed") {
            NativeCore.setControllerPortDevice(handle, RETRO_DEVICE_PSE_DUALSHOCK)
        }
        return null
    }

    private fun resolveRom(
        context: Context,
        romUri: String,
        saveName: String,
    ): Pair<String, ParcelFileDescriptor?> {
        val uri = Uri.parse(romUri)
        return when {
            uri.scheme == ContentResolver.SCHEME_CONTENT -> {
                val displayName = queryDisplayName(context, uri)
                val baseName = File(displayName ?: uri.lastPathSegment ?: "rom.bin").name
                val extension = baseName.substringAfterLast('.', "").lowercase(Locale.US)
                if (extension == "cue" || extension == "m3u") {
                    // The core resolves each cue FILE entry on its own, so a
                    // lone fd for the playlist cannot reach sibling tracks.
                    val directory = File(context.cacheDir, "roms/$saveName").apply { mkdirs() }
                    directory.listFiles()?.forEach { it.delete() }
                    stagedFiles.clear()
                    return stageDiscPlaylist(context, uri, baseName, directory) to null
                }
                if (baseName.endsWith(".zip", ignoreCase = true) ||
                    baseName.endsWith(".7z", ignoreCase = true)
                ) {
                    // MAME identifies a set by the archive filename, so an
                    // anonymous /proc/self/fd path is not enough. Stage the
                    // archive under its real name and hand the core that path.
                    val safeName = baseName
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        .ifBlank { "rom.zip" }
                    val directory = File(context.cacheDir, "roms/$saveName").apply { mkdirs() }
                    directory.listFiles()?.forEach { it.delete() }
                    stagedFiles.clear()
                    val target = stageArchive(context, uri, directory, safeName)
                    stagedFiles += target
                    if (core.id.startsWith("mame")) {
                        stageParents(context, uri, baseName, directory)
                        stageBiosArchives(context, uri, directory)
                    }
                    target.absolutePath to null
                } else {
                    // Most cores can read an inherited descriptor, but several
                    // (Mupen64Plus-Next in particular) probe the filename and
                    // size before opening it. Stage a named copy so those cores
                    // see a normal file with the original extension.
                    val safeName = baseName
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        .ifBlank { "rom.bin" }
                    val directory = File(context.cacheDir, "roms/$saveName").apply { mkdirs() }
                    directory.listFiles()?.forEach { it.delete() }
                    stagedFiles.clear()
                    val target = stageArchive(context, uri, directory, safeName)
                    stagedFiles += target
                    target.absolutePath to null
                }
            }
            uri.scheme == ContentResolver.SCHEME_FILE -> {
                val path = uri.path ?: error("That file URI has no path")
                path to null
            }
            else -> romUri to null
        }
    }

    private fun stageArchive(
        context: Context,
        uri: Uri,
        directory: File,
        name: String,
    ): File {
        val target = File(directory, name)
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Astra lost access to that ROM")
        input.use { source ->
            target.outputStream().use { output -> source.copyTo(output) }
        }
        return target
    }

    /**
     * PCSX-ReARMed opens every FILE entry in a cue sheet, so an anonymous fd
     * for the .cue is not enough. Rewrite the cue (or m3u) into the cache with
     * each track pointing at a live /proc/self/fd path. The tracks stay in the
     * user's folder; only the tiny playlist copies touch app storage.
     */
    private fun stageDiscPlaylist(
        context: Context,
        playlistUri: Uri,
        baseName: String,
        directory: File,
    ): String {
        val siblings = siblingDocuments(context, playlistUri)
        val openedTracks = HashMap<String, String>()

        fun trackPath(name: String): String {
            val uri = siblings[name.lowercase(Locale.US)]
                ?: error("$name is not in the same folder as $baseName")
            return openedTracks.getOrPut(uri.toString()) {
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: error("Astra lost access to $name")
                extraRomFiles += descriptor
                "/proc/self/fd/${descriptor.fd}"
            }
        }

        fun rewriteCue(cueUri: Uri): String {
            val text = readPlaylist(context, cueUri)
            return buildString {
                text.lineSequence().forEach { raw ->
                    val match = CUE_FILE_LINE.matchEntire(raw)
                    if (match == null) {
                        appendLine(raw)
                    } else {
                        val name = match.groupValues[1]
                            .ifBlank { match.groupValues[2] }
                        appendLine(
                            "FILE \"${trackPath(name)}\" ${match.groupValues[3]}",
                        )
                    }
                }
            }
        }

        val extension = baseName.substringAfterLast('.', "").lowercase(Locale.US)
        val staged = File(directory, safePlaylistName(baseName))
        if (extension == "cue") {
            staged.writeText(rewriteCue(playlistUri))
            stagedFiles += staged
            return staged.absolutePath
        }

        val rewritten = buildString {
            readPlaylist(context, playlistUri).lineSequence().forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) {
                    appendLine(raw)
                    return@forEach
                }
                val name = line.removeSurrounding("\"")
                when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
                    "cue" -> {
                        val cueUri = siblings[name.lowercase(Locale.US)]
                            ?: error("$name is not in the same folder as $baseName")
                        val cueFile = File(directory, safePlaylistName(name))
                        cueFile.writeText(rewriteCue(cueUri))
                        stagedFiles += cueFile
                        appendLine(cueFile.absolutePath)
                    }
                    "bin", "img" -> appendLine(trackPath(name))
                    else -> error("Unsupported disc playlist entry: $name")
                }
            }
        }
        staged.writeText(rewritten)
        stagedFiles += staged
        return staged.absolutePath
    }

    private fun readPlaylist(context: Context, uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Astra lost access to that disc playlist")
        return bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
    }

    private fun safePlaylistName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "disc.cue" }

    /** Every document in the same SAF folder, keyed by lowercase filename. */
    private fun siblingDocuments(context: Context, documentUri: Uri): Map<String, Uri> {
        val treeUri = romTreeUri
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: return emptyMap()
        val parentId = runCatching {
            DocumentsContract.getDocumentId(documentUri)
        }.getOrNull()?.substringBeforeLast('/', missingDelimiterValue = "")
        if (parentId.isNullOrBlank()) return emptyMap()
        val siblings = HashMap<String, Uri>()
        runCatching {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                parentId,
            )
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ),
                null,
                null,
                null,
            )?.use { rows ->
                while (rows.moveToNext()) {
                    val id = rows.getString(0) ?: continue
                    val name = rows.getString(1) ?: continue
                    siblings[name.lowercase(Locale.US)] =
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                }
            }
        }
        return siblings
    }

    /**
     * MAME split sets keep most of their data in a parent archive and look for
     * it beside the clone. Stage any sibling archive whose name is a prefix of
     * the selected set (mvscu -> mvsc) so the core finds both files.
     */
    private fun stageParents(
        context: Context,
        documentUri: Uri,
        baseName: String,
        directory: File,
    ) {
        val treeUri = romTreeUri
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: return
        val documentId = runCatching {
            DocumentsContract.getDocumentId(documentUri)
        }.getOrNull() ?: return
        val parentId = documentId.substringBeforeLast('/', missingDelimiterValue = "")
        if (parentId.isBlank()) return
        val stem = baseName.substringBeforeLast('.', missingDelimiterValue = "")
        if (stem.isBlank()) return

        data class Candidate(val uri: Uri, val name: String, val size: Long)

        val candidates = ArrayList<Candidate>()
        runCatching {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_SIZE,
                ),
                null,
                null,
                null,
            )?.use { rows ->
                while (rows.moveToNext()) {
                    val id = rows.getString(0) ?: continue
                    val name = rows.getString(1) ?: continue
                    if (!name.endsWith(".zip", ignoreCase = true) &&
                        !name.endsWith(".7z", ignoreCase = true)
                    ) {
                        continue
                    }
                    if (name == baseName) continue
                    val siblingStem = name.substringBeforeLast('.', missingDelimiterValue = "")
                    if (siblingStem.length >= stem.length) continue
                    if (!stem.startsWith(siblingStem, ignoreCase = true)) continue
                    candidates += Candidate(
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, id),
                        name,
                        if (rows.isNull(2)) 0L else rows.getLong(2),
                    )
                }
            }
        }

        var budget = MAX_PARENT_BYTES
        for (candidate in candidates.sortedByDescending { it.name.length }.take(MAX_PARENT_SETS)) {
            if (candidate.size > budget) continue
            val safeName = candidate.name.replace(Regex("[\\\\/]"), "_")
            if (safeName.isBlank()) continue
            if (File(directory, safeName).exists()) continue
            val staged = runCatching {
                stageArchive(context, candidate.uri, directory, safeName)
            }.getOrNull() ?: continue
            stagedFiles += staged
            budget -= if (candidate.size > 0L) candidate.size else staged.length()
        }
    }

    /**
     * MAME looks for BIOS archives beside the set. Prefer a copy sitting in the
     * same ROM folder, then fall back to one imported through Downloads. This
     * keeps Neo Geo, Naomi, and Atomiswave sets working whether the player
     * dropped the BIOS next to the ROMs or staged it through the BIOS tab.
     */
    private fun stageBiosArchives(
        context: Context,
        documentUri: Uri,
        directory: File,
    ) {
        val treeUri = romTreeUri
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val siblings = HashMap<String, Uri>()
        if (treeUri != null) {
            val parentId = runCatching {
                DocumentsContract.getDocumentId(documentUri)
            }.getOrNull()?.substringBeforeLast('/', missingDelimiterValue = "")
            if (!parentId.isNullOrBlank()) {
                runCatching {
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                        treeUri,
                        parentId,
                    )
                    context.contentResolver.query(
                        childrenUri,
                        arrayOf(
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        ),
                        null,
                        null,
                        null,
                    )?.use { rows ->
                        while (rows.moveToNext()) {
                            val id = rows.getString(0) ?: continue
                            val name = rows.getString(1) ?: continue
                            if (!name.endsWith(".zip", ignoreCase = true)) continue
                            siblings[name.lowercase(Locale.US)] =
                                DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                        }
                    }
                }
            }
        }

        val systemDir = BiosRepository.systemDir(context)
        MAME_BIOS_ARCHIVES.forEach { name ->
            val target = File(directory, name)
            if (target.exists()) return@forEach
            val siblingUri = siblings[name.lowercase(Locale.US)]
            val copied = runCatching {
                if (siblingUri != null) {
                    stageArchive(context, siblingUri, directory, name)
                } else {
                    val source = systemDir.listFiles()
                        ?.firstOrNull {
                            it.name.equals(name, ignoreCase = true) && it.isFile
                        }
                        ?: return@forEach
                    source.inputStream().use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                stagedFiles += target
            }.isSuccess
            if (!copied && target.exists()) target.delete()
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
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

    private fun discardStagedRom() {
        stagedFiles.forEach { it.delete() }
        stagedFiles.clear()
    }

    fun press(button: Int, down: Boolean) {
        while (true) {
            val current = buttons.get()
            val bit = 1 shl button
            val next = if (down) current or bit else current and bit.inv()
            if (buttons.compareAndSet(current, next)) return
        }
    }

    fun setStick(x: Float, y: Float) {
        axisX = x.coerceIn(-1f, 1f)
        axisY = y.coerceIn(-1f, 1f)
    }

    fun setRightStick(x: Float, y: Float) {
        axisRX = x.coerceIn(-1f, 1f)
        axisRY = y.coerceIn(-1f, 1f)
    }

    /** Drops every held direction and button, e.g. when the pause menu opens. */
    fun releaseAll() {
        buttons.set(0)
        axisX = 0f
        axisY = 0f
        axisRX = 0f
        axisRY = 0f
    }

    /** Called once per frame before [render]. */
    fun pushInput() {
        if (handle == 0L) return
        val threshold = stickDeadzone.coerceIn(0.2f, 0.7f)
        var mask = buttons.get()
        if (axisX < -threshold) mask = mask or (1 shl RetroPad.LEFT)
        if (axisX > threshold) mask = mask or (1 shl RetroPad.RIGHT)
        if (axisY < -threshold) mask = mask or (1 shl RetroPad.UP)
        if (axisY > threshold) mask = mask or (1 shl RetroPad.DOWN)
        NativeCore.setInput(
            handle,
            mask,
            (axisX * 32767f).roundToInt(),
            (axisY * 32767f).roundToInt(),
            (axisRX * 32767f).roundToInt(),
            (axisRY * 32767f).roundToInt(),
        )
    }

    @Synchronized
    fun render(destination: ByteBuffer): Int =
        if (handle == 0L) 0 else NativeCore.renderFrame(handle, destination)

    fun pauseAudio() {
        if (handle != 0L) NativeCore.setPaused(handle, true)
    }

    fun resumeAudio() {
        if (handle != 0L) NativeCore.setPaused(handle, false)
    }

    fun reset() {
        if (handle != 0L) NativeCore.reset(handle)
    }

    @Synchronized
    fun save() {
        if (handle != 0L) NativeCore.saveRam(handle)
    }

    /**
     * Serializes the running core into app-private state storage. The render
     * loop calls [render] under the same monitor, so a state write never races
     * a frame. Slot 0 is the automatic resume point; 1-4 are manual slots.
     */
    @Synchronized
    fun saveState(slot: Int = SaveStateStore.AUTO_SLOT): Boolean {
        if (handle == 0L || closed) return false
        val file = SaveStateStore.slotFile(appContext, gameId, slot)
        val ok = NativeCore.saveState(handle, file.absolutePath)
        if (ok) {
            SaveStateStore.record(appContext, gameId, slot, core.id, title)
        } else {
            file.delete()
        }
        return ok
    }

    @Synchronized
    fun loadState(slot: Int = SaveStateStore.AUTO_SLOT): Boolean {
        if (handle == 0L || closed) return false
        val file = SaveStateStore.slotFile(appContext, gameId, slot)
        if (!file.isFile || file.length() <= 0L) return false
        val savedCore = SaveStateStore.coreId(appContext, gameId, slot)
        if (savedCore != null && savedCore != core.id) return false
        return NativeCore.loadState(handle, file.absolutePath)
    }

    fun hasState(slot: Int = SaveStateStore.AUTO_SLOT): Boolean =
        SaveStateStore.hasSlot(appContext, gameId, slot)

    /**
     * Restores the automatic resume point after a fresh core load. A state
     * recorded for a different core is left alone; a corrupt state for the
     * same core is discarded so the next launch starts cleanly.
     */
    fun restoreAutoState(): Boolean {
        if (!hasState()) return false
        val savedCore = SaveStateStore.coreId(appContext, gameId, SaveStateStore.AUTO_SLOT)
        if (savedCore != null && savedCore != core.id) return false
        val restored = loadState()
        if (!restored) SaveStateStore.deleteSlot(appContext, gameId, SaveStateStore.AUTO_SLOT)
        return restored
    }

    fun clearState(slot: Int = SaveStateStore.AUTO_SLOT) {
        SaveStateStore.deleteSlot(appContext, gameId, slot)
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        if (handle != 0L) {
            NativeCore.saveRam(handle)
            NativeCore.destroy(handle)
            handle = 0L
        }
        romFile?.close()
        romFile = null
        extraRomFiles.forEach { runCatching { it.close() } }
        extraRomFiles.clear()
        discardStagedRom()
    }

    private companion object {
        /** Libretro's PCSX DualShock port device: RETRO_DEVICE_SUBCLASS(ANALOG, 1). */
        const val RETRO_DEVICE_PSE_DUALSHOCK = 0x0205
        const val MAX_PARENT_SETS = 2
        const val MAX_PARENT_BYTES = 96L * 1024 * 1024
        val MAME_BIOS_ARCHIVES = listOf(
            "neogeo.zip",
            "naomi.zip",
            "awbios.zip",
            "mie.zip",
            "jvs13551.zip",
        )
        val CUE_FILE_LINE = Regex(
            """^\s*FILE\s+(?:"([^"]+)"|(\S+))\s+(\S+)\s*$""",
            RegexOption.IGNORE_CASE,
        )
    }
}
