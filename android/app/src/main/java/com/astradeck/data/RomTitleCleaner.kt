package com.astradeck.data

/**
 * Removes shelf/list numbers that ROM sets often prepend to file names, for
 * example `002 Title.smc`, `[03] Title`, `01. Title`, or `6111 - Title`.
 *
 * The cleaner deliberately stays conservative: four-digit values that look
 * like years (1900-2099) are left alone, so titles such as `1943` and `2001`
 * are not mistaken for list indices. Matching code still sees the original
 * file name as a fallback, so nothing depends on this rewrite succeeding.
 */
object RomTitleCleaner {
    private val BRACKETED = Regex("""^\s*[\[(]\s*\d{1,4}\s*[\])]\s*[-–—.:_]?\s*""")
    private val DASHED = Regex("""^\s*(\d{2,4})\s*[-–—]\s*""")
    private val DOTTED = Regex("""^\s*(\d{1,3})\s*[._]\s*""")
    private val SPACED = Regex("""^\s*(\d{3})\s+""")

    fun stripLeadingIndex(raw: String): String {
        var value = raw.trim()
        repeat(2) {
            val before = value
            value = next(value).trim()
            if (value == before) return value
            if (value.isBlank()) return raw.trim()
        }
        return value
    }

    private fun next(value: String): String {
        if (BRACKETED.containsMatchIn(value)) {
            return value.replaceFirst(BRACKETED, "")
        }
        DASHED.find(value)?.let { match ->
            if (!isProtectedYear(match.groupValues[1])) {
                return value.replaceFirst(DASHED, "")
            }
        }
        DOTTED.find(value)?.let { match ->
            if (!isProtectedYear(match.groupValues[1])) {
                return value.replaceFirst(DOTTED, "")
            }
        }
        if (SPACED.containsMatchIn(value)) {
            return value.replaceFirst(SPACED, "")
        }
        return value
    }

    private fun isProtectedYear(digits: String): Boolean {
        if (digits.length != 4) return false
        val year = digits.toIntOrNull() ?: return false
        return year in 1900..2099
    }
}
