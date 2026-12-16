package com.astradeck.data

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.astradeck.ui.theme.DeckBackdropStyle
import com.astradeck.ui.theme.DeckBrand
import com.astradeck.ui.theme.DeckIconStyle
import com.astradeck.ui.theme.ThemePack
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Reads a Pegasus/QML theme package and adapts its *palette* and identity into
 * an Astra theme pack. Pegasus themes are applications, not data: their QML
 * layouts, animations, and component trees cannot run inside Astra. The
 * importer therefore copies no code and no third-party images. It only reads
 * text colors plus the manifest name/summary and maps the theme to one of
 * Astra's original generic brand emblems.
 */
class PegasusThemeImporter(private val context: Context) {

    fun read(uri: Uri): Result<ThemePack> = runCatching {
        val zipFile = copyToCache(uri)
        try {
            ZipFile(zipFile).use { zip ->
                val entries = zip.entries().asSequence()
                    .filterNot { it.isDirectory }
                    .toList()
                if (entries.size > MAX_ENTRIES) error("This ZIP has too many files to be a theme")
                val manifestEntry = entries
                    .filter { it.name.substringAfterLast('/').equals("theme.cfg", ignoreCase = true) }
                    .minByOrNull { it.name.count { ch -> ch == '/' } }
                val manifestText = manifestEntry?.let { readText(zip, it, MAX_MANIFEST_BYTES) }.orEmpty()
                val config = parseManifest(manifestText)

                val texts = collectText(zip, entries)
                val candidates = extractColors(texts)
                if (candidates.size < 2) {
                    error("No usable palette colors were found in this Pegasus theme")
                }

                val name = cleanName(
                    config["name"].orEmpty().ifBlank {
                        zipFile.nameWithoutExtension
                            .removeSuffix("-main")
                            .removeSuffix("-master")
                    },
                )
                val summary = config["summary"].orEmpty().trim()
                val author = config["author"].orEmpty().trim().ifBlank { "Pegasus theme author" }
                val identity = listOf(name, summary, config["keywords"].orEmpty(), zipFile.name).joinToString(" ")
                val brand = inferBrand(identity)

                val colors = derivePalette(candidates)
                val brandNote = when (brand) {
                    DeckBrand.NONE -> "original Astra emblem"
                    DeckBrand.PC -> "generic PC emblem"
                    else -> "generic ${brand.label.lowercase(Locale.US)}"
                }
                val note = "Pegasus palette · $brandNote · QML layout not applied"
                val description = listOf(summary, note)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .take(ThemePack.MAX_DESCRIPTION)

                ThemePack(
                    name = name.take(ThemePack.MAX_NAME),
                    description = description,
                    author = author.take(64),
                    background = colors.background,
                    surface = colors.surface,
                    accent = colors.accent,
                    secondary = colors.secondary,
                    text = colors.text,
                    brand = brand,
                    backdrop = backdropFor(brand),
                    artworkScrim = 0f,
                    corner = cornerFor(brand),
                    navFilledSelection = brand == DeckBrand.XBOX,
                    iconStyle = DeckIconStyle.LINE,
                )
            }
        } finally {
            zipFile.delete()
        }
    }

    private fun copyToCache(uri: Uri): File {
        val target = File(context.cacheDir, "pegasus-${UUID.randomUUID().toString().take(8)}.zip")
        var total = 0L
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_PACKAGE_BYTES) {
                        target.delete()
                        error("This theme package is too large to import")
                    }
                    output.write(buffer, 0, read)
                }
            }
        } ?: run {
            target.delete()
            error("The selected theme package could not be opened")
        }
        if (total == 0L) {
            target.delete()
            error("The selected theme package is empty")
        }
        return target
    }

    private fun collectText(zip: ZipFile, entries: List<ZipEntry>): String {
        val candidates = entries
            .filter { entry ->
                val extension = entry.name.substringAfterLast('.', "").lowercase(Locale.US)
                extension in TEXT_EXTENSIONS && entry.size in 1..MAX_TEXT_BYTES
            }
            .sortedWith(
                compareByDescending<ZipEntry> {
                    val name = it.name.substringAfterLast('/').lowercase(Locale.US)
                    KEY_TEXT_NAMES.any(name::contains)
                }.thenBy { it.name.count { ch -> ch == '/' } }
                    .thenBy { it.name },
            )
            .take(MAX_TEXT_FILES)

        val builder = StringBuilder()
        var total = 0
        for (entry in candidates) {
            val remaining = MAX_TEXT_TOTAL - total
            if (remaining <= 0) break
            val text = readText(zip, entry, min(remaining, MAX_TEXT_BYTES))
            builder.append('\n').append(text)
            total += text.length
        }
        return builder.toString()
    }

    private fun readText(zip: ZipFile, entry: ZipEntry, limit: Int): String {
        val out = java.io.ByteArrayOutputStream()
        zip.getInputStream(entry).use { input ->
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > limit) break
                out.write(buffer, 0, read)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun parseManifest(text: String): Map<String, String> {
        val values = mutableMapOf<String, String>()
        text.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
            val split = trimmed.indexOf(':')
            if (split <= 0) return@forEach
            val key = trimmed.take(split).trim().lowercase(Locale.US)
            val value = trimmed.drop(split + 1).trim().trim('"', '\'')
            if (value.isNotEmpty()) values[key] = value
        }
        return values
    }

    private fun extractColors(text: String): List<ColorCandidate> {
        val result = mutableListOf<ColorCandidate>()
        var order = 0
        COLOR_ASSIGNMENT.findAll(text).forEach { match ->
            val name = normalizeName(match.groupValues[1])
            val color = parseColor(match.groupValues[2])
            if (name.isNotBlank() && color != null) {
                result += ColorCandidate(name, color, order++)
            }
        }
        NAMED_ASSIGNMENT.findAll(text).forEach { match ->
            val name = normalizeName(match.groupValues[1])
            val color = when (match.groupValues[2].lowercase(Locale.US)) {
                "white" -> Color.White
                "black" -> Color.Black
                else -> null
            }
            if (name.isNotBlank() && color != null) {
                result += ColorCandidate(name, color, order++)
            }
        }
        return result
    }

    private fun parseColor(raw: String): Color? {
        val hex = raw.removePrefix("#")
        val value = hex.toLongOrNull(16) ?: return null
        val argb = when (hex.length) {
            6 -> 0xFF000000L or value
            8 -> value
            else -> return null
        }
        val alpha = ((argb shr 24) and 0xFF).toInt()
        if (alpha < 0x80) return null
        return Color(argb.toInt())
    }

    private fun derivePalette(candidates: List<ColorCandidate>): DerivedPalette {
        fun pick(
            include: List<String>,
            exclude: List<String> = emptyList(),
            predicate: (ColorCandidate) -> Boolean = { true },
        ): ColorCandidate? = candidates
            .filter { candidate ->
                include.any { candidate.name.contains(it) } &&
                    exclude.none { candidate.name.contains(it) } &&
                    predicate(candidate)
            }
            .maxWithOrNull(
                compareBy<ColorCandidate> { candidate ->
                    include.maxOf { keyword ->
                        when {
                            candidate.name == keyword -> 100
                            candidate.name.startsWith(keyword) -> 80
                            candidate.name.endsWith(keyword) -> 70
                            else -> 50
                        }
                    }
                }.thenBy { it.order },
            )

        var background = pick(
            include = listOf(
                "colorbackground", "bgfallbackcolor", "fallbackcolor", "background", "backdrop", "bg",
            ),
            exclude = listOf("overlay", "gradient", "panel", "card", "menu", "modal", "text", "border", "footer", "header", "image"),
        )?.color ?: Color(0xFF101014)

        val surfaceCandidate = pick(
            include = listOf("cardbase", "surface", "panel", "card", "tile", "menu", "modal", "button"),
            exclude = listOf("overlay", "gradient", "text", "border", "background", "shadow"),
            predicate = { abs(it.color.luminance() - background.luminance()) > 0.015f },
        )?.color
        var surface = surfaceCandidate ?: levelled(background, 0.075f)
        // Some themes draw cards darker than their backdrop. Astra's
        // elevation model expects the surface to sit above the background, so
        // swap the pair when the package has them inverted.
        if (surface.luminance() < background.luminance()) {
            val previousBackground = background
            background = surface
            surface = previousBackground
        }

        val accentCandidates = candidates.filter { candidate ->
            listOf("accent", "highlight", "selected", "focus", "primary", "brand")
                .any { candidate.name.contains(it) } &&
                listOf("text", "border", "overlay", "gradient").none { candidate.name.contains(it) } &&
                saturation(candidate.color) > 0.12f
        }
        val accent = accentCandidates
            .maxWithOrNull(
                compareBy<ColorCandidate> { candidate ->
                    when {
                        candidate.name == "accent" -> 100
                        candidate.name.startsWith("accent") -> 90
                        else -> 50
                    }
                }.thenBy { it.order },
            )?.color
            ?: if (background.luminance() < 0.5f) Color.White else Color.Black

        val secondaryCandidate = pick(
            include = listOf("secondary", "accent2", "highlight2", "tertiary"),
            exclude = listOf("text", "border", "overlay", "gradient"),
        )?.color
        val secondary = secondaryCandidate
            ?: accentCandidates
                .map { it.color }
                .firstOrNull { distance(it, accent) > 0.25f }
            ?: lerp(accent, background, 0.42f)

        val textCandidate = pick(
            include = listOf("textprimary", "foreground", "text", "fg", "label"),
            exclude = listOf("secondary", "muted", "inactive", "placeholder", "hint", "sort", "border", "overlay"),
        )?.color
        var text = textCandidate ?: if (background.luminance() < 0.5f) Color.White else Color.Black
        if (abs(text.luminance() - background.luminance()) < 0.35f) {
            text = if (background.luminance() < 0.5f) Color.White else Color.Black
        }

        var safeAccent = accent
        if (distance(safeAccent, background) < 0.14f) {
            safeAccent = if (background.luminance() < 0.5f) {
                lerp(safeAccent, Color.White, 0.45f)
            } else {
                lerp(safeAccent, Color.Black, 0.35f)
            }
        }

        val safeSurface = if (distance(surface, background) < 0.02f) {
            levelled(background, 0.08f)
        } else {
            surface
        }

        return DerivedPalette(background, safeSurface, safeAccent, secondary, text)
    }

    private fun inferBrand(identity: String): DeckBrand {
        val value = identity.lowercase(Locale.US)
        return when {
            "xbox" in value -> DeckBrand.XBOX
            "playstation" in value || "psx" in value || "ps1" in value || "psp" in value -> DeckBrand.PLAYSTATION
            "nintendo" in value || "switch" in value || "snes" in value || "nes" in value ||
                "game boy" in value || "gameboy" in value || "gamecube" in value || "wii" in value -> DeckBrand.NINTENDO
            "sega" in value || "genesis" in value || "mega drive" in value || "megadrive" in value -> DeckBrand.SEGA
            "atari" in value -> DeckBrand.ATARI
            "steam" in value || "windows" in value || "pc" in value -> DeckBrand.PC
            else -> DeckBrand.NONE
        }
    }

    private fun backdropFor(brand: DeckBrand): DeckBackdropStyle = when (brand) {
        DeckBrand.XBOX -> DeckBackdropStyle.STATION
        DeckBrand.NINTENDO -> DeckBackdropStyle.BLOOM
        DeckBrand.PLAYSTATION -> DeckBackdropStyle.ARCADE
        DeckBrand.SEGA -> DeckBackdropStyle.ARCADE
        DeckBrand.ATARI -> DeckBackdropStyle.HALFTONE
        DeckBrand.PC -> DeckBackdropStyle.STATION
        DeckBrand.RETRO -> DeckBackdropStyle.HALFTONE
        DeckBrand.NONE -> DeckBackdropStyle.AURORA
    }

    private fun cornerFor(brand: DeckBrand) = when (brand) {
        DeckBrand.XBOX -> 8.dp
        DeckBrand.NINTENDO -> 16.dp
        DeckBrand.PLAYSTATION -> 14.dp
        DeckBrand.SEGA -> 10.dp
        DeckBrand.ATARI -> 6.dp
        DeckBrand.PC -> 10.dp
        DeckBrand.RETRO -> 8.dp
        DeckBrand.NONE -> 12.dp
    }

    private fun cleanName(raw: String): String {
        val cleaned = raw.trim().trim('"', '\'').replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { "Pegasus Theme" }.take(ThemePack.MAX_NAME)
    }

    private fun normalizeName(raw: String): String =
        raw.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")

    private fun saturation(color: Color): Float {
        val high = max(color.red, max(color.green, color.blue))
        val low = min(color.red, min(color.green, color.blue))
        return if (high <= 0f) 0f else (high - low) / high
    }

    private fun distance(a: Color, b: Color): Float {
        val red = a.red - b.red
        val green = a.green - b.green
        val blue = a.blue - b.blue
        return sqrt(red * red + green * green + blue * blue)
    }

    private fun levelled(color: Color, amount: Float): Color =
        if (color.luminance() < 0.5f) {
            lerp(color, Color.White, amount)
        } else {
            lerp(color, Color.Black, amount)
        }

    private data class ColorCandidate(
        val name: String,
        val color: Color,
        val order: Int,
    )

    private data class DerivedPalette(
        val background: Color,
        val surface: Color,
        val accent: Color,
        val secondary: Color,
        val text: Color,
    )

    companion object {
        private const val MAX_PACKAGE_BYTES = 160L * 1024 * 1024
        private const val MAX_ENTRIES = 2_000
        private const val MAX_MANIFEST_BYTES = 256 * 1024
        private const val MAX_TEXT_BYTES = 512 * 1024
        private const val MAX_TEXT_FILES = 80
        private const val MAX_TEXT_TOTAL = 6 * 1024 * 1024
        private val TEXT_EXTENSIONS = setOf("qml", "js", "cfg")
        private val KEY_TEXT_NAMES = listOf(
            "palette", "theme", "color", "config", "settings", "utils",
        )
        private val COLOR_ASSIGNMENT = Regex(
            """(?i)([A-Za-z_][A-Za-z0-9_.-]{0,64})\s*[:=]\s*["']?(#[0-9a-f]{6}|#[0-9a-f]{8})["']?""",
        )
        private val NAMED_ASSIGNMENT = Regex(
            """(?i)([A-Za-z_][A-Za-z0-9_.-]{0,64})\s*[:=]\s*["'](white|black|transparent)["']""",
        )
    }
}
