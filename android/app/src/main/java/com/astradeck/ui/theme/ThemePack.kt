package com.astradeck.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

/**
 * A complete, saveable theme. Built-in themes are exposed as immutable
 * templates; user themes are stored as JSON in `astradeck_ui` and can be
 * imported/exported as `.astratheme.zip` packages containing this manifest plus
 * an optional background image.
 *
 * Only five colors are authored. The remaining shell palette is derived so a
 * theme cannot end up with mismatched surfaces, strokes, or contrast text.
 */
data class ThemePack(
    val id: String = "",
    val name: String,
    val description: String = "",
    val author: String = "",
    val background: Color,
    val surface: Color,
    val accent: Color,
    val secondary: Color,
    val text: Color,
    val artwork: DeckArtwork = DeckArtwork.NONE,
    val artworkPath: String? = null,
    /** Original Astra brand emblem, chosen per theme. Never third-party logo art. */
    val brand: DeckBrand = DeckBrand.NONE,
    val backdrop: DeckBackdropStyle = DeckBackdropStyle.AURORA,
    val artworkScrim: Float = 0.42f,
    val corner: Dp = 16.dp,
    val navFilledSelection: Boolean = false,
    val iconStyle: DeckIconStyle = DeckIconStyle.LINE,
) {
    val displayDescription: String
        get() = description.ifBlank {
            listOfNotNull(
                brand.label.takeIf { brand != DeckBrand.NONE },
                artwork.label.takeIf { artwork != DeckArtwork.NONE },
                "${corner.value.toInt()} dp corners",
                iconStyle.label.lowercase(Locale.US) + " icons",
            ).joinToString(" · ")
        }

    val isImportedImage: Boolean
        get() = !artworkPath.isNullOrBlank()

    fun packageFileName(): String =
        "${name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "theme" }}.astratheme.zip"

    fun toStyle(): DeckStyle {
        val card = corner.coerceIn(4.dp, 32.dp)
        return DeckStyle(
            backdrop = backdrop,
            cardCorner = card,
            panelCorner = (card + 8.dp).coerceAtMost(36.dp),
            buttonCorner = (card * 0.72f).coerceAtLeast(4.dp),
            navCorner = card,
            navFilledSelection = navFilledSelection,
            artwork = artwork,
            artworkPath = artworkPath,
            artworkScrim = artworkScrim.coerceIn(0f, 0.92f),
        )
    }

    fun toPalette(): DeckPalette {
        val ink = if (background.luminance() > 0.55f) Color.Black else Color.White
        val raised = lerp(background, surface, 0.58f)
        val surface2 = elevate(surface, 0.055f)
        val surface3 = elevate(surface, 0.11f)
        return DeckPalette(
            background = background,
            raised = raised,
            surface1 = surface,
            surface2 = surface2,
            surface3 = surface3,
            strokeSubtle = ink.copy(alpha = 0.08f),
            strokeMedium = ink.copy(alpha = 0.14f),
            strokeStrong = ink.copy(alpha = 0.22f),
            accent = accent,
            accentBright = lerp(accent, Color.White, 0.20f),
            accentDeep = lerp(accent, Color.Black, 0.26f),
            secondary = secondary,
            success = Color(0xFF5BE49B),
            warning = Color(0xFFFFB454),
            danger = Color(0xFFFF6B6B),
            textPrimary = text,
            textSecondary = lerp(text, background, 0.32f),
            textTertiary = lerp(text, background, 0.52f),
            onAccent = if (accent.luminance() > 0.55f) Color(0xFF201603) else Color.White,
            scrim = background.copy(alpha = 0.92f),
            glowA = accent,
            glowB = secondary,
            glowC = lerp(accent, secondary, 0.42f),
        )
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("description", description)
        put("author", author)
        put("background", background.hex())
        put("surface", surface.hex())
        put("accent", accent.hex())
        put("secondary", secondary.hex())
        put("text", text.hex())
        put("artwork", artwork.key)
        if (!artworkPath.isNullOrBlank()) put("artworkPath", artworkPath)
        put("brand", brand.key)
        put("backdrop", backdrop.name.lowercase(Locale.US))
        put("artworkScrim", artworkScrim.toDouble())
        put("cornerDp", corner.value.toDouble())
        put("navFilledSelection", navFilledSelection)
        put("iconStyle", iconStyle.key)
    }

    companion object {
        const val MAX_NAME = 48
        const val MAX_DESCRIPTION = 180

        fun fromJson(raw: JSONObject): ThemePack? {
            val name = raw.optString("name").trim().take(MAX_NAME)
            if (name.isBlank()) return null
            val background = raw.parseColor("background") ?: return null
            val surface = raw.parseColor("surface") ?: return null
            val accent = raw.parseColor("accent") ?: return null
            val secondary = raw.parseColor("secondary") ?: return null
            val text = raw.parseColor("text") ?: return null
            val backdrop = DeckBackdropStyle.entries
                .firstOrNull { it.name.equals(raw.optString("backdrop"), ignoreCase = true) }
                ?: DeckBackdropStyle.AURORA
            return ThemePack(
                id = raw.optString("id").trim()
                    .ifBlank { "custom-${UUID.randomUUID().toString().take(8)}" },
                name = name,
                description = raw.optString("description").trim().take(MAX_DESCRIPTION),
                author = raw.optString("author").trim().take(64),
                background = background,
                surface = surface,
                accent = accent,
                secondary = secondary,
                text = text,
                artwork = DeckArtwork.fromKey(raw.optString("artwork")),
                artworkPath = raw.optString("artworkPath").takeIf { it.isNotBlank() },
                brand = DeckBrand.fromKey(raw.optString("brand")),
                backdrop = backdrop,
                artworkScrim = raw.optDouble("artworkScrim", 0.42).toFloat().coerceIn(0f, 0.92f),
                corner = raw.optDouble("cornerDp", 16.0).toFloat().coerceIn(4f, 32f).dp,
                navFilledSelection = raw.optBoolean("navFilledSelection", false),
                iconStyle = DeckIconStyle.fromKey(raw.optString("iconStyle")),
            )
        }

        fun defaultDraft(theme: DeckTheme = DeckTheme.ASTRA): ThemePack = theme.toThemePack()

        private fun JSONObject.parseColor(key: String): Color? {
            val value = optString(key)
            if (value.isBlank()) return null
            return runCatching { Color(AndroidColor.parseColor(value)) }.getOrNull()
        }

        private fun elevate(color: Color, amount: Float): Color =
            if (color.luminance() > 0.55f) {
                lerp(color, Color.Black, amount)
            } else {
                lerp(color, Color.White, amount)
            }
    }
}

fun DeckTheme.toThemePack(id: String = ""): ThemePack = ThemePack(
    id = id,
    name = label,
    description = description,
    author = "Astra",
    background = palette.background,
    surface = palette.surface1,
    accent = palette.accent,
    secondary = palette.secondary,
    text = palette.textPrimary,
    artwork = style.artwork,
    backdrop = style.backdrop,
    artworkScrim = style.artworkScrim,
    corner = style.cardCorner,
    navFilledSelection = style.navFilledSelection,
    iconStyle = DeckIconStyle.LINE,
)

private fun Color.hex(): String = String.format(Locale.US, "#%08X", toArgb())
