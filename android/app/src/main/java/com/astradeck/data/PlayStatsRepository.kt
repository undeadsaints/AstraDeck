package com.astradeck.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** Persistent per-game totals. Keys are Game.id values, not display titles. */
data class PlayStats(
    val totalMs: Long = 0L,
    val sessions: Int = 0,
    val lastPlayedMs: Long = 0L,
    val lastSessionMs: Long = 0L,
) {
    val playtimeMinutes: Int get() = (totalMs / 60_000L).toInt()

    val sessionLabel: String
        get() = when (sessions) {
            0 -> ""
            1 -> "1 play"
            else -> "$sessions plays"
        }
}

/**
 * Accumulates play time for every launch Astra can observe itself: embedded
 * libretro sessions, external emulator hand-offs, and Android app launches.
 * External emulator time is bounded by the hand-off window, exactly like the
 * existing session report, because Android does not expose another app's
 * foreground time.
 */
class PlayStatsRepository(
    context: Context,
    private val preferences: SharedPreferences,
) {
    private val lock = Any()

    private val _stats = MutableStateFlow(read())
    val stats: StateFlow<Map<String, PlayStats>> = _stats.asStateFlow()

    fun record(gameId: String, durationMs: Long) {
        if (gameId.isBlank() || durationMs <= 0L) return
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val current = _stats.value.toMutableMap()
            val previous = current[gameId] ?: PlayStats()
            current[gameId] = previous.copy(
                totalMs = previous.totalMs + durationMs,
                sessions = previous.sessions + if (durationMs >= MIN_SESSION_MS) 1 else 0,
                lastPlayedMs = now,
                lastSessionMs = durationMs,
            )
            _stats.value = current
            save(current)
        }
    }

    fun statsFor(gameId: String?): PlayStats? =
        gameId?.let { _stats.value[it] }

    fun minutesFor(gameId: String?): Int =
        statsFor(gameId)?.playtimeMinutes ?: 0

    private fun read(): Map<String, PlayStats> {
        val raw = preferences.getString(KEY_STATS, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { key ->
                    val item = json.optJSONObject(key) ?: return@forEach
                    val total = item.optLong("totalMs", 0L)
                    if (key.isBlank() || total <= 0L) return@forEach
                    put(
                        key,
                        PlayStats(
                            totalMs = total,
                            sessions = item.optInt("sessions", 0),
                            lastPlayedMs = item.optLong("lastPlayedMs", 0L),
                            lastSessionMs = item.optLong("lastSessionMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun save(stats: Map<String, PlayStats>) {
        val json = JSONObject()
        stats.forEach { (gameId, value) ->
            json.put(
                gameId,
                JSONObject()
                    .put("totalMs", value.totalMs)
                    .put("sessions", value.sessions)
                    .put("lastPlayedMs", value.lastPlayedMs)
                    .put("lastSessionMs", value.lastSessionMs),
            )
        }
        preferences.edit().putString(KEY_STATS, json.toString()).apply()
    }

    companion object {
        private const val KEY_STATS = "play_stats_v1"
        private const val MIN_SESSION_MS = 10_000L
    }
}
