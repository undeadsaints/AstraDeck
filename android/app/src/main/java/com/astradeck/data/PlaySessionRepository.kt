package com.astradeck.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import com.astradeck.model.Game
import com.astradeck.model.GameCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.Locale

/**
 * A hand-off record for a package Astra sent to the foreground. Android
 * does not let one app observe or force-stop another app's activities, so the
 * protocol is explicit:
 *
 *  1. Astra records the exact package it launched, before it leaves the
 *     foreground.
 *  2. When Astra comes back to the front, the hand-off is treated as ended
 *     and the session duration is reported.
 *  3. If release is enabled, Astra calls ActivityManager's supported
 *     killBackgroundProcesses for that one package. This is a background
 *     reclaim request, not a force-stop: Android may keep a process that is
 *     still in front, has a foreground service, or is otherwise important.
 *
 * No root, Shizuku, or accessibility service is used, and no other package is
 * ever targeted.
 */
class PlaySessionRepository(
    context: Context,
    private val preferences: SharedPreferences,
    private val onSessionFinished: (String?, Long) -> Unit = { _, _ -> },
) {
    private val appContext = context.applicationContext
    private val lock = Any()

    private val _active = MutableStateFlow(readActive())
    val active: StateFlow<PlaySession?> = _active.asStateFlow()

    private val _report = MutableStateFlow<PlaySessionReport?>(null)
    val report: StateFlow<PlaySessionReport?> = _report.asStateFlow()

    private val _releaseAfterExit = MutableStateFlow(
        preferences.getBoolean(KEY_RELEASE_AFTER_EXIT, true),
    )
    val releaseAfterExit: StateFlow<Boolean> = _releaseAfterExit.asStateFlow()

    private val _lastEmulator = MutableStateFlow(readLastEmulator())
    val lastEmulator: StateFlow<LastEmulator?> = _lastEmulator.asStateFlow()

    fun setReleaseAfterExit(enabled: Boolean) {
        _releaseAfterExit.value = enabled
        preferences.edit().putBoolean(KEY_RELEASE_AFTER_EXIT, enabled).apply()
    }

    /** Starts a hand-off for a library item after its intent was dispatched. */
    fun begin(game: Game) {
        val packageName = when {
            game.romUri != null -> game.emulatorPackage
            !game.packageName.isNullOrBlank() -> game.packageName
            else -> null
        } ?: return
        val isEmulator = game.romUri != null ||
            game.category == GameCategory.EMULATOR ||
            !game.emulatorPackage.isNullOrBlank()
        beginInternal(
            PlaySession(
                packageName = packageName,
                gameId = game.id,
                title = game.title,
                emulatorName = game.emulatorName ?: if (isEmulator) game.title else null,
                isEmulator = isEmulator,
                startedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    /** Starts a hand-off for an emulator opened from the Systems manager. */
    fun beginDirect(
        packageName: String,
        title: String,
        emulatorName: String? = null,
        isEmulator: Boolean = true,
    ) {
        if (packageName.isBlank()) return
        beginInternal(
            PlaySession(
                packageName = packageName,
                gameId = null,
                title = title,
                emulatorName = emulatorName ?: title,
                isEmulator = isEmulator,
                startedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    private fun beginInternal(session: PlaySession) {
        if (session.packageName == appContext.packageName) return
        synchronized(lock) {
            _active.value = session
            saveActive(session)
            if (session.isEmulator) {
                val last = LastEmulator(
                    packageName = session.packageName,
                    name = session.emulatorName ?: session.title,
                )
                _lastEmulator.value = last
                preferences.edit()
                    .putString(KEY_LAST_EMULATOR_PACKAGE, last.packageName)
                    .putString(KEY_LAST_EMULATOR_NAME, last.name)
                    .apply()
            }
        }
    }

    /**
     * Called from MainActivity.onResume. Any recorded hand-off that survives a
     * real foreground round trip is finalized here. Very short round trips are
     * treated as a bounced intent and cleared without a report.
     */
    fun onFrontendResumed() {
        val current = _active.value ?: return
        val now = System.currentTimeMillis()
        val elapsed = now - current.startedAtMs
        synchronized(lock) {
            _active.value = null
            saveActive(null)
            if (elapsed < MIN_SESSION_MS) {
                return
            }
            finalize(current, now, manual = false)
        }
    }

    /**
     * Explicit close from Settings. Targets the active hand-off or the last
     * emulator Astra launched, never another app.
     */
    fun closeLastEmulator(): String {
        val current = _active.value
        if (current != null) {
            val report = synchronized(lock) {
                _active.value = null
                saveActive(null)
                finalize(current, System.currentTimeMillis(), manual = true)
            }
            return report.message
        }
        val packageName = preferences.getString(KEY_LAST_EMULATOR_PACKAGE, null)
            ?: return "No emulator has been launched from Astra yet"
        val name = preferences.getString(KEY_LAST_EMULATOR_NAME, null) ?: packageName
        if (packageName == appContext.packageName) {
            return "Astra will not close itself"
        }
        val requested = requestBackgroundRelease(packageName)
        return if (requested) {
            "Close requested for $name · Android may keep it running"
        } else {
            "Android refused the background release request for $name"
        }
    }

    fun dismissReport() {
        _report.value = null
    }

    private fun finalize(
        session: PlaySession,
        now: Long,
        manual: Boolean,
    ): PlaySessionReport {
        val release = session.isEmulator && (manual || _releaseAfterExit.value)
        val requested = if (release) requestBackgroundRelease(session.packageName) else false
        val report = PlaySessionReport(
            title = session.title,
            emulatorName = session.emulatorName,
            packageName = session.packageName,
            durationMs = (now - session.startedAtMs).coerceAtLeast(0L),
            releaseRequested = requested,
            releaseEnabled = _releaseAfterExit.value,
            manual = manual,
        )
        _report.value = report
        onSessionFinished(session.gameId, report.durationMs)
        return report
    }

    /**
     * ActivityManager's public background-process reclaim. This is the strongest
     * close available to a normal app; it deliberately cannot stop a foreground
     * activity, so the report says "requested" rather than "closed".
     */
    private fun requestBackgroundRelease(packageName: String): Boolean {
        if (packageName == appContext.packageName) return false
        return try {
            val manager = appContext.getSystemService(ActivityManager::class.java)
                ?: return false
            manager.killBackgroundProcesses(packageName)
            true
        } catch (error: Exception) {
            Log.w(TAG, "Background release request failed for $packageName", error)
            false
        }
    }

    private fun saveActive(session: PlaySession?) {
        if (session == null) {
            preferences.edit().remove(KEY_ACTIVE).apply()
            return
        }
        val json = JSONObject()
            .put("packageName", session.packageName)
            .put("gameId", session.gameId ?: "")
            .put("title", session.title)
            .put("emulatorName", session.emulatorName ?: "")
            .put("isEmulator", session.isEmulator)
            .put("startedAtMs", session.startedAtMs)
        preferences.edit().putString(KEY_ACTIVE, json.toString()).apply()
    }

    private fun readActive(): PlaySession? {
        val raw = preferences.getString(KEY_ACTIVE, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            PlaySession(
                packageName = json.getString("packageName"),
                gameId = json.optString("gameId").takeIf { it.isNotBlank() },
                title = json.optString("title").ifBlank { "Emulator session" },
                emulatorName = json.optString("emulatorName").takeIf { it.isNotBlank() },
                isEmulator = json.optBoolean("isEmulator", true),
                startedAtMs = json.optLong("startedAtMs"),
            )
        }.getOrNull()
    }

    private fun readLastEmulator(): LastEmulator? {
        val packageName = preferences.getString(KEY_LAST_EMULATOR_PACKAGE, null)
            ?: return null
        val name = preferences.getString(KEY_LAST_EMULATOR_NAME, null)
            ?: packageName
        return LastEmulator(packageName, name)
    }

    data class PlaySession(
        val packageName: String,
        val gameId: String?,
        val title: String,
        val emulatorName: String?,
        val isEmulator: Boolean,
        val startedAtMs: Long,
    )

    data class LastEmulator(
        val packageName: String,
        val name: String,
    )

    data class PlaySessionReport(
        val title: String,
        val emulatorName: String?,
        val packageName: String,
        val durationMs: Long,
        val releaseRequested: Boolean,
        val releaseEnabled: Boolean,
        val manual: Boolean,
    ) {
        val durationLabel: String
            get() {
                val minutes = (durationMs / 60_000L).toInt()
                return when {
                    minutes >= 60 -> String.format(
                        Locale.US,
                        "%d h %02d min",
                        minutes / 60,
                        minutes % 60,
                    )
                    minutes >= 1 -> "$minutes min"
                    else -> "under a minute"
                }
            }

        val message: String
            get() {
                val label = emulatorName ?: title
                val head = if (manual) {
                    "Close requested for $label"
                } else {
                    "$label session ended · $durationLabel"
                }
                return when {
                    releaseRequested -> "$head · release requested · may still be running"
                    manual -> "$head · release request was not accepted"
                    !releaseEnabled -> "$head · release after exit is off"
                    else -> "$head · no background process to release"
                }
            }
    }

    companion object {
        private const val TAG = "AstraSession"
        private const val MIN_SESSION_MS = 2_000L
        private const val KEY_ACTIVE = "play_session_active"
        private const val KEY_RELEASE_AFTER_EXIT = "release_emulator_after_exit"
        private const val KEY_LAST_EMULATOR_PACKAGE = "play_session_last_emulator"
        private const val KEY_LAST_EMULATOR_NAME = "play_session_last_emulator_name"
    }
}
