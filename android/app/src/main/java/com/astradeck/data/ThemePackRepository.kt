package com.astradeck.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.net.Uri
import com.astradeck.ui.theme.DeckArtwork
import com.astradeck.ui.theme.ThemePack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Storage for user theme packs. A pack lives in app-private storage:
 *
 * ```
 * files/themes/<id>/background.webp
 * ```
 *
 * Import accepts a ZIP with `theme.json` at the root (or one folder deep,
 * matching the folder-per-theme layout used by EmulationStation and Pegasus).
 * The manifest may point at one image inside the same package. Absolute paths,
 * `..` traversal, oversized entries, and non-image payloads are rejected.
 */
class ThemePackRepository(
    private val context: Context,
    private val preferences: SharedPreferences,
) {
    private val root = File(context.filesDir, "themes")
    private val draftsDir = File(root, "drafts")
    private val _themes = MutableStateFlow(load())
    val themes: StateFlow<List<ThemePack>> = _themes.asStateFlow()

    fun save(pack: ThemePack): ThemePack {
        val existing = _themes.value.firstOrNull { it.id == pack.id }
        val id = pack.id.ifBlank { newId(pack.name, _themes.value.map { it.id }) }
        var saved = pack.copy(id = id)
        val chosen = saved.artworkPath?.let(::File)?.takeIf { it.isFile }
        if (chosen != null) {
            val themeDir = File(root, id)
            if (!chosen.absolutePath.startsWith(themeDir.absolutePath + File.separator)) {
                runCatching {
                    themeDir.mkdirs()
                    val extension = chosen.extension.lowercase(Locale.US)
                        .takeIf { it in IMAGE_EXTENSIONS } ?: "png"
                    val target = File(themeDir, "background-${UUID.randomUUID().toString().take(8)}.$extension")
                    chosen.copyTo(target, overwrite = true)
                    saved = saved.copy(artworkPath = target.absolutePath)
                    if (chosen.parentFile?.absolutePath == draftsDir.absolutePath) {
                        chosen.delete()
                    }
                }
            }
        }
        val next = _themes.value
            .filterNot { it.id == id }
            .plus(saved)
            .sortedBy { it.name.lowercase(Locale.US) }
        _themes.value = next
        persist(next)
        if (existing != null) {
            val oldPath = existing.artworkPath
            if (!oldPath.isNullOrBlank() && oldPath != saved.artworkPath) {
                val old = File(oldPath)
                if (old.isFile &&
                    old.parentFile?.absolutePath?.startsWith(File(root, id).absolutePath) == true
                ) {
                    old.delete()
                }
            }
        }
        return saved
    }

    /**
     * Copies a user-picked image into a staging folder. The builder stores the
     * returned app-private path in its draft; save() later moves it into the
     * final theme folder.
     */
    fun stageImage(uri: Uri): Result<String> = runCatching {
        draftsDir.mkdirs()
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_IMAGE_BYTES) error("The background image is larger than 24 MB")
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: error("The selected image could not be opened")
        validateImage(bytes)
        val mime = context.contentResolver.getType(uri).orEmpty()
        val extension = when {
            "jpeg" in mime || "jpg" in mime -> "jpg"
            "webp" in mime -> "webp"
            else -> "png"
        }
        val file = File(draftsDir, "art-${UUID.randomUUID().toString().take(8)}.$extension")
        file.writeBytes(bytes)
        file.absolutePath
    }


    fun delete(id: String) {
        val next = _themes.value.filterNot { it.id == id }
        _themes.value = next
        persist(next)
        removeThemeDir(id)
    }

    /**
     * Imports a theme package and returns the stored pack. Call from a
     * background dispatcher; this reads and validates the archive.
     */
    fun importPackage(uri: Uri): Result<ThemePack> = runCatching {
        val entries = readZip(uri)
        val manifestEntry = entries.keys
            .filter { it.equals("theme.json", ignoreCase = true) || it.endsWith("/theme.json", ignoreCase = true) }
            .minByOrNull { it.count { ch -> ch == '/' } }
            ?: error("The package has no theme.json")
        val manifestBytes = entries.getValue(manifestEntry)
        if (manifestBytes.size > MAX_MANIFEST_BYTES) error("theme.json is too large")
        val manifest = JSONObject(String(manifestBytes, Charsets.UTF_8))
        val format = manifest.optInt("format", 1)
        if (format > FORMAT) error("This theme was made for a newer Astra")

        val rootPrefix = manifestEntry.substringBeforeLast('/', "").let {
            if (it.isBlank()) "" else "$it/"
        }
        val base = ThemePack.fromJson(manifest) ?: error("Theme colors or name are invalid")
        val duplicate = _themes.value.any { it.id == base.id } || _themes.value.any {
            it.name.equals(base.name, ignoreCase = true)
        }
        val id = if (base.id.isBlank() || duplicate || _themes.value.any { it.id == base.id }) {
            newId(base.name, _themes.value.map { it.id })
        } else {
            base.id
        }
        val name = if (duplicate) "${base.name.take(ThemePack.MAX_NAME - 11)} (imported)" else base.name

        val artworkName = manifest.optString("artworkFile").takeIf { it.isNotBlank() }
            ?: manifest.optString("artworkPath")
                .substringAfterLast('/')
                .takeIf { it.isNotBlank() && !it.contains("..") }
        var artworkPath: String? = null
        var artwork = base.artwork
        if (artworkName != null) {
            if (artworkName.contains('/') || artworkName.contains('\\') || artworkName.contains("..")) {
                error("The package artwork path is not allowed")
            }
            val entryName = rootPrefix + artworkName
            val bytes = entries[entryName] ?: error("The package is missing $artworkName")
            if (bytes.size > MAX_IMAGE_BYTES) error("The background image is too large")
            validateImage(bytes)
            val extension = artworkName.substringAfterLast('.', "png")
                .lowercase(Locale.US)
                .takeIf { it in IMAGE_EXTENSIONS } ?: "png"
            val dir = File(root, id).apply { mkdirs() }
            val file = File(dir, "background.$extension")
            file.writeBytes(bytes)
            artworkPath = file.absolutePath
            artwork = DeckArtwork.NONE
        }

        val stored = base.copy(
            id = id,
            name = name,
            artwork = artwork,
            artworkPath = artworkPath,
        )
        val next = (_themes.value.filterNot { it.id == id } + stored)
            .sortedBy { it.name.lowercase(Locale.US) }
        _themes.value = next
        persist(next)
        stored
    }

    /** Exports a pack as a ZIP with theme.json and its background image, if any. */
    fun exportPackage(pack: ThemePack, uri: Uri): Result<Unit> = runCatching {
        val manifest = pack.toJson().apply {
            remove("artworkPath")
            put("format", FORMAT)
        }
        val artwork = pack.artworkPath?.let(::File)?.takeIf { it.isFile }
        if (artwork != null) {
            manifest.put("artworkFile", "background.${artwork.extension.ifBlank { "png" }}")
        }
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            ZipOutputStream(stream).use { zip ->
                zip.putNextEntry(ZipEntry("theme.json"))
                zip.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                if (artwork != null) {
                    zip.putNextEntry(ZipEntry("background.${artwork.extension.ifBlank { "png" }}"))
                    artwork.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } ?: error("The selected file could not be opened")
    }

    fun exportFileName(pack: ThemePack): String =
        "${pack.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "theme" }}.astratheme.zip"

    private fun load(): List<ThemePack> {
        val raw = preferences.getString(KEY_THEMES, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val pack = array.optJSONObject(index)?.let(ThemePack::fromJson) ?: continue
                val path = pack.artworkPath
                if (path != null && !File(path).isFile) {
                    add(pack.copy(artworkPath = null, artwork = DeckArtwork.NONE))
                } else {
                    add(pack)
                }
            }
        }.sortedBy { it.name.lowercase(Locale.US) }
    }

    private fun persist(themes: List<ThemePack>) {
        val array = JSONArray()
        themes.forEach { array.put(it.toJson()) }
        preferences.edit().putString(KEY_THEMES, array.toString()).apply()
    }

    private fun removeThemeDir(id: String) {
        if (id.isBlank()) return
        File(root, id).takeIf { it.isDirectory }?.deleteRecursively()
    }

    private fun readZip(uri: Uri): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0L
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream.buffered()).use { zip ->
                var count = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    count += 1
                    if (count > MAX_ENTRIES) error("The package has too many files")
                    val name = entry.name.replace('\\', '/')
                    if (name.startsWith('/') || name.contains("..") || name.contains(':')) {
                        error("The package contains an unsafe path")
                    }
                    val limit = if (name.endsWith(".json", ignoreCase = true)) {
                        MAX_MANIFEST_BYTES
                    } else {
                        MAX_IMAGE_BYTES
                    }
                    val bytes = zip.readLimited(limit)
                    total += bytes.size
                    if (total > MAX_TOTAL_BYTES) error("The package is too large")
                    entries[name] = bytes
                }
            }
        } ?: error("The selected package could not be opened")
        if (entries.isEmpty()) error("The selected package is empty")
        return entries
    }

    private fun ZipInputStream.readLimited(limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var read = 0
        while (true) {
            val count = read(buffer)
            if (count <= 0) break
            read += count
            if (read > limit) error("A file in the package is too large")
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    private fun validateImage(bytes: ByteArray) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) error("The background is not a readable image")
        if (options.outWidth > MAX_IMAGE_DIMENSION || options.outHeight > MAX_IMAGE_DIMENSION) {
            error("The background is larger than ${MAX_IMAGE_DIMENSION}px")
        }
    }

    private fun newId(name: String, used: List<String>): String {
        val slug = name.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(20)
            .ifBlank { "theme" }
        var candidate = "custom-$slug-${UUID.randomUUID().toString().take(6)}"
        while (candidate in used) {
            candidate = "custom-$slug-${UUID.randomUUID().toString().take(6)}"
        }
        return candidate
    }

    companion object {
        private const val KEY_THEMES = "custom_themes"
        private const val FORMAT = 1
        private const val MAX_ENTRIES = 24
        private const val MAX_MANIFEST_BYTES = 256 * 1024
        private const val MAX_IMAGE_BYTES = 24 * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 48L * 1024 * 1024
        private const val MAX_IMAGE_DIMENSION = 8192
        private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")
    }
}
