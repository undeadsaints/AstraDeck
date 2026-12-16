package com.astradeck.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.astradeck.model.Compatibility
import com.astradeck.model.GameSource

/** Which backdrop composition a theme uses. */
enum class DeckBackdropStyle {
    AURORA,
    STATION,
    CONSOLE,
    ARCADE,
    BLOOM,
    HALFTONE,
}

/**
 * Original Astra scene illustrations. These are drawn in code as vector
 * scenery, so no third-party artwork or characters ship with the app. A custom
 * theme pack may add its own image on top of, or instead of, one of these.
 */
enum class DeckArtwork(
    val key: String,
    val label: String,
    val description: String,
) {
    NONE("none", "None", "Palette and overlay only"),
    SAKURA_SHRINE("sakura", "Sakura Shrine", "Spring hillside, torii, and blossom dusk"),
    NEON_ALLEY("neon", "Neon Alley", "Rainy arcade street with pink and teal light"),
    TOON_TOWN("toon", "Toon Town", "Hand-drawn seaside town at golden hour"),
    ;

    companion object {
        fun fromKey(key: String?): DeckArtwork =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

/**
 * How the original Astra glyph set is stroked. [CARTOON] keeps the same
 * geometry but adds a thicker rounded stroke and a soft offset shadow, so no
 * third-party icon artwork is introduced.
 */
enum class DeckIconStyle(
    val key: String,
    val label: String,
    val description: String,
) {
    LINE(
        key = "line",
        label = "Line",
        description = "Crisp 1.8 px strokes, the default shell look",
    ),
    CARTOON(
        key = "cartoon",
        label = "Cartoon",
        description = "Chunky rounded strokes with a soft drop shadow",
    ),
    ;

    companion object {
        fun fromKey(key: String?): DeckIconStyle =
            entries.firstOrNull { it.key == key } ?: LINE
    }
}

/**
 * Structural choices that change with a theme. Colors live in [DeckPalette];
 * these values adjust geometry and chrome without rewriting every screen.
 */
data class DeckStyle(
    val backdrop: DeckBackdropStyle,
    val cardCorner: Dp,
    val panelCorner: Dp,
    val buttonCorner: Dp,
    val navCorner: Dp,
    val navFilledSelection: Boolean,
    val artwork: DeckArtwork = DeckArtwork.NONE,
    val artworkPath: String? = null,
    val artworkScrim: Float = 0.42f,
)

/**
 * Every color the shell reads. Palettes are plain data so the Settings theme
 * previews can render without changing the active CompositionLocal.
 */
data class DeckPalette(
    val background: Color,
    val raised: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val strokeSubtle: Color,
    val strokeMedium: Color,
    val strokeStrong: Color,
    val accent: Color,
    val accentBright: Color,
    val accentDeep: Color,
    val secondary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val onAccent: Color,
    val scrim: Color,
    val glowA: Color,
    val glowB: Color,
    val glowC: Color,
) {
    fun sourceColor(source: GameSource): Color = when (source) {
        GameSource.WINDOWS -> accent
        GameSource.ANDROID -> success
        GameSource.EMULATOR -> secondary
    }

    fun compatibilityColor(compatibility: Compatibility): Color = when (compatibility) {
        Compatibility.VERIFIED -> success
        Compatibility.PLAYABLE -> accent
        Compatibility.EXPERIMENTAL -> warning
    }
}

private val AstraPalette = DeckPalette(
    background = Color(0xFF0A0E14),
    raised = Color(0xFF111823),
    surface1 = Color(0xFF16202D),
    surface2 = Color(0xFF1E2A3A),
    surface3 = Color(0xFF26364A),
    strokeSubtle = Color(0x14FFFFFF),
    strokeMedium = Color(0x24FFFFFF),
    strokeStrong = Color(0x2EFFFFFF),
    accent = Color(0xFF4CC2FF),
    accentBright = Color(0xFF8ADDFF),
    accentDeep = Color(0xFF1687C4),
    secondary = Color(0xFF9B8CFF),
    success = Color(0xFF5BE49B),
    warning = Color(0xFFFFB454),
    danger = Color(0xFFFF6B6B),
    textPrimary = Color(0xFFF2F6FC),
    textSecondary = Color(0xFFA7B3C6),
    textTertiary = Color(0xFF6B778A),
    onAccent = Color(0xFF04121C),
    scrim = Color(0xE60A0E14),
    glowA = Color(0xFF4CC2FF),
    glowB = Color(0xFF9B8CFF),
    glowC = Color(0xFF1687C4),
)

private val NeoStationPalette = DeckPalette(
    background = Color(0xFF080A12),
    raised = Color(0xFF101321),
    surface1 = Color(0xFF151A2B),
    surface2 = Color(0xFF1D2339),
    surface3 = Color(0xFF272E49),
    strokeSubtle = Color(0x18FFE2AE),
    strokeMedium = Color(0x28FFE2AE),
    strokeStrong = Color(0x38FFE2AE),
    accent = Color(0xFFFFB547),
    accentBright = Color(0xFFFFD28A),
    accentDeep = Color(0xFFC77A16),
    secondary = Color(0xFF42E8D5),
    success = Color(0xFF57E6A1),
    warning = Color(0xFFFF8A5C),
    danger = Color(0xFFFF5D6C),
    textPrimary = Color(0xFFF6F1E4),
    textSecondary = Color(0xFFB6B1C4),
    textTertiary = Color(0xFF7B7690),
    onAccent = Color(0xFF1A1204),
    scrim = Color(0xE6080A12),
    glowA = Color(0xFFFFB547),
    glowB = Color(0xFF42E8D5),
    glowC = Color(0xFF7B4DFF),
)

private val NeoSwitchPalette = DeckPalette(
    background = Color(0xFF121212),
    raised = Color(0xFF1A1A1A),
    surface1 = Color(0xFF222222),
    surface2 = Color(0xFF2C2C2C),
    surface3 = Color(0xFF383838),
    strokeSubtle = Color(0x16FFFFFF),
    strokeMedium = Color(0x24FFFFFF),
    strokeStrong = Color(0x34FFFFFF),
    accent = Color(0xFFFF3B30),
    accentBright = Color(0xFFFF6B61),
    accentDeep = Color(0xFFC21E16),
    secondary = Color(0xFF9E9E9E),
    success = Color(0xFF3DDC84),
    warning = Color(0xFFFFC043),
    danger = Color(0xFFFF453A),
    textPrimary = Color(0xFFF7F7F7),
    textSecondary = Color(0xFFC7C7C7),
    textTertiary = Color(0xFF8E8E8E),
    onAccent = Color(0xFFFFFFFF),
    scrim = Color(0xE6121212),
    glowA = Color(0xFFFF3B30),
    glowB = Color(0xFF6E6E6E),
    glowC = Color(0xFF2A2A2A),
)

private val ArcadePalette = DeckPalette(
    background = Color(0xFF08060F),
    raised = Color(0xFF120D1E),
    surface1 = Color(0xFF1A1230),
    surface2 = Color(0xFF241942),
    surface3 = Color(0xFF302358),
    strokeSubtle = Color(0x1AFFD6F2),
    strokeMedium = Color(0x2AFFD6F2),
    strokeStrong = Color(0x3AFFD6F2),
    accent = Color(0xFFFF4FA3),
    accentBright = Color(0xFFFF9BCB),
    accentDeep = Color(0xFFC01F6B),
    secondary = Color(0xFF49E8D8),
    success = Color(0xFF74F0A4),
    warning = Color(0xFFFFD166),
    danger = Color(0xFFFF5C7A),
    textPrimary = Color(0xFFFDF6FF),
    textSecondary = Color(0xFFC2B3D8),
    textTertiary = Color(0xFF7E6F99),
    onAccent = Color(0xFF1C0411),
    scrim = Color(0xE608060F),
    glowA = Color(0xFFFF4FA3),
    glowB = Color(0xFF49E8D8),
    glowC = Color(0xFF7B4DFF),
)

private val HanamiPalette = DeckPalette(
    background = Color(0xFF140D13),
    raised = Color(0xFF1E141C),
    surface1 = Color(0xFF291C27),
    surface2 = Color(0xFF352434),
    surface3 = Color(0xFF432D42),
    strokeSubtle = Color(0x1CFFD9E6),
    strokeMedium = Color(0x2CFFD9E6),
    strokeStrong = Color(0x3CFFD9E6),
    accent = Color(0xFFFF9EBB),
    accentBright = Color(0xFFFFC2D4),
    accentDeep = Color(0xFFC7567C),
    secondary = Color(0xFFB9A6FF),
    success = Color(0xFF8BE0B0),
    warning = Color(0xFFF6C177),
    danger = Color(0xFFFF6F87),
    textPrimary = Color(0xFFFFF4F8),
    textSecondary = Color(0xFFDCC4D2),
    textTertiary = Color(0xFF9D8293),
    onAccent = Color(0xFF2A0714),
    scrim = Color(0xE6140D13),
    glowA = Color(0xFFFF9EBB),
    glowB = Color(0xFFB9A6FF),
    glowC = Color(0xFFC7567C),
)

private val ToonPalette = DeckPalette(
    background = Color(0xFF102536),
    raised = Color(0xFF173247),
    surface1 = Color(0xFF1D3C54),
    surface2 = Color(0xFF264B66),
    surface3 = Color(0xFF325D7C),
    strokeSubtle = Color(0x24FFF3CC),
    strokeMedium = Color(0x38FFF3CC),
    strokeStrong = Color(0x52FFF3CC),
    accent = Color(0xFFFFC93C),
    accentBright = Color(0xFFFFE27A),
    accentDeep = Color(0xFFD89A0E),
    secondary = Color(0xFF5EE0C8),
    success = Color(0xFF7EE787),
    warning = Color(0xFFFF9F45),
    danger = Color(0xFFFF6B6B),
    textPrimary = Color(0xFFFFF8E7),
    textSecondary = Color(0xFFCFE3EA),
    textTertiary = Color(0xFF8FAEBE),
    onAccent = Color(0xFF2C1E00),
    scrim = Color(0xE6102536),
    glowA = Color(0xFFFFC93C),
    glowB = Color(0xFF5EE0C8),
    glowC = Color(0xFFFF6B6B),
)

/**
 * User-selectable shell themes. Every theme is original Astra styling;
 * NeoSwitch is inspired by modern console layouts, not affiliated with Nintendo.
 * Arcade, Hanami, and Toon are Astra originals with no platform branding.
 */
enum class DeckTheme(
    val key: String,
    val label: String,
    val description: String,
    internal val palette: DeckPalette,
    internal val style: DeckStyle,
) {
    ASTRA(
        key = "astra",
        label = "Astra",
        description = "Cyan and violet, shelf-first dashboard",
        palette = AstraPalette,
        style = DeckStyle(
            backdrop = DeckBackdropStyle.AURORA,
            cardCorner = 14.dp,
            panelCorner = 24.dp,
            buttonCorner = 12.dp,
            navCorner = 14.dp,
            navFilledSelection = false,
        ),
    ),
    NEOSTATION(
        key = "neostation",
        label = "NeoStation",
        description = "Amber rails, teal light, station grid",
        palette = NeoStationPalette,
        style = DeckStyle(
            backdrop = DeckBackdropStyle.STATION,
            cardCorner = 8.dp,
            panelCorner = 18.dp,
            buttonCorner = 9.dp,
            navCorner = 10.dp,
            navFilledSelection = false,
        ),
    ),
    NEOSWITCH(
        key = "neoswitch",
        label = "NeoSwitch",
        description = "Modern Switch 2-inspired console tiles",
        palette = NeoSwitchPalette,
        style = DeckStyle(
            backdrop = DeckBackdropStyle.CONSOLE,
            cardCorner = 20.dp,
            panelCorner = 28.dp,
            buttonCorner = 26.dp,
            navCorner = 22.dp,
            navFilledSelection = true,
        ),
    ),
    ARCADE(
        key = "arcade",
        label = "Arcade",
        description = "Neon cabinet pink and mint over a CRT grid",
        palette = ArcadePalette,
        style = DeckStyle(
            backdrop = DeckBackdropStyle.ARCADE,
            cardCorner = 10.dp,
            panelCorner = 18.dp,
            buttonCorner = 8.dp,
            navCorner = 10.dp,
            navFilledSelection = true,
            artwork = DeckArtwork.NEON_ALLEY,
            artworkScrim = 0.64f,
        ),
    ),
    HANAMI(
        key = "hanami",
        label = "Hanami",
        description = "Sakura pink and wisteria on a plum night",
        palette = HanamiPalette,
        style = DeckStyle(
            backdrop = DeckBackdropStyle.BLOOM,
            cardCorner = 18.dp,
            panelCorner = 26.dp,
            buttonCorner = 20.dp,
            navCorner = 20.dp,
            navFilledSelection = false,
            artwork = DeckArtwork.SAKURA_SHRINE,
            artworkScrim = 0.62f,
        ),
    ),
    TOON(
        key = "toon",
        label = "Toon",
        description = "Ink-blue shell, sunny yellow, chunky outlines",
        palette = ToonPalette,
        style = DeckStyle(
            backdrop = DeckBackdropStyle.HALFTONE,
            cardCorner = 22.dp,
            panelCorner = 30.dp,
            buttonCorner = 24.dp,
            navCorner = 24.dp,
            navFilledSelection = true,
            artwork = DeckArtwork.TOON_TOWN,
            artworkScrim = 0.60f,
        ),
    ),
    ;

    val previewSwatches: List<Color>
        get() = listOf(palette.background, palette.surface2, palette.accent, palette.secondary, palette.textPrimary)

    companion object {
        fun fromKey(key: String?): DeckTheme = entries.firstOrNull { it.key == key } ?: ASTRA
    }
}

val LocalDeckPalette = staticCompositionLocalOf { AstraPalette }
val LocalDeckStyle = staticCompositionLocalOf { DeckTheme.ASTRA.style }
val LocalDeckIconStyle = staticCompositionLocalOf { DeckIconStyle.LINE }
val LocalDeckBrand = staticCompositionLocalOf { DeckBrand.NONE }

/** The five authored colors, used by theme cards and the builder preview. */
val DeckPalette.previewSwatches: List<Color>
    get() = listOf(background, surface2, accent, secondary, textPrimary)

/**
 * Theme-aware facade kept for the existing call sites. Every read resolves the
 * active palette, so switching themes recomposes the whole shell in place.
 */
object DeckColors {
    val Background: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.background
    val Raised: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.raised
    val Surface1: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.surface1
    val Surface2: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.surface2
    val Surface3: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.surface3

    val StrokeSubtle: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.strokeSubtle
    val StrokeMedium: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.strokeMedium
    val StrokeStrong: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.strokeStrong

    val Accent: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.accent
    val AccentBright: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.accentBright
    val AccentDeep: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.accentDeep
    val Secondary: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.secondary
    val Success: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.success
    val Warning: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.warning
    val Danger: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.danger

    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.textPrimary
    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.textSecondary
    val TextTertiary: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.textTertiary
    val OnAccent: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.onAccent

    val Scrim: Color
        @Composable @ReadOnlyComposable get() = LocalDeckPalette.current.scrim

    val Black = Color(0xFF000000)
    val White = Color(0xFFFFFFFF)

    @Composable
    @ReadOnlyComposable
    fun sourceColor(source: GameSource): Color = LocalDeckPalette.current.sourceColor(source)

    @Composable
    @ReadOnlyComposable
    fun compatibilityColor(compatibility: Compatibility): Color =
        LocalDeckPalette.current.compatibilityColor(compatibility)
}
