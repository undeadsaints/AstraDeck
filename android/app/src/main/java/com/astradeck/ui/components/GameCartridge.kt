package com.astradeck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.model.Game
import com.astradeck.ui.theme.DeckColors

/**
 * Platform-aware cartridge silhouettes. Aspect ratios follow the real media:
 * NES 120x133 mm (near-square, portrait label), SNES 136x88 mm (wide and low),
 * N64 89x116 mm, Genesis 0.79, Game Boy 57x65 mm, GBA 57x33 mm. Shapes are
 * original drawings inspired by those proportions and material language, not
 * replicas. No manufacturer wordmark, logo, or label artwork is reproduced.
 * Box art is only ever the user's cached, scraped cover.
 */
fun cartridgeAspectFor(game: Game): Float = kindFor(game).aspect

private enum class CartridgeKind(val aspect: Float) {
    NES(0.90f),
    SNES(1.55f),
    N64(0.77f),
    GENESIS(0.79f),
    GAME_BOY(0.88f),
    GBA(1.72f),
    DS(1.06f),
    DISC(0.80f),
    GENERIC(0.68f),
}

private data class LabelBox(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val corner: Float,
)

private data class CartridgeMaterials(
    val shell: Color,
    val shellLight: Color,
    val shellDark: Color,
    val recess: Color,
    val detail: Color,
    val accent: Color,
)

private fun kindFor(game: Game): CartridgeKind = when (game.romPlatformKey) {
    "nes" -> CartridgeKind.NES
    "snes" -> CartridgeKind.SNES
    "n64" -> CartridgeKind.N64
    "genesis" -> CartridgeKind.GENESIS
    "gb" -> CartridgeKind.GAME_BOY
    "gba" -> CartridgeKind.GBA
    "nds" -> CartridgeKind.DS
    "ps1", "psp", "gamecube", "wii", "gcwii" -> CartridgeKind.DISC
    else -> CartridgeKind.GENERIC
}

private fun labelBox(kind: CartridgeKind): LabelBox = when (kind) {
    // NES labels are portrait (the real label is about 55x97 mm on a 120x133
    // mm shell); SNES labels are landscape on a much wider, lower shell.
    CartridgeKind.NES -> LabelBox(0.255f, 0.145f, 0.49f, 0.66f, 0.028f)
    CartridgeKind.SNES -> LabelBox(0.075f, 0.19f, 0.85f, 0.49f, 0.035f)
    CartridgeKind.N64 -> LabelBox(0.105f, 0.135f, 0.79f, 0.625f, 0.045f)
    CartridgeKind.GENESIS -> LabelBox(0.10f, 0.145f, 0.80f, 0.585f, 0.025f)
    CartridgeKind.GAME_BOY -> LabelBox(0.12f, 0.12f, 0.76f, 0.58f, 0.045f)
    CartridgeKind.GBA -> LabelBox(0.075f, 0.15f, 0.85f, 0.57f, 0.045f)
    CartridgeKind.DS -> LabelBox(0.10f, 0.13f, 0.80f, 0.60f, 0.035f)
    CartridgeKind.DISC -> LabelBox(0.10f, 0.13f, 0.80f, 0.60f, 0.025f)
    CartridgeKind.GENERIC -> LabelBox(0.085f, 0.125f, 0.83f, 0.645f, 0.035f)
}

private fun materialsFor(
    kind: CartridgeKind,
    surface1: Color,
    surface2: Color,
    background: Color,
    strokeMedium: Color,
    accent: Color,
    secondary: Color,
): CartridgeMaterials = when (kind) {
    CartridgeKind.NES -> CartridgeMaterials(
        shell = Color(0xFFC3C0B5),
        shellLight = Color(0xFFDBD8CD),
        shellDark = Color(0xFF8C897F),
        recess = Color(0xFF262521),
        detail = Color(0xFFF0EEE6),
        accent = Color(0xFF9C998F),
    )
    CartridgeKind.SNES -> CartridgeMaterials(
        // North American shells are neutral grey. The purple belongs to the
        // console's power/reset switches, not the cartridge face.
        shell = Color(0xFFC9C6BD),
        shellLight = Color(0xFFE3E0D7),
        shellDark = Color(0xFF949187),
        recess = Color(0xFF26251F),
        detail = Color(0xFFEDEAE1),
        accent = Color(0xFF6F6C63),
    )
    CartridgeKind.N64 -> CartridgeMaterials(
        shell = Color(0xFF36363C),
        shellLight = Color(0xFF515159),
        shellDark = Color(0xFF202024),
        recess = Color(0xFF141417),
        detail = Color(0xFF9B9BA4),
        accent = Color(0xFF4A4A53),
    )
    CartridgeKind.GENESIS -> CartridgeMaterials(
        shell = Color(0xFF1D1D21),
        shellLight = Color(0xFF35353C),
        shellDark = Color(0xFF0F0F12),
        recess = Color(0xFF18181C),
        detail = Color(0xFFC9C9D1),
        accent = Color(0xFF8E2E35),
    )
    CartridgeKind.GAME_BOY -> CartridgeMaterials(
        shell = Color(0xFFB9B8B2),
        shellLight = Color(0xFFD8D7D0),
        shellDark = Color(0xFF82817B),
        recess = Color(0xFF25241F),
        detail = Color(0xFFEFEEE7),
        accent = Color(0xFF625176),
    )
    CartridgeKind.GBA -> CartridgeMaterials(
        shell = Color(0xFF51437B),
        shellLight = Color(0xFF7361A5),
        shellDark = Color(0xFF332A50),
        recess = Color(0xFF1B1729),
        detail = Color(0xFFE7E0F7),
        accent = Color(0xFF8B77C4),
    )
    CartridgeKind.DS -> CartridgeMaterials(
        shell = Color(0xFF2C2C31),
        shellLight = Color(0xFF46464D),
        shellDark = Color(0xFF1A1A1E),
        recess = Color(0xFF121215),
        detail = Color(0xFFC8C8D1),
        accent = Color(0xFF6C7A8E),
    )
    CartridgeKind.DISC -> CartridgeMaterials(
        shell = Color(0xFF232326),
        shellLight = Color(0xFF3C3C42),
        shellDark = Color(0xFF111113),
        recess = Color(0xFF0D0D0F),
        detail = Color(0xFFD6D6DE),
        accent = Color(0xFF7C8794),
    )
    CartridgeKind.GENERIC -> CartridgeMaterials(
        shell = lerp(surface1, background, 0.34f),
        shellLight = lerp(surface2, Color.White, 0.045f),
        shellDark = lerp(surface1, background, 0.58f),
        recess = background,
        detail = strokeMedium,
        accent = accent,
    )
}

@Composable
fun GameCartridge(
    game: Game,
    modifier: Modifier = Modifier,
    tilt: Float = 0f,
    statusBadge: Boolean = false,
    resumeSavedAtMs: Long? = null,
) {
    val kind = remember(game.romPlatformKey) { kindFor(game) }
    val materials = materialsFor(
        kind = kind,
        surface1 = DeckColors.Surface1,
        surface2 = DeckColors.Surface2,
        background = DeckColors.Background,
        strokeMedium = DeckColors.StrokeMedium,
        accent = DeckColors.Accent,
        secondary = DeckColors.Secondary,
    )

    BoxWithConstraints(
        modifier = modifier.graphicsLayer { rotationZ = tilt },
        contentAlignment = Alignment.Center,
    ) {
        val aspect = kind.aspect
        val width = if (maxHeight.value.isFinite()) {
            minOf(maxWidth, maxHeight * aspect)
        } else {
            maxWidth
        }
        val height = width / aspect
        val shellShape = RoundedCornerShape(width * 0.06f)

        Box(
            modifier = Modifier
                .size(width, height)
                .shadow(elevation = 14.dp, shape = shellShape, clip = false),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCartridgeBody(kind, materials, game)
            }

            val box = labelBox(kind)
            val labelShape = RoundedCornerShape(width * box.corner)
            Box(
                modifier = Modifier
                    .offset(x = width * box.x, y = height * box.y)
                    .size(width * box.width, height * box.height)
                    .clip(labelShape)
                    .background(materials.recess)
                    .border(1.dp, Color.Black.copy(alpha = 0.32f), labelShape),
            ) {
                CartridgeLabel(
                    game = game,
                    modifier = Modifier.fillMaxSize(),
                )
                // A restrained sheen keeps the label readable as printed media
                // rather than a flat screen.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.07f),
                                0.24f to Color.Transparent,
                                0.76f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.22f),
                            ),
                        ),
                )
            }

            Canvas(Modifier.fillMaxSize()) {
                drawCartridgeTrim(kind, materials, game)
            }

            if (statusBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = width * 0.055f, bottom = height * 0.045f)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(DeckColors.Surface2.copy(alpha = 0.96f))
                        .border(
                            width = 1.dp,
                            color = if (game.installed) {
                                DeckColors.Success.copy(alpha = 0.52f)
                            } else {
                                DeckColors.StrokeMedium
                            },
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    DeckIcon(
                        icon = if (game.installed) DeckIcon.Check else DeckIcon.Download,
                        modifier = Modifier.size(10.dp),
                        tint = if (game.installed) DeckColors.Success else DeckColors.TextSecondary,
                    )
                }
            }

            if (resumeSavedAtMs != null) {
                ResumeBadge(
                    savedAtMs = resumeSavedAtMs,
                    compact = true,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = width * 0.055f, bottom = height * 0.045f),
                )
            }
        }
    }
}

/**
 * Tiny cartridge used by the spotlight rail. The shell is still drawn in code;
 * the label follows the same rule as the full cartridge: cached box art or the
 * game's name, never a procedural cover.
 */
@Composable
fun MiniCartridge(
    game: Game,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val kind = remember(game.romPlatformKey) { kindFor(game) }
    val materials = materialsFor(
        kind = kind,
        surface1 = DeckColors.Surface1,
        surface2 = DeckColors.Surface2,
        background = DeckColors.Background,
        strokeMedium = DeckColors.StrokeMedium,
        accent = DeckColors.Accent,
        secondary = DeckColors.Secondary,
    )
    val accent = DeckColors.Accent
    val strokeMedium = DeckColors.StrokeMedium
    val strokeStrong = DeckColors.StrokeStrong
    val box = remember(kind) { labelBox(kind) }

    BoxWithConstraints(modifier) {
        val width = maxWidth
        val height = maxHeight
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val corner = w * 0.10f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            lerp(materials.shellLight, materials.shell, 0.30f),
                            lerp(materials.shell, materials.shellDark, 0.42f),
                        ),
                    ),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(corner, corner),
                )
                drawRoundRect(
                    color = if (selected) accent.copy(alpha = 0.9f) else strokeMedium,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = if (selected) 1.6.dp.toPx() else 1.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.30f),
                    topLeft = Offset(w * box.x, h * box.y),
                    size = Size(w * box.width, h * box.height),
                    cornerRadius = CornerRadius(w * box.corner),
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.10f),
                    start = Offset(w * 0.20f, h * 0.035f),
                    end = Offset(w * 0.80f, h * 0.035f),
                    strokeWidth = 1.dp.toPx(),
                )
                drawRoundRect(
                    color = if (selected) accent else strokeStrong,
                    topLeft = Offset(w * 0.34f, h * 0.88f),
                    size = Size(w * 0.32f, h * 0.035f),
                    cornerRadius = CornerRadius(w * 0.02f),
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = width * box.x, y = height * box.y)
                    .size(width * box.width, height * box.height)
                    .clip(RoundedCornerShape(width * box.corner)),
            ) {
                CartridgeLabel(
                    game = game,
                    modifier = Modifier.fillMaxSize(),
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun CartridgeLabel(
    game: Game,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val path = LocalBoxArtPaths.current[game.id]
    val maxDimension = if (compact) 128 else 540
    var cover by remember(path, maxDimension) {
        mutableStateOf(path?.let { BoxArtBitmapCache.peek(it, maxDimension) })
    }
    LaunchedEffect(path, maxDimension) {
        if (path != null && cover == null) {
            cover = BoxArtBitmapCache.load(path, maxDimension)
        }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        val bitmap = cover
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            CartridgeTitleLabel(
                game = game,
                compact = compact,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * A title-only label for ROMs without cached box art. This intentionally
 * bypasses the procedural GameArt composition: the cartridge shows the game's
 * name on a printed-looking tinted label instead of invented artwork.
 */
@Composable
private fun CartridgeTitleLabel(
    game: Game,
    compact: Boolean,
    modifier: Modifier,
) {
    val base = game.palette.getOrElse(0) { DeckColors.Accent }
    val deep = game.palette.getOrElse(1) { DeckColors.Secondary }
    val paper = Brush.linearGradient(
        listOf(
            lerp(base, Color(0xFF101217), 0.64f),
            lerp(deep, Color(0xFF07080B), 0.74f),
        ),
    )

    BoxWithConstraints(
        modifier = modifier.background(paper),
        contentAlignment = Alignment.Center,
    ) {
        val titleSize = (maxWidth.value * 0.125f)
            .coerceIn(if (compact) 5.5f else 8.5f, if (compact) 9f else 26f)
        val maxLines = when {
            compact -> 2
            maxWidth > maxHeight * 1.45f -> 2
            else -> 3
        }
        Text(
            text = game.title,
            color = Color(0xFFF8F5EC),
            style = TextStyle(
                fontSize = titleSize.sp,
                lineHeight = (titleSize * 1.08f).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.15.sp,
                textAlign = TextAlign.Center,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.55f),
                    offset = Offset(0f, 1.4f),
                    blurRadius = 2.5f,
                ),
            ),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = maxWidth * 0.075f,
                vertical = maxHeight * 0.06f,
            ),
        )
    }
}

private fun DrawScope.drawCartridgeBody(
    kind: CartridgeKind,
    m: CartridgeMaterials,
    game: Game,
) {
    val w = size.width
    val h = size.height
    val corner = when (kind) {
        CartridgeKind.NES -> w * 0.035f
        CartridgeKind.SNES -> w * 0.055f
        CartridgeKind.N64 -> w * 0.10f
        CartridgeKind.GENESIS -> w * 0.03f
        CartridgeKind.GAME_BOY -> w * 0.06f
        CartridgeKind.GBA -> w * 0.075f
        CartridgeKind.DS -> w * 0.05f
        CartridgeKind.DISC -> w * 0.035f
        CartridgeKind.GENERIC -> w * 0.075f
    }
    val radius = CornerRadius(corner, corner)
    val shellBrush = Brush.linearGradient(
        colors = listOf(m.shellLight, m.shell, m.shellDark),
        start = Offset(0f, 0f),
        end = Offset(w, h),
    )
    // The NES shell has stepped-in lower corners; the SNES shell has a raised
    // center deck between lower shoulders. Everything else is a rounded rect.
    val shellPath = when (kind) {
        CartridgeKind.NES -> nesSilhouette(w, h)
        CartridgeKind.SNES -> snesSilhouette(w, h)
        else -> null
    }

    if (shellPath != null) {
        drawPath(brush = shellBrush, path = shellPath)
    } else {
        drawRoundRect(
            brush = shellBrush,
            size = Size(w, h),
            cornerRadius = radius,
        )
    }

    when (kind) {
        CartridgeKind.NES -> drawNesBody(w, h, m, radius)
        CartridgeKind.SNES -> drawSnesBody(w, h, m, radius)
        CartridgeKind.N64 -> drawN64Body(w, h, m, radius)
        CartridgeKind.GENESIS -> drawGenesisBody(w, h, m, radius)
        CartridgeKind.GAME_BOY -> drawGameBoyBody(w, h, m, radius)
        CartridgeKind.GBA -> drawGbaBody(w, h, m, radius)
        CartridgeKind.DS -> drawDsBody(w, h, m, radius)
        CartridgeKind.DISC -> drawDiscBody(w, h, m, radius)
        CartridgeKind.GENERIC -> drawGenericBody(w, h, m, radius)
    }

    // A shared lower contact edge keeps every shell grounded.
    val contactInset = if (kind == CartridgeKind.NES) 0.115f else 0.07f
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.26f),
        topLeft = Offset(w * contactInset, h * 0.955f),
        size = Size(w * (1f - contactInset * 2f), h * 0.028f),
        cornerRadius = CornerRadius(w * 0.008f),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.10f),
        start = Offset(w * (contactInset + 0.03f), h * 0.952f),
        end = Offset(w * (1f - contactInset - 0.03f), h * 0.952f),
        strokeWidth = 1.dp.toPx(),
    )

    // Outer bevel, drawn last so it stays crisp over the material texture.
    if (shellPath != null) {
        drawPath(
            color = Color.White.copy(alpha = 0.10f),
            path = shellPath,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawPath(
            color = Color.Black.copy(alpha = 0.20f),
            path = shellPath,
            style = Stroke(width = 0.8.dp.toPx()),
        )
    } else {
        drawRoundRect(
            color = Color.White.copy(alpha = 0.10f),
            size = Size(w, h),
            cornerRadius = radius,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.34f),
            topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
            size = Size(w - 1.dp.toPx(), h - 1.dp.toPx()),
            cornerRadius = radius,
            style = Stroke(width = 0.8.dp.toPx()),
        )
    }
}

/**
 * Front silhouette of an NES Game Pak: full-width shoulders with the lower
 * third stepping in, matching the real 120x133 mm shell. Coordinates are
 * normalized to the draw size.
 */
private fun nesSilhouette(w: Float, h: Float): Path {
    val path = Path()
    val topRadius = w * 0.035f
    val footInset = w * 0.052f
    val stepY = h * 0.845f
    val stepRadius = w * 0.018f
    val bottomRadius = w * 0.035f

    path.moveTo(topRadius, 0f)
    path.lineTo(w - topRadius, 0f)
    path.quadraticTo(w, 0f, w, topRadius)
    path.lineTo(w, stepY - stepRadius)
    path.quadraticTo(w, stepY, w - stepRadius, stepY)
    path.lineTo(w - footInset, stepY)
    path.lineTo(w - footInset, h - bottomRadius)
    path.quadraticTo(w - footInset, h, w - footInset - bottomRadius, h)
    path.lineTo(footInset + bottomRadius, h)
    path.quadraticTo(footInset, h, footInset, h - bottomRadius)
    path.lineTo(footInset, stepY)
    path.lineTo(stepRadius, stepY)
    path.quadraticTo(0f, stepY, 0f, stepY - stepRadius)
    path.lineTo(0f, topRadius)
    path.quadraticTo(0f, 0f, topRadius, 0f)
    path.close()
    return path
}

/**
 * Front silhouette of a North American SNES Game Pak (136x88 mm). The center
 * deck sits about 7% higher than the shoulders, which is the shell's most
 * recognizable cue after its wide proportions.
 */
private fun snesSilhouette(w: Float, h: Float): Path {
    val path = Path()
    val bottomRadius = w * 0.028f
    path.moveTo(w * 0.05f, h * 0.11f)
    path.quadraticTo(w * 0.18f, h * 0.095f, w * 0.22f, h * 0.045f)
    path.quadraticTo(w * 0.25f, h * 0.02f, w * 0.30f, h * 0.02f)
    path.lineTo(w * 0.70f, h * 0.02f)
    path.quadraticTo(w * 0.75f, h * 0.02f, w * 0.78f, h * 0.045f)
    path.quadraticTo(w * 0.82f, h * 0.095f, w * 0.95f, h * 0.11f)
    path.quadraticTo(w, h * 0.115f, w, h * 0.15f)
    path.lineTo(w, h - bottomRadius)
    path.quadraticTo(w, h, w - bottomRadius, h)
    path.lineTo(bottomRadius, h)
    path.quadraticTo(0f, h, 0f, h - bottomRadius)
    path.lineTo(0f, h * 0.15f)
    path.quadraticTo(0f, h * 0.115f, w * 0.05f, h * 0.11f)
    path.close()
    return path
}

private fun DrawScope.drawNesBody(
    w: Float,
    h: Float,
    m: CartridgeMaterials,
    radius: CornerRadius,
) {
    // A shallow top deck and seam above the portrait label well.
    drawRoundRect(
        color = lerp(m.shell, m.shellLight, 0.34f),
        topLeft = Offset(w * 0.055f, h * 0.03f),
        size = Size(w * 0.89f, h * 0.055f),
        cornerRadius = CornerRadius(w * 0.014f),
    )
    drawLine(
        color = Color.Black.copy(alpha = 0.16f),
        start = Offset(w * 0.06f, h * 0.095f),
        end = Offset(w * 0.94f, h * 0.095f),
        strokeWidth = 1.dp.toPx(),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.10f),
        start = Offset(w * 0.08f, h * 0.102f),
        end = Offset(w * 0.92f, h * 0.102f),
        strokeWidth = 1.dp.toPx(),
    )
    // Two small molded notches in the top lip.
    listOf(0.14f, 0.86f).forEach { x ->
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.10f),
            topLeft = Offset(w * (x - 0.022f), h * 0.012f),
            size = Size(w * 0.044f, h * 0.014f),
            cornerRadius = CornerRadius(w * 0.005f),
        )
    }

    // Recessed portrait label, then the wide ribbed grip below it. This is
    // what separates an NES pak from a Famicom or disc case.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.36f),
        topLeft = Offset(w * 0.243f, h * 0.132f),
        size = Size(w * 0.514f, h * 0.688f),
        cornerRadius = CornerRadius(w * 0.032f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.16f),
        topLeft = Offset(w * 0.073f, h * 0.838f),
        size = Size(w * 0.854f, h * 0.116f),
        cornerRadius = CornerRadius(w * 0.014f),
    )
    repeat(18) { index ->
        val x = w * (0.083f + index * 0.0468f)
        drawRoundRect(
            color = m.detail.copy(alpha = 0.28f),
            topLeft = Offset(x, h * 0.851f),
            size = Size(w * 0.016f, h * 0.09f),
            cornerRadius = CornerRadius(w * 0.006f),
        )
    }
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(w * 0.437f, h * 0.946f),
        size = Size(w * 0.126f, h * 0.03f),
        cornerRadius = CornerRadius(w * 0.008f),
    )
    // Side seams and a quiet top highlight.
    listOf(0.055f, 0.945f).forEach { x ->
        drawLine(
            color = Color.Black.copy(alpha = 0.10f),
            start = Offset(w * x, h * 0.12f),
            end = Offset(w * x, h * 0.83f),
            strokeWidth = 1.dp.toPx(),
        )
    }
    drawLine(
        color = Color.White.copy(alpha = 0.14f),
        start = Offset(w * 0.12f, h * 0.008f),
        end = Offset(w * 0.88f, h * 0.008f),
        strokeWidth = 1.dp.toPx(),
    )
}

private fun DrawScope.drawSnesBody(
    w: Float,
    h: Float,
    m: CartridgeMaterials,
    radius: CornerRadius,
) {
    // Flat top face inside the raised center deck.
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(lerp(m.shell, m.shellLight, 0.5f), m.shell),
            startY = h * 0.02f,
            endY = h * 0.12f,
        ),
        topLeft = Offset(w * 0.235f, h * 0.035f),
        size = Size(w * 0.53f, h * 0.075f),
        cornerRadius = CornerRadius(h * 0.022f),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.16f),
        start = Offset(w * 0.27f, h * 0.04f),
        end = Offset(w * 0.73f, h * 0.04f),
        strokeWidth = 1.dp.toPx(),
    )
    drawLine(
        color = Color.Black.copy(alpha = 0.12f),
        start = Offset(w * 0.20f, h * 0.108f),
        end = Offset(w * 0.80f, h * 0.108f),
        strokeWidth = 1.dp.toPx(),
    )

    // Two screw bosses beside the label, present on the real shell.
    listOf(0.042f, 0.958f).forEach { x ->
        drawCircle(
            color = Color.Black.copy(alpha = 0.30f),
            radius = w * 0.009f,
            center = Offset(w * x, h * 0.205f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.16f),
            radius = w * 0.009f,
            center = Offset(w * (x - 0.0015f), h * 0.203f),
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.42f),
            radius = w * 0.0035f,
            center = Offset(w * x, h * 0.205f),
        )
    }

    // Deep landscape label well.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(w * 0.062f, h * 0.177f),
        size = Size(w * 0.876f, h * 0.516f),
        cornerRadius = CornerRadius(w * 0.026f),
    )

    // The front drops to a broad lower lip with a shadowed groove.
    drawRoundRect(
        color = Color.White.copy(alpha = 0.07f),
        topLeft = Offset(w * 0.045f, h * 0.705f),
        size = Size(w * 0.91f, h * 0.075f),
        cornerRadius = CornerRadius(w * 0.018f),
    )
    drawLine(
        color = Color.Black.copy(alpha = 0.20f),
        start = Offset(w * 0.05f, h * 0.785f),
        end = Offset(w * 0.95f, h * 0.785f),
        strokeWidth = 1.5.dp.toPx(),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.13f),
        topLeft = Offset(w * 0.06f, h * 0.80f),
        size = Size(w * 0.88f, h * 0.145f),
        cornerRadius = CornerRadius(w * 0.02f),
    )

    // Ribbed end caps, visible at the left and right edges.
    listOf(0.025f, 0.975f).forEach { x ->
        repeat(4) { index ->
            val dx = w * (x + (if (x < 0.5f) index * 0.012f else -index * 0.012f))
            drawLine(
                color = Color.Black.copy(alpha = 0.16f),
                start = Offset(dx, h * 0.22f),
                end = Offset(dx, h * 0.78f),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
    // A small molded center mark above the bottom edge.
    drawRoundRect(
        color = m.detail.copy(alpha = 0.10f),
        topLeft = Offset(w * 0.44f, h * 0.925f),
        size = Size(w * 0.12f, h * 0.012f),
        cornerRadius = CornerRadius(w * 0.006f),
    )
}

private fun DrawScope.drawN64Body(
    w: Float,
    h: Float,
    m: CartridgeMaterials,
    radius: CornerRadius,
) {
    // Rounded top hump.
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(m.shellLight, m.shell),
            startY = h * 0.015f,
            endY = h * 0.12f,
        ),
        topLeft = Offset(w * 0.17f, h * 0.015f),
        size = Size(w * 0.66f, h * 0.105f),
        cornerRadius = CornerRadius(w * 0.05f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.18f),
        topLeft = Offset(w * 0.19f, h * 0.108f),
        size = Size(w * 0.62f, h * 0.008f),
        cornerRadius = CornerRadius(w * 0.004f),
    )

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.38f),
        topLeft = Offset(w * 0.098f, h * 0.128f),
        size = Size(w * 0.804f, h * 0.646f),
        cornerRadius = CornerRadius(w * 0.042f),
    )

    // Long side grips.
    listOf(0.035f, 0.925f).forEach { x ->
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.22f),
            topLeft = Offset(w * x, h * 0.23f),
            size = Size(w * 0.04f, h * 0.47f),
            cornerRadius = CornerRadius(w * 0.018f),
        )
        repeat(4) { index ->
            val y = h * (0.27f + index * 0.095f)
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(w * (x + 0.008f), y),
                end = Offset(w * (x + 0.032f), y),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }

    // Vented lower grip.
    repeat(5) { index ->
        val y = h * (0.812f + index * 0.022f)
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.20f),
            topLeft = Offset(w * 0.16f, y),
            size = Size(w * 0.68f, h * 0.009f),
            cornerRadius = CornerRadius(w * 0.004f),
        )
    }
    drawRoundRect(
        color = m.shellLight.copy(alpha = 0.38f),
        topLeft = Offset(w * 0.43f, h * 0.943f),
        size = Size(w * 0.14f, h * 0.03f),
        cornerRadius = CornerRadius(w * 0.01f),
    )
}

private fun DrawScope.drawGenesisBody(
    w: Float,
    h: Float,
    m: CartridgeMaterials,
    radius: CornerRadius,
) {
    // Angular top bevel and the red identity stripe.
    drawRoundRect(
        color = lerp(m.shell, m.shellLight, 0.34f),
        topLeft = Offset(w * 0.055f, h * 0.028f),
        size = Size(w * 0.89f, h * 0.058f),
        cornerRadius = CornerRadius(w * 0.012f),
    )
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(
                m.accent.copy(alpha = 0.55f),
                m.accent,
                m.accent.copy(alpha = 0.55f),
            ),
        ),
        topLeft = Offset(w * 0.065f, h * 0.092f),
        size = Size(w * 0.87f, h * 0.022f),
    )
    drawLine(
        color = Color.Black.copy(alpha = 0.30f),
        start = Offset(w * 0.06f, h * 0.13f),
        end = Offset(w * 0.94f, h * 0.13f),
        strokeWidth = 1.dp.toPx(),
    )

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.42f),
        topLeft = Offset(w * 0.09f, h * 0.14f),
        size = Size(w * 0.82f, h * 0.60f),
        cornerRadius = CornerRadius(w * 0.022f),
    )

    // Vertical grip ribs across the lower shell.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(w * 0.08f, h * 0.79f),
        size = Size(w * 0.84f, h * 0.14f),
        cornerRadius = CornerRadius(w * 0.018f),
    )
    repeat(8) { index ->
        val x = w * (0.16f + index * 0.086f)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.055f),
            topLeft = Offset(x, h * 0.812f),
            size = Size(w * 0.012f, h * 0.096f),
            cornerRadius = CornerRadius(w * 0.005f),
        )
    }
    // Chamfer highlights.
    drawLine(
        color = Color.White.copy(alpha = 0.12f),
        start = Offset(w * 0.06f, h * 0.045f),
        end = Offset(w * 0.16f, h * 0.012f),
        strokeWidth = 1.dp.toPx(),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.08f),
        start = Offset(w * 0.84f, h * 0.012f),
        end = Offset(w * 0.94f, h * 0.045f),
        strokeWidth = 1.dp.toPx(),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(w * 0.44f, h * 0.945f),
        size = Size(w * 0.12f, h * 0.028f),
        cornerRadius = CornerRadius(w * 0.009f),
    )
}

private fun DrawScope.drawGameBoyBody(
    w: Float,
    h: Float,
    m: CartridgeMaterials,
    radius: CornerRadius,
) {
    // Top notch and shoulder seams.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.20f),
        topLeft = Offset(w * 0.43f, 0f),
        size = Size(w * 0.14f, h * 0.045f),
        cornerRadius = CornerRadius(w * 0.018f),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.16f),
        start = Offset(w * 0.17f, h * 0.012f),
        end = Offset(w * 0.83f, h * 0.012f),
        strokeWidth = 1.dp.toPx(),
    )

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(w * 0.105f, h * 0.108f),
        size = Size(w * 0.79f, h * 0.612f),
        cornerRadius = CornerRadius(w * 0.042f),
    )

    // Side grooves and the lower grip band.
    listOf(0.065f, 0.935f).forEach { x ->
        drawLine(
            color = Color.Black.copy(alpha = 0.18f),
            start = Offset(w * x, h * 0.16f),
            end = Offset(w * x, h * 0.80f),
            strokeWidth = w * 0.012f,
        )
    }
    repeat(4) { index ->
        val y = h * (0.815f + index * 0.028f)
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.18f),
            topLeft = Offset(w * 0.15f, y),
            size = Size(w * 0.70f, h * 0.011f),
            cornerRadius = CornerRadius(w * 0.005f),
        )
    }
    drawRoundRect(
        color = Color.White.copy(alpha = 0.09f),
        topLeft = Offset(w * 0.18f, h * 0.795f),
        size = Size(w * 0.64f, h * 0.008f),
        cornerRadius = CornerRadius(w * 0.004f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(w * 0.44f, h * 0.944f),
        size = Size(w * 0.12f, h * 0.026f),
        cornerRadius = CornerRadius(w * 0.009f),
    )
}

private fun DrawScope.drawGbaBody(
    w: Float,
    h: Float,
    m: CartridgeMaterials,
    radius: CornerRadius,
) {
    // Compact landscape shell with a broad label and thumb grips.
    drawRoundRect(
        color = Color.White.copy(alpha = 0.10f),
        topLeft = Offset(w * 0.10f, h * 0.025f),
        size = Size(w * 0.80f, h * 0.014f),
        cornerRadius = CornerRadius(w * 0.007f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.30f),
        topLeft = Offset(w * 0.068f, h * 0.138f),
        size = Size(w * 0.864f, h * 0.594f),
        cornerRadius = CornerRadius(w * 0.042f),
    )

    listOf(0.018f, 0.952f).forEach { x ->
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.18f),
            topLeft = Offset(w * x, h * 0.28f),
            size = Size(w * 0.028f, h * 0.34f),
            cornerRadius = CornerRadius(w * 0.01f),
        )
        repeat(3) { index ->
            val y = h * (0.32f + index * 0.085f)
            drawLine(
                color = m.detail.copy(alpha = 0.22f),
                start = Offset(w * (x + 0.007f), y),
                end = Offset(w * (x + 0.021f), y),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }

    // Bottom connector strip and two alignment notches.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(w * 0.06f, h * 0.82f),
        size = Size(w * 0.88f, h * 0.115f),
        cornerRadius = CornerRadius(w * 0.018f),
    )
    repeat(6) { index ->
        val x = w * (0.28f + index * 0.088f)
        drawLine(
            color = m.detail.copy(alpha = 0.18f),
            start = Offset(x, h * 0.84f),
            end = Offset(x, h * 0.912f),
            strokeWidth = w * 0.008f,
        )
    }
}

private fun DrawScope.drawDsBody(
    w: Float,
    h: Float,
    m: CartridgeMaterials,
    radius: CornerRadius,
) {
    drawRoundRect(
        color = Color.White.copy(alpha = 0.08f),
        topLeft = Offset(w * 0.13f, h * 0.025f),
        size = Size(w * 0.74f, h * 0.012f),
        cornerRadius = CornerRadius(w * 0.006f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.40f),
        topLeft = Offset(w * 0.092f, h * 0.118f),
        size = Size(w * 0.816f, h * 0.62f),
        cornerRadius = CornerRadius(w * 0.032f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.20f),
        topLeft = Offset(w * 0.12f, h * 0.80f),
        size = Size(w * 0.76f, h * 0.12f),
        cornerRadius = CornerRadius(w * 0.016f),
    )
    repeat(4) { index ->
        val y = h * (0.818f + index * 0.023f)
        drawLine(
            color = m.detail.copy(alpha = 0.16f),
            start = Offset(w * 0.17f, y),
            end = Offset(w * 0.83f, y),
            strokeWidth = 1.dp.toPx(),
        )
    }
    drawRoundRect(
        color = m.accent.copy(alpha = 0.65f),
        topLeft = Offset(w * 0.44f, h * 0.946f),
        size = Size(w * 0.12f, h * 0.024f),
        cornerRadius = CornerRadius(w * 0.008f),
    )
}

private fun DrawScope.drawDiscBody(
    w: Float,
    h: Float,
    m: CartridgeMaterials,
    radius: CornerRadius,
) {
    // Disc media gets a sleeve-like shell with a quiet concentric ring.
    drawCircle(
        color = Color.White.copy(alpha = 0.035f),
        radius = minOf(w, h) * 0.43f,
        center = Offset(w * 0.5f, h * 0.55f),
        style = Stroke(width = 1.dp.toPx()),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.055f),
        radius = minOf(w, h) * 0.36f,
        center = Offset(w * 0.5f, h * 0.55f),
        style = Stroke(width = 1.dp.toPx()),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(w * 0.09f, h * 0.118f),
        size = Size(w * 0.82f, h * 0.624f),
        cornerRadius = CornerRadius(w * 0.02f),
    )
    // Spine line and sleeve lip.
    drawLine(
        color = Color.White.copy(alpha = 0.08f),
        start = Offset(w * 0.045f, h * 0.16f),
        end = Offset(w * 0.045f, h * 0.85f),
        strokeWidth = 1.dp.toPx(),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(w * 0.08f, h * 0.80f),
        size = Size(w * 0.84f, h * 0.13f),
        cornerRadius = CornerRadius(w * 0.014f),
    )
    repeat(4) { index ->
        val x = w * (0.16f + index * 0.17f)
        drawLine(
            color = m.detail.copy(alpha = 0.14f),
            start = Offset(x, h * 0.82f),
            end = Offset(x, h * 0.91f),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

private fun DrawScope.drawGenericBody(
    w: Float,
    h: Float,
    m: CartridgeMaterials,
    radius: CornerRadius,
) {
    // Original Astra shell: top grip band, ribs, and lower contact edge.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.14f),
        topLeft = Offset(w * 0.13f, h * 0.032f),
        size = Size(w * 0.74f, h * 0.052f),
        cornerRadius = CornerRadius(w * 0.028f),
    )
    repeat(6) { index ->
        val x = w * (0.24f + index * 0.104f)
        drawLine(
            color = Color.White.copy(alpha = 0.055f),
            start = Offset(x, h * 0.039f),
            end = Offset(x, h * 0.077f),
            strokeWidth = 1.dp.toPx(),
        )
    }
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(w * 0.078f, h * 0.112f),
        size = Size(w * 0.844f, h * 0.660f),
        cornerRadius = CornerRadius(w * 0.05f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.32f),
        topLeft = Offset(w * 0.10f, h * 0.824f),
        size = Size(w * 0.80f, h * 0.115f),
        cornerRadius = CornerRadius(w * 0.035f),
    )
    repeat(7) { index ->
        val x = w * (0.31f + index * 0.064f)
        drawRoundRect(
            color = m.accent.copy(alpha = 0.44f),
            topLeft = Offset(x, h * 0.847f),
            size = Size(w * 0.022f, h * 0.053f),
            cornerRadius = CornerRadius(w * 0.008f),
        )
    }
    repeat(3) { index ->
        val y = h * (0.57f + index * 0.055f)
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.20f),
            topLeft = Offset(w * 0.885f, y),
            size = Size(w * 0.045f, h * 0.012f),
            cornerRadius = CornerRadius(w * 0.02f),
        )
    }
}

private fun DrawScope.drawCartridgeTrim(
    kind: CartridgeKind,
    m: CartridgeMaterials,
    game: Game,
) {
    val w = size.width
    val h = size.height
    val box = labelBox(kind)
    val frameColor = when (kind) {
        CartridgeKind.SNES -> m.accent.copy(alpha = 0.90f)
        CartridgeKind.NES -> Color.White.copy(alpha = 0.10f)
        CartridgeKind.GBA -> Color.White.copy(alpha = 0.12f)
        else -> m.detail.copy(alpha = 0.16f)
    }
    drawRoundRect(
        color = frameColor,
        topLeft = Offset(w * box.x, h * box.y),
        size = Size(w * box.width, h * box.height),
        cornerRadius = CornerRadius(w * box.corner),
        style = Stroke(width = 1.dp.toPx()),
    )
    drawLine(
        color = Color.Black.copy(alpha = 0.22f),
        start = Offset(w * (box.x + 0.01f), h * box.y),
        end = Offset(w * (box.x + box.width - 0.01f), h * box.y),
        strokeWidth = 1.dp.toPx(),
    )

    // State lamp keyed to the game's palette, kept clear of the label.
    drawCircle(
        color = game.palette.getOrElse(2) { m.accent }.copy(alpha = 0.82f),
        radius = w * 0.016f,
        center = Offset(w * 0.845f, h * 0.955f),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.28f),
        radius = w * 0.005f,
        center = Offset(w * 0.841f, h * 0.952f),
    )

    // Tiny manufactured-looking code marks; no real product code or wordmark.
    repeat(4) { index ->
        val x = w * (0.66f + index * 0.035f)
        drawLine(
            color = Color.White.copy(alpha = 0.12f),
            start = Offset(x, h * 0.955f),
            end = Offset(x, h * 0.975f),
            strokeWidth = 0.8.dp.toPx(),
        )
    }
    drawCircle(
        color = game.palette.getOrElse(1) { m.accent }.copy(alpha = 0.46f),
        radius = w * 0.009f,
        center = Offset(w * 0.16f, h * 0.955f),
    )
}
