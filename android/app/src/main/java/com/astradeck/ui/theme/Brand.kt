package com.astradeck.ui.theme

/**
 * Astra's rocket-A mark plus original, generic brand emblems. The non-default
 * glyphs are controller, handheld, arcade-pad, joystick, monitor, or cartridge
 * silhouettes drawn in code. They evoke a platform family without copying any
 * manufacturer logo, wordmark, or first-party icon. A theme may pick one, and
 * the Pegasus importer infers one from the package metadata.
 */
enum class DeckBrand(
    val key: String,
    val label: String,
    val description: String,
) {
    NONE("none", "Astra mark", "The Astra rocket-A logo"),
    NINTENDO("nintendo", "Nintendo-style handheld", "Original handheld with a cross pad"),
    XBOX("xbox", "Xbox-style pad", "Original twin-grip controller with a button diamond"),
    PLAYSTATION("playstation", "PlayStation-style pad", "Original flat pad with a four-button cluster"),
    SEGA("sega", "Sega-style arcade pad", "Original six-button arcade pad"),
    ATARI("atari", "Atari-style stick", "Original one-button joystick"),
    PC("pc", "PC", "Original monitor and tower"),
    RETRO("retro", "Retro cartridge", "Original cartridge with a label"),
    ;

    companion object {
        fun fromKey(key: String?): DeckBrand =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NONE
    }
}
