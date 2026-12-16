package com.astradeck.model

/**
 * A single RetroAchievements game match, reduced to the fields the shell needs.
 * Everything here is derived from the user's own public achievement profile;
 * no ROM, save, or account credential leaves the device except the API calls
 * that read this summary.
 */
data class AchievementProgress(
    val raGameId: Int,
    val title: String,
    val consoleId: Int,
    val awarded: Int,
    val total: Int,
    val completion: Float,
    val awardKind: String?,
    val updatedAtMs: Long,
) {
    val mastered: Boolean
        get() = awardKind.equals("mastered", ignoreCase = true) ||
            (total > 0 && awarded >= total)

    val completed: Boolean
        get() = awardKind.equals("completed", ignoreCase = true)

    val label: String
        get() = if (total > 0) "$awarded/$total" else "—"

    val percentLabel: String
        get() = "${(completion.coerceIn(0f, 1f) * 100f).toInt()}%"
}
