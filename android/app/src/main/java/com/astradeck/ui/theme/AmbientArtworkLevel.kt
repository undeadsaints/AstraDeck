package com.astradeck.ui.theme

/**
 * Strength of the game-aware ambient wash behind the shell.
 *
 * Ambient artwork reuses the focused game's cached cover (the same app-private
 * WebP the box art tool already stores), blurred and dimmed so foreground text
 * and glass panels stay readable. Off restores the pure theme backdrop.
 */
enum class AmbientArtworkLevel(
    val key: String,
    val label: String,
    val summary: String,
    /** Opacity of the blurred cover wash over the theme backdrop. */
    val washAlpha: Float,
    /** Blur radius applied to the low-resolution cover wash. */
    val blurDp: Float,
    /** Palette background scrim at the top of the screen. */
    val scrimTop: Float,
    /** Palette background scrim at the bottom of the screen. */
    val scrimBottom: Float,
) {
    OFF(
        key = "off",
        label = "Off",
        summary = "Only the theme backdrop; no game art is added.",
        washAlpha = 0f,
        blurDp = 0f,
        scrimTop = 0f,
        scrimBottom = 0f,
    ),
    SUBTLE(
        key = "subtle",
        label = "Subtle",
        summary = "A dim, blurred wash of the selected game's cover behind the theme.",
        washAlpha = 0.46f,
        blurDp = 44f,
        scrimTop = 0.60f,
        scrimBottom = 0.88f,
    ),
    VIVID(
        key = "vivid",
        label = "Vivid",
        summary = "A brighter, wider art wash that follows the selected game.",
        washAlpha = 0.68f,
        blurDp = 32f,
        scrimTop = 0.38f,
        scrimBottom = 0.74f,
    ),
    ;

    companion object {
        fun fromKey(value: String?): AmbientArtworkLevel =
            entries.firstOrNull { it.key.equals(value, ignoreCase = true) } ?: SUBTLE
    }
}
