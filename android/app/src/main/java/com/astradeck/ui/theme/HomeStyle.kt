package com.astradeck.ui.theme

/**
 * Home presentation presets. Both use the same library and controller engine;
 * only the composition changes. The console layout is an original Astra
 * interpretation of the system-carousel pattern popularised by ES-DE.
 */
enum class HomeLayout(val key: String, val label: String, val summary: String) {
    SHELVES(
        "shelves",
        "Shelves",
        "The current Astra wheel and cover shelves.",
    ),
    CONSOLE(
        "console",
        "Console carousel",
        "Full-bleed system art, a centred logo carousel, and controller prompts.",
    ),
    ;

    companion object {
        fun fromKey(value: String?): HomeLayout =
            entries.firstOrNull { it.key.equals(value, ignoreCase = true) } ?: SHELVES
    }
}

/** 24-hour is the shipping default; 12-hour is opt-in. */
enum class ClockFormat(val key: String, val label: String) {
    H24("24h", "24-hour"),
    H12("12h", "12-hour"),
    ;

    companion object {
        fun fromKey(value: String?): ClockFormat =
            entries.firstOrNull { it.key.equals(value, ignoreCase = true) } ?: H24
    }
}
