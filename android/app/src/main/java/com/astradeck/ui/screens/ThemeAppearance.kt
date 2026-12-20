package com.astradeck.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astradeck.ui.components.AstraMark
import com.astradeck.ui.components.BrandEmblem
import com.astradeck.ui.components.ConsoleBadge
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckChip
import com.astradeck.ui.components.DeckDisplayFilter
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckIconButton
import com.astradeck.ui.components.DeckToggle
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.components.ThemeArtwork
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.AmbientArtworkLevel
import com.astradeck.ui.theme.DeckArtwork
import com.astradeck.ui.theme.DeckBackdropStyle
import com.astradeck.ui.theme.DeckBrand
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckIconStyle
import com.astradeck.ui.theme.DeckPalette
import com.astradeck.ui.theme.DeckTheme
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckPalette
import com.astradeck.ui.theme.LocalDeckStyle
import com.astradeck.ui.theme.ThemePack
import com.astradeck.ui.theme.previewSwatches
import com.astradeck.ui.theme.toThemePack
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private val BACKGROUND_SWATCHES = listOf(
    0xFF0A0E14, 0xFF120D1A, 0xFF0B1622, 0xFF101C18, 0xFF1A120B,
    0xFF1C1420, 0xFF101018, 0xFFE9EEF4, 0xFFF6E9DC, 0xFFE8F3EF,
).map { Color(it) }

private val SURFACE_SWATCHES = listOf(
    0xFF16202D, 0xFF291C27, 0xFF1A1230, 0xFF1D3C54, 0xFF22262F,
    0xFF2B2118, 0xFF101A16, 0xFFD8CFC2, 0xFFE4E9EF, 0xFFFFFFFF,
).map { Color(it) }

private val ACCENT_SWATCHES = listOf(
    0xFF4CC2FF, 0xFFFF6B9D, 0xFFFFC93C, 0xFF5EE0C8, 0xFF9B8CFF,
    0xFFFF8A5C, 0xFF74F0A4, 0xFFFF4F9E, 0xFF49E8D8, 0xFFF4F4F4,
).map { Color(it) }

private val SECONDARY_SWATCHES = listOf(
    0xFF9B8CFF, 0xFF49E8D8, 0xFFFFB547, 0xFFFF9EBB, 0xFF5EE0C8,
    0xFFFF6B6B, 0xFF6EC6FF, 0xFFFFD166, 0xFFB9A6FF, 0xFF8BE0B0,
).map { Color(it) }

private val TEXT_SWATCHES = listOf(
    0xFFF2F6FC, 0xFFFFF8E7, 0xFFFFFFFF, 0xFFCFE3EA, 0xFFDCC4D2,
    0xFF1B2230, 0xFF2A1A12, 0xFF102536, 0xFFF6F1E4, 0xFF000000,
).map { Color(it) }

private val BACKDROP_LABELS = mapOf(
    DeckBackdropStyle.AURORA to "Aurora",
    DeckBackdropStyle.STATION to "Station grid",
    DeckBackdropStyle.CONSOLE to "Console quiet",
    DeckBackdropStyle.ARCADE to "CRT arcade",
    DeckBackdropStyle.BLOOM to "Bloom petals",
    DeckBackdropStyle.HALFTONE to "Halftone",
)

/**
 * Appearance tab: built-in themes, user theme packs, icon style, and the full
 * custom editor. The editor is intentionally image-first: pick original scene
 * art or a personal background, then tune palette, scrim, and geometry.
 */
@Composable
fun AppearanceSettings(
    controller: SpatialFocusController,
    theme: DeckTheme,
    onThemeChange: (DeckTheme) -> Unit,
    iconStyle: DeckIconStyle,
    onIconStyleChange: (DeckIconStyle) -> Unit,
    uiScale: Float = 0.8f,
    onUiScaleChange: (Float) -> Unit = {},
    displayFilter: DeckDisplayFilter = DeckDisplayFilter.NONE,
    onDisplayFilterChange: (DeckDisplayFilter) -> Unit = {},
    ambientLevel: AmbientArtworkLevel = AmbientArtworkLevel.SUBTLE,
    onAmbientLevelChange: (AmbientArtworkLevel) -> Unit = {},
    customThemes: List<ThemePack>,
    activeCustomId: String?,
    onApplyCustomTheme: (ThemePack) -> Unit,
    onSaveCustomTheme: (ThemePack) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onImportThemePack: (Uri) -> Unit,
    onImportPegasusTheme: (Uri) -> Unit,
    onExportThemePack: (ThemePack, Uri) -> Unit,
    onStageThemeImage: suspend (Uri) -> Result<String>,
    onAction: (String) -> Unit,
    contentScroll: ScrollState? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var draft by remember { mutableStateOf<ThemePack?>(null) }
    var builderError by remember { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf<ThemePack?>(null) }
    var stagedImage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(draft != null) {
        if (draft != null) contentScroll?.scrollTo(0)
    }

    val activeCustom = customThemes.firstOrNull { it.id == activeCustomId }
    val currentPalette = activeCustom?.toPalette() ?: theme.palette
    val currentArtwork = activeCustom?.artwork ?: theme.style.artwork
    val currentArtworkPath = activeCustom?.artworkPath
    val currentName = activeCustom?.name ?: theme.label
    val currentDescription = activeCustom?.displayDescription ?: theme.description

    fun discardStagedImage() {
        stagedImage?.let { path ->
            if (path.contains("/themes/drafts/")) runCatching { java.io.File(path).delete() }
        }
        stagedImage = null
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportThemePack(uri)
    }
    val pegasusPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportPegasusTheme(uri)
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val pack = pendingExport
        pendingExport = null
        if (uri != null && pack != null) onExportThemePack(pack, uri)
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = onStageThemeImage(uri)
            result.onSuccess { path ->
                discardStagedImage()
                stagedImage = path
                draft = draft?.copy(artworkPath = path, artwork = DeckArtwork.NONE)
                builderError = null
            }.onFailure { error ->
                builderError = error.message ?: "That image could not be used."
            }
        }
    }

    if (draft != null) {
        BackHandler {
            discardStagedImage()
            draft = null
            builderError = null
        }
        InitialFocus(controller, "theme-builder-save", key = "theme-editor")
        ThemeBuilder(
            draft = draft!!,
            error = builderError,
            controller = controller,
            onChange = { draft = it },
            onSave = {
                val clean = draft!!.copy(name = draft!!.name.trim())
                if (clean.name.isBlank()) {
                    builderError = "Give the theme a name before saving."
                } else {
                    onSaveCustomTheme(clean)
                    stagedImage = null
                    draft = null
                    builderError = null
                }
            },
            onCancel = {
                discardStagedImage()
                draft = null
                builderError = null
            },
            onDelete = if (draft!!.id.isNotBlank()) {
                {
                    discardStagedImage()
                    onDeleteCustomTheme(draft!!.id)
                    draft = null
                    builderError = null
                }
            } else {
                null
            },
            onPickImage = { imagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/*")) },
            onRemoveImage = {
                discardStagedImage()
                draft = draft?.copy(artworkPath = null, artwork = DeckArtwork.NONE)
            },
        )
        return
    }

    InitialFocus(controller, "theme-create", key = "appearance-list")

    CurrentThemeCard(
        name = currentName,
        description = currentDescription,
        palette = currentPalette,
        artwork = currentArtwork,
        artworkPath = currentArtworkPath,
        brand = activeCustom?.brand ?: DeckBrand.NONE,
        custom = activeCustom != null,
    )

    Spacer(Modifier.height(8.dp))
    Text(
        text = "AMBIENT ARTWORK",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Text(
        text = "The selected game's cached cover glows behind the shell on Home, Library, and game details, blurred and dimmed so text and glass panels stay readable. It only reuses covers already in Astra's box-art cache; nothing extra downloads. Off keeps the pure theme backdrop.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AmbientArtworkLevel.entries.forEach { entry ->
            DeckChip(
                label = entry.label,
                selected = ambientLevel == entry,
                onClick = { onAmbientLevelChange(entry) },
                controller = controller,
                focusId = "theme-ambient-${entry.key}",
                group = "theme-ambient",
            )
        }
    }
    Text(
        text = ambientLevel.summary,
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )

    Spacer(Modifier.height(4.dp))
    Text(
        text = "BUILT-IN THEMES",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Text(
        text = "Six original Astra shells. Sakura, Neon, and Toon include illustrated scenes drawn in code; no third-party artwork or characters are bundled.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )

    DeckTheme.entries.forEach { entry ->
        BuiltInThemeCard(
            theme = entry,
            selected = activeCustomId == null && entry == theme,
            controller = controller,
            onApply = { onThemeChange(entry) },
            onDuplicate = {
                draft = entry.toThemePack().copy(
                    id = "",
                    name = "${entry.label} Custom".take(ThemePack.MAX_NAME),
                    iconStyle = iconStyle,
                )
                builderError = null
            },
        )
    }

    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "MY THEMES",
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${customThemes.size} saved",
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
        )
    }
    Text(
        text = "Save any palette, scene, or personal background as a pack. Export writes a ZIP you can copy to another device; import validates the archive and copies its image into app-private storage.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckButton(
            label = "Create theme",
            onClick = {
                val base = activeCustom ?: theme.toThemePack()
                draft = base.copy(
                    id = "",
                    name = "${base.name} Custom".take(ThemePack.MAX_NAME),
                    artworkPath = null,
                    artwork = if (base.isImportedImage) DeckArtwork.NONE else base.artwork,
                    iconStyle = iconStyle,
                )
                builderError = null
            },
            controller = controller,
            focusId = "theme-create",
            group = "theme-pack-actions",
            primary = true,
            icon = DeckIcon.Plus,
        )
        DeckButton(
            label = "Import pack",
            onClick = { importPicker.launch(arrayOf("*/*")) },
            controller = controller,
            focusId = "theme-import",
            group = "theme-pack-actions",
            primary = false,
            icon = DeckIcon.Upload,
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckButton(
            label = "Apply Pegasus theme",
            onClick = {
                pegasusPicker.launch(
                    arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"),
                )
            },
            controller = controller,
            focusId = "theme-pegasus-import",
            group = "theme-pegasus-actions",
            primary = false,
            icon = DeckIcon.Display,
        )
        DeckButton(
            label = "Browse Pegasus (web)",
            onClick = {
                val opened = runCatching {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://pegasus-frontend.org/tools/themes/"),
                        ),
                    )
                }.isSuccess
                if (!opened) onAction("No browser is available to open the Pegasus gallery")
            },
            controller = controller,
            focusId = "theme-pegasus-gallery",
            group = "theme-pegasus-actions",
            primary = false,
            icon = DeckIcon.Globe,
        )
    }
    Text(
        text = "A Pegasus import adapts the package palette and maps it to an original Astra controller emblem. QML layouts, animations, and third-party images are not applied. The web gallery is browse-only and is not an install source for Astra.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )

    if (customThemes.isEmpty()) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "No custom themes yet",
                    style = DeckTypography.titleSmall,
                    color = DeckColors.TextPrimary,
                )
                Text(
                    text = "Create one from the current shell, or import an .astratheme.zip package.",
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextTertiary,
                )
            }
        }
    } else {
        customThemes.forEach { pack ->
            CustomThemeCard(
                pack = pack,
                selected = pack.id == activeCustomId,
                controller = controller,
                onApply = { onApplyCustomTheme(pack) },
                onEdit = {
                    draft = pack
                    builderError = null
                },
                onExport = {
                    pendingExport = pack
                    exportPicker.launch(pack.packageFileName())
                },
                onDelete = { onDeleteCustomTheme(pack.id) },
            )
        }
    }

    Spacer(Modifier.height(8.dp))
    Text(
        text = "SYSTEM ICONS",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Text(
        text = "Every glyph is an original Astra drawing. The cartoon style thickens the same shapes and adds a soft shadow; it never swaps in third-party artwork.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckIconStyle.entries.forEach { style ->
            DeckChip(
                label = style.label,
                selected = iconStyle == style,
                onClick = { onIconStyleChange(style) },
                controller = controller,
                focusId = "theme-icon-${style.key}",
                group = "theme-icon-styles",
            )
        }
        Spacer(Modifier.width(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(DeckIcon.Home, DeckIcon.Gamepad, DeckIcon.Spark, DeckIcon.Settings).forEach { icon ->
                DeckIcon(
                    icon = icon,
                    modifier = Modifier.size(20.dp),
                    tint = DeckColors.TextPrimary,
                )
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    Text(
        text = "SHELL SCALE",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Text(
        text = "Scales the entire Astra interface, not Android's system font. " +
            "Drop below 100% when the shell feels zoomed in on a handheld display.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )
    GlassPanel(Modifier.fillMaxWidth()) {
        StepRow(
            label = "Interface scale",
            value = buildString {
                append((uiScale * 100).roundToInt())
                append("%")
                append(
                    when {
                        uiScale < 0.85f -> " · compact"
                        uiScale > 1.05f -> " · large"
                        else -> " · comfortable"
                    },
                )
                append(" · 75–120%")
            },
            controller = controller,
            focusIdPrefix = "theme-ui-scale",
            group = "theme-ui-scale",
            onMinus = { onUiScaleChange((uiScale - 0.05f).coerceIn(0.75f, 1.2f)) },
            onPlus = { onUiScaleChange((uiScale + 0.05f).coerceIn(0.75f, 1.2f)) },
            modifier = Modifier.padding(14.dp),
        )
    }

    Spacer(Modifier.height(10.dp))
    Text(
        text = "DISPLAY FILTER",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Text(
        text = "A shell-only CRT treatment drawn over Astra itself. These filters " +
            "never reach an emulator's video surface, so gameplay stays unfiltered; " +
            "real CRT shaders belong in each emulator's own settings.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DeckDisplayFilter.entries.forEach { filter ->
            DeckChip(
                label = filter.label,
                selected = displayFilter == filter,
                onClick = { onDisplayFilterChange(filter) },
                controller = controller,
                focusId = "theme-filter-${filter.key}",
                group = "theme-filters",
            )
        }
    }
    Text(
        text = displayFilter.summary,
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )

    Spacer(Modifier.height(6.dp))
    GlassPanel(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ConsoleBadge("snes", size = 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Hand-drawn console shelf",
                    style = DeckTypography.titleSmall,
                    color = DeckColors.TextPrimary,
                )
                Text(
                    text = "The Emulation tab draws each system as an original chunky console illustration. The active theme supplies its colors; no logos or wordmarks are used.",
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextTertiary,
                )
            }
        }
    }

    Spacer(Modifier.height(4.dp))
    Text(
        text = "All six built-in themes are original Astra designs. NeoStation and NeoSwitch are inspired by station signage and modern console layouts. Astra is not affiliated with Valve or Nintendo, and uses no first-party fonts, icons, sounds, or artwork. Theme packages are inspired by the folder-per-theme layout of other frontends, but use Astra's own manifest.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )
}

@Composable
private fun CurrentThemeCard(
    name: String,
    description: String,
    palette: DeckPalette,
    artwork: DeckArtwork,
    artworkPath: String?,
    brand: DeckBrand,
    custom: Boolean,
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ThemeThumbnail(
                palette = palette,
                artwork = artwork,
                artworkPath = artworkPath,
                cancel = 0.35f,
                modifier = Modifier.width(148.dp).height(84.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "CURRENT THEME",
                        style = DeckTypography.labelSmall,
                        color = palette.accent,
                    )
                    if (custom) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "CUSTOM PACK",
                            style = DeckTypography.labelSmall,
                            color = palette.onAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.accent)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        style = DeckTypography.titleMedium,
                        color = palette.textPrimary,
                    )
                    if (brand != DeckBrand.NONE) {
                        Spacer(Modifier.width(8.dp))
                        BrandEmblem(brand, Modifier.size(22.dp))
                    }
                }
                Text(
                    text = description,
                    style = DeckTypography.bodySmall,
                    color = palette.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                palette.previewSwatches.forEach { swatch ->
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.dp, palette.strokeMedium, CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun BuiltInThemeCard(
    theme: DeckTheme,
    selected: Boolean,
    controller: SpatialFocusController,
    onApply: () -> Unit,
    onDuplicate: () -> Unit,
) {
    val palette = theme.palette
    val shape = RoundedCornerShape(theme.style.panelCorner)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .deckFocusable(
                controller = controller,
                id = "theme-builtin-${theme.key}",
                group = "themes-builtin",
                layer = FocusLayers.MAIN,
                cornerRadius = theme.style.panelCorner,
                onClick = onApply,
            )
            .clip(shape)
            .background(palette.background.copy(alpha = 0.92f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.accent else palette.strokeMedium,
                shape = shape,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemeThumbnail(
            palette = palette,
            artwork = theme.style.artwork,
            artworkPath = null,
            cancel = theme.style.artworkScrim,
            modifier = Modifier.width(104.dp).height(60.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = theme.label,
                    style = DeckTypography.titleSmall,
                    color = palette.textPrimary,
                )
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ACTIVE",
                        style = DeckTypography.labelSmall,
                        color = palette.onAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.accent)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = theme.description,
                style = DeckTypography.bodySmall,
                color = palette.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        DeckIconButton(
            icon = DeckIcon.Tune,
            contentDescription = "Duplicate ${theme.label} as a custom theme",
            onClick = onDuplicate,
            controller = controller,
            focusId = "theme-duplicate-${theme.key}",
            group = "themes-builtin-actions",
            size = 36.dp,
            tint = palette.textSecondary,
            background = palette.surface1.copy(alpha = 0.8f),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (selected) palette.accent else palette.surface1)
                .border(1.dp, if (selected) palette.accent else palette.strokeMedium, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                DeckIcon(DeckIcon.Check, Modifier.size(15.dp), palette.onAccent)
            }
        }
    }
}

@Composable
private fun CustomThemeCard(
    pack: ThemePack,
    selected: Boolean,
    controller: SpatialFocusController,
    onApply: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = remember(pack) { pack.toPalette() }
    var confirming by remember(pack.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(pack.toStyle().panelCorner)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.background.copy(alpha = 0.92f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.accent else palette.strokeMedium,
                shape = shape,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ThemeThumbnail(
                palette = palette,
                artwork = pack.artwork,
                artworkPath = pack.artworkPath,
                cancel = pack.artworkScrim,
                modifier = Modifier.width(104.dp).height(60.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .deckFocusable(
                        controller = controller,
                        id = "theme-custom-${pack.id}",
                        group = "themes-custom",
                        layer = FocusLayers.MAIN,
                        cornerRadius = 10.dp,
                        onClick = onApply,
                    )
                    .padding(vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = pack.name,
                        style = DeckTypography.titleSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selected) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ACTIVE",
                            style = DeckTypography.labelSmall,
                            color = palette.onAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.accent)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = pack.displayDescription,
                    style = DeckTypography.bodySmall,
                    color = palette.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            DeckIconButton(
                icon = DeckIcon.Tune,
                contentDescription = "Edit ${pack.name}",
                onClick = onEdit,
                controller = controller,
                focusId = "theme-edit-${pack.id}",
                group = "themes-custom-actions",
                size = 34.dp,
                tint = palette.textSecondary,
                background = palette.surface1.copy(alpha = 0.8f),
            )
            Spacer(Modifier.width(6.dp))
            DeckIconButton(
                icon = DeckIcon.Upload,
                contentDescription = "Export ${pack.name}",
                onClick = onExport,
                controller = controller,
                focusId = "theme-export-${pack.id}",
                group = "themes-custom-actions",
                size = 34.dp,
                tint = palette.textSecondary,
                background = palette.surface1.copy(alpha = 0.8f),
            )
            Spacer(Modifier.width(6.dp))
            DeckIconButton(
                icon = DeckIcon.Trash,
                contentDescription = "Delete ${pack.name}",
                onClick = { confirming = true },
                controller = controller,
                focusId = "theme-delete-${pack.id}",
                group = "themes-custom-actions",
                size = 34.dp,
                tint = palette.danger,
                background = palette.surface1.copy(alpha = 0.8f),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (selected) palette.accent else palette.surface1)
                    .border(1.dp, if (selected) palette.accent else palette.strokeMedium, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) DeckIcon(DeckIcon.Check, Modifier.size(15.dp), palette.onAccent)
            }
        }
        if (confirming) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Delete this theme and its stored background image?",
                    style = DeckTypography.bodySmall,
                    color = palette.danger,
                    modifier = Modifier.weight(1f),
                )
                DeckChip(
                    label = "Cancel",
                    selected = false,
                    onClick = { confirming = false },
                    controller = controller,
                    focusId = "theme-delete-cancel-${pack.id}",
                    group = "themes-delete-${pack.id}",
                )
                Spacer(Modifier.width(8.dp))
                DeckChip(
                    label = "Delete",
                    selected = true,
                    onClick = {
                        confirming = false
                        onDelete()
                    },
                    controller = controller,
                    focusId = "theme-delete-confirm-${pack.id}",
                    group = "themes-delete-${pack.id}",
                )
            }
        }
    }
}

@Composable
private fun ThemeThumbnail(
    palette: DeckPalette,
    artwork: DeckArtwork,
    artworkPath: String?,
    cancel: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        palette.accent.copy(alpha = 0.24f),
                        palette.surface2,
                        palette.background,
                    ),
                ),
            ),
    ) {
        if (artwork != DeckArtwork.NONE || artworkPath != null) {
            ThemeArtwork(
                artwork = artwork,
                artworkPath = artworkPath,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.background.copy(alpha = cancel * 0.45f),
                                palette.background.copy(alpha = cancel * 0.72f),
                                palette.background.copy(alpha = (cancel + 0.18f).coerceAtMost(0.9f)),
                            ),
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(9.dp),
        ) {
            Box(
                Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.accentBright),
            )
            Spacer(Modifier.height(5.dp))
            Box(
                Modifier
                    .width(54.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.textPrimary.copy(alpha = 0.55f)),
            )
            Spacer(Modifier.height(3.dp))
            Box(
                Modifier
                    .width(42.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.textTertiary.copy(alpha = 0.7f)),
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(7.dp)
                .size(14.dp)
                .clip(CircleShape)
                .background(palette.accent),
        )
    }
}

@Composable
private fun ThemeBuilder(
    draft: ThemePack,
    error: String?,
    controller: SpatialFocusController,
    onChange: (ThemePack) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
) {
    val palette = remember(draft) { draft.toPalette() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = if (draft.id.isBlank()) "New custom theme" else "Edit ${draft.name}",
                style = DeckTypography.headlineMedium,
                color = DeckColors.TextPrimary,
            )
            Text(
                text = "Image, palette, overlay, and geometry are stored together as one theme pack.",
                style = DeckTypography.labelMedium,
                color = DeckColors.TextTertiary,
            )
        }
        DeckButton(
            label = "Cancel",
            onClick = onCancel,
            controller = controller,
            focusId = "theme-builder-cancel",
            group = "theme-builder-actions",
            primary = false,
        )
        Spacer(Modifier.width(10.dp))
        DeckButton(
            label = "Save theme",
            onClick = onSave,
            controller = controller,
            focusId = "theme-builder-save",
            group = "theme-builder-actions",
            primary = true,
            icon = DeckIcon.Check,
        )
    }

    if (error != null) {
        Text(
            text = error,
            style = DeckTypography.bodySmall,
            color = DeckColors.Danger,
        )
    }

    CompositionLocalProvider(
        LocalDeckPalette provides palette,
        LocalDeckStyle provides draft.toStyle(),
    ) {
        ThemeBuilderPreview(draft)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "NAME",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
            BuilderTextField(
                value = draft.name,
                placeholder = "Theme name",
                controller = controller,
                focusId = "theme-builder-name",
                group = "theme-builder-name",
                onChange = { if (it.length <= ThemePack.MAX_NAME) onChange(draft.copy(name = it)) },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "DESCRIPTION",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
            BuilderTextField(
                value = draft.description,
                placeholder = "Short description (optional)",
                controller = controller,
                focusId = "theme-builder-description",
                group = "theme-builder-name",
                onChange = { if (it.length <= ThemePack.MAX_DESCRIPTION) onChange(draft.copy(description = it)) },
            )
        }
        Column(Modifier.width(230.dp)) {
            Text(
                text = "PACK AUTHOR",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
            BuilderTextField(
                value = draft.author,
                placeholder = "Your name (optional)",
                controller = controller,
                focusId = "theme-builder-author",
                group = "theme-builder-name",
                onChange = { if (it.length <= 64) onChange(draft.copy(author = it)) },
            )
        }
    }

    Text(
        text = "BACKGROUND SCENE",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Text(
        text = "Bundled scenes are original vector illustrations. Your own image is copied into app-private storage and included when you export the pack.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DeckArtwork.entries.forEach { artwork ->
            ArtworkOptionCard(
                artwork = artwork,
                selected = draft.artworkPath == null && draft.artwork == artwork,
                palette = palette,
                controller = controller,
                onClick = {
                    onChange(draft.copy(artwork = artwork, artworkPath = null))
                },
            )
        }
        ArtworkOptionCard(
            artwork = DeckArtwork.NONE,
            selected = draft.artworkPath != null,
            palette = palette,
            customImage = true,
            controller = controller,
            onClick = onPickImage,
        )
    }
    if (draft.artworkPath != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Using your own image",
                style = DeckTypography.bodySmall,
                color = DeckColors.Success,
                modifier = Modifier.weight(1f),
            )
            DeckChip(
                label = "Remove image",
                selected = false,
                onClick = onRemoveImage,
                controller = controller,
                focusId = "theme-builder-remove-image",
                group = "theme-builder-image",
            )
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DeckButton(
                label = "Use my image",
                onClick = onPickImage,
                controller = controller,
                focusId = "theme-builder-pick-image",
                group = "theme-builder-image",
                primary = false,
                icon = DeckIcon.Folder,
            )
            Text(
                text = "PNG, JPEG, or WebP · up to 24 MB and 8192 px",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
    }

    Text(
        text = "OVERLAY EFFECT",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Text(
        text = "The effect is layered over the scene, so you can keep petals, CRT lines, or station grids with your own background.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )
    val effects = DeckBackdropStyle.entries
    effects.chunked(3).forEachIndexed { rowIndex, row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { effect ->
                DeckChip(
                    label = BACKDROP_LABELS[effect] ?: effect.name,
                    selected = draft.backdrop == effect,
                    onClick = { onChange(draft.copy(backdrop = effect)) },
                    controller = controller,
                    focusId = "theme-effect-${effect.name.lowercase(Locale.US)}",
                    group = "theme-effects-$rowIndex",
                )
            }
        }
    }

    Text(
        text = "PALETTE",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Text(
        text = "Five authored colors. Surfaces, borders, secondary text, glows, and contrast text are derived automatically so the shell stays readable.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )
    ColorRow("Background", draft.background, BACKGROUND_SWATCHES, "background", controller) {
        onChange(draft.copy(background = it))
    }
    ColorRow("Surface", draft.surface, SURFACE_SWATCHES, "surface", controller) {
        onChange(draft.copy(surface = it))
    }
    ColorRow("Accent", draft.accent, ACCENT_SWATCHES, "accent", controller) {
        onChange(draft.copy(accent = it))
    }
    ColorRow("Secondary", draft.secondary, SECONDARY_SWATCHES, "secondary", controller) {
        onChange(draft.copy(secondary = it))
    }
    ColorRow("Text", draft.text, TEXT_SWATCHES, "text", controller) {
        onChange(draft.copy(text = it))
    }

    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        StepRow(
            label = "Scene dim",
            value = "${(draft.artworkScrim * 100).toInt()}%",
            controller = controller,
            focusIdPrefix = "theme-scrim",
            group = "theme-scrim",
            onMinus = {
                onChange(draft.copy(artworkScrim = (draft.artworkScrim - 0.05f).coerceAtLeast(0f)))
            },
            onPlus = {
                onChange(draft.copy(artworkScrim = (draft.artworkScrim + 0.05f).coerceAtMost(0.9f)))
            },
            modifier = Modifier.weight(1f),
        )
        StepRow(
            label = "Corner radius",
            value = "${draft.corner.value.toInt()} dp",
            controller = controller,
            focusIdPrefix = "theme-corner",
            group = "theme-corner",
            onMinus = {
                onChange(draft.copy(corner = (draft.corner - 2.dp).coerceAtLeast(4.dp)))
            },
            onPlus = {
                onChange(draft.copy(corner = (draft.corner + 2.dp).coerceAtMost(32.dp)))
            },
            modifier = Modifier.weight(1f),
        )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "Filled navigation selection",
                style = DeckTypography.titleSmall,
                color = DeckColors.TextPrimary,
            )
            Text(
                text = "Use the accent as a solid nav pill instead of an outline.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
        DeckToggle(
            checked = draft.navFilledSelection,
            onCheckedChange = { onChange(draft.copy(navFilledSelection = it)) },
            controller = controller,
            focusId = "theme-builder-nav-filled",
            group = "theme-builder-shape",
        )
    }

    Text(
        text = "ICON PACK WHEN APPLIED",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckIconStyle.entries.forEach { style ->
            DeckChip(
                label = style.label,
                selected = draft.iconStyle == style,
                onClick = { onChange(draft.copy(iconStyle = style)) },
                controller = controller,
                focusId = "theme-builder-icon-${style.key}",
                group = "theme-builder-icon",
            )
        }
        Spacer(Modifier.width(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(DeckIcon.Home, DeckIcon.Gamepad, DeckIcon.Spark, DeckIcon.Settings).forEach { icon ->
                DeckIcon(
                    icon = icon,
                    modifier = Modifier.size(20.dp),
                    tint = palette.textPrimary,
                    style = draft.iconStyle,
                )
            }
        }
    }

    Text(
        text = "BRAND EMBLEM",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
    )
    Text(
        text = "The Astra rocket-A mark, plus generic code-drawn controller, handheld, pad, joystick, monitor, or cartridge emblems for the header badge. No manufacturer logos or wordmarks are bundled.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeckBrand.entries.forEach { brand ->
            DeckChip(
                label = brand.label,
                selected = draft.brand == brand,
                onClick = { onChange(draft.copy(brand = brand)) },
                controller = controller,
                focusId = "theme-builder-brand-${brand.key}",
                group = "theme-builder-brand",
            )
        }
        Spacer(Modifier.width(6.dp))
        CompositionLocalProvider(LocalDeckPalette provides palette) {
            BrandEmblem(draft.brand, Modifier.size(34.dp))
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        DeckButton(
            label = "Save theme",
            onClick = onSave,
            controller = controller,
            focusId = "theme-builder-save-bottom",
            group = "theme-builder-actions-bottom",
            primary = true,
            icon = DeckIcon.Check,
        )
        Spacer(Modifier.width(10.dp))
        DeckButton(
            label = "Cancel",
            onClick = onCancel,
            controller = controller,
            focusId = "theme-builder-cancel-bottom",
            group = "theme-builder-actions-bottom",
            primary = false,
        )
        Spacer(Modifier.weight(1f))
        if (onDelete != null) {
            DeckButton(
                label = "Delete theme",
                onClick = onDelete,
                controller = controller,
                focusId = "theme-builder-delete",
                group = "theme-builder-actions-bottom",
                primary = false,
                danger = true,
                icon = DeckIcon.Trash,
            )
        }
    }
}

@Composable
private fun ThemeBuilderPreview(draft: ThemePack) {
    val palette = draft.toPalette()
    val shape = RoundedCornerShape((draft.corner + 8.dp).coerceAtMost(36.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(156.dp)
            .clip(shape)
            .background(palette.background)
            .border(1.dp, palette.strokeMedium, shape),
    ) {
        ThemeArtwork(draft.artwork, draft.artworkPath, Modifier.matchParentSize())
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.background.copy(alpha = draft.artworkScrim * 0.5f),
                            palette.background.copy(alpha = draft.artworkScrim * 0.75f),
                            palette.background.copy(alpha = (draft.artworkScrim + 0.16f).coerceAtMost(0.94f)),
                        ),
                    ),
                ),
        )
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    if (draft.brand == DeckBrand.NONE) {
                        AstraMark(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(6.dp),
                        )
                    } else {
                        BrandEmblem(draft.brand, Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "ASTRA",
                    style = DeckTypography.labelSmall,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "LIVE PREVIEW",
                    style = DeckTypography.labelSmall,
                    color = palette.accent,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "Your library, your look",
                style = DeckTypography.headlineSmall,
                color = palette.textPrimary,
            )
            Text(
                text = draft.name.ifBlank { "Untitled theme" },
                style = DeckTypography.labelSmall,
                color = palette.textSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surface1.copy(alpha = 0.88f))
                        .border(1.dp, palette.strokeMedium, RoundedCornerShape(8.dp)),
                )
                Box(
                    Modifier
                        .width(92.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Play",
                        style = DeckTypography.labelMedium,
                        color = palette.onAccent,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtworkOptionCard(
    artwork: DeckArtwork,
    selected: Boolean,
    palette: DeckPalette,
    controller: SpatialFocusController,
    customImage: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .width(128.dp)
            .height(76.dp)
            .deckFocusable(
                controller = controller,
                id = if (customImage) "theme-art-custom" else "theme-art-${artwork.key}",
                group = "theme-artwork",
                layer = FocusLayers.MAIN,
                cornerRadius = 10.dp,
                onClick = onClick,
            )
            .clip(shape)
            .background(palette.surface1)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.accent else palette.strokeMedium,
                shape = shape,
            ),
    ) {
        if (customImage) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(palette.secondary.copy(alpha = 0.28f), palette.surface1, palette.background),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DeckIcon(DeckIcon.Folder, Modifier.size(22.dp), palette.accent)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Your image",
                        style = DeckTypography.labelSmall,
                        color = palette.textPrimary,
                    )
                }
            }
        } else if (artwork == DeckArtwork.NONE) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(palette.accent.copy(alpha = 0.22f), palette.surface1, palette.background),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No scene",
                    style = DeckTypography.labelSmall,
                    color = palette.textSecondary,
                )
            }
        } else {
            ThemeArtwork(artwork, null, Modifier.matchParentSize())
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, palette.background.copy(alpha = 0.72f)),
                        ),
                    ),
            )
        }
        if (!customImage) {
            Text(
                text = artwork.label,
                style = DeckTypography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
                contentAlignment = Alignment.Center,
            ) {
                DeckIcon(DeckIcon.Check, Modifier.size(11.dp), palette.onAccent)
            }
        }
    }
}

@Composable
private fun ColorRow(
    label: String,
    value: Color,
    options: List<Color>,
    role: String,
    controller: SpatialFocusController,
    onChange: (Color) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(104.dp)) {
            Text(
                text = label,
                style = DeckTypography.titleSmall,
                color = DeckColors.TextPrimary,
            )
            Text(
                text = value.hexLabel(),
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
    Row(
        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
            options.forEachIndexed { index, swatch ->
                val selected = swatch.toArgb() == value.toArgb()
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .deckFocusable(
                            controller = controller,
                            id = "theme-color-$role-$index",
                            group = "theme-color-$role",
                            layer = FocusLayers.MAIN,
                            cornerRadius = 15.dp,
                            onClick = { onChange(swatch) },
                        )
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) {
                                DeckColors.Accent
                            } else {
                                DeckColors.StrokeMedium
                            },
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        DeckIcon(
                            icon = DeckIcon.Check,
                            modifier = Modifier.size(14.dp),
                            tint = if (swatch.luminance() > 0.55f) Color.Black else Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepRow(
    label: String,
    value: String,
    controller: SpatialFocusController,
    focusIdPrefix: String,
    group: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = DeckTypography.titleSmall,
                color = DeckColors.TextPrimary,
            )
            Text(
                text = value,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
        StepButton("−", "$focusIdPrefix-minus", group, controller, onMinus)
        Spacer(Modifier.width(8.dp))
        StepButton("+", "$focusIdPrefix-plus", group, controller, onPlus)
    }
}

@Composable
private fun StepButton(
    label: String,
    focusId: String,
    group: String,
    controller: SpatialFocusController,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = group,
                layer = FocusLayers.MAIN,
                cornerRadius = 10.dp,
                onClick = onClick,
            )
            .clip(RoundedCornerShape(10.dp))
            .background(DeckColors.Surface1)
            .border(1.dp, DeckColors.StrokeMedium, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = DeckTypography.titleMedium,
            color = DeckColors.TextPrimary,
        )
    }
}

@Composable
private fun BuilderTextField(
    value: String,
    placeholder: String,
    controller: SpatialFocusController,
    focusId: String,
    group: String,
    onChange: (String) -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = group,
                layer = FocusLayers.MAIN,
                cornerRadius = 10.dp,
                onClick = { },
            )
            .clip(shape)
            .background(DeckColors.Background.copy(alpha = 0.55f))
            .border(1.dp, DeckColors.StrokeMedium, shape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = DeckTypography.bodySmall.copy(color = DeckColors.TextPrimary),
            cursorBrush = SolidColor(DeckColors.Accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun Color.hexLabel(): String = String.format(Locale.US, "#%06X", toArgb() and 0xFFFFFF)
