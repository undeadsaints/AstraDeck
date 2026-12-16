package com.astradeck.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import com.astradeck.model.AchievementProgress
import com.astradeck.model.Game
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale

data class RaCredentials(
    val username: String,
    val apiKey: String,
)

data class AchievementStatus(
    val signedIn: Boolean = false,
    val username: String? = null,
    val syncing: Boolean = false,
    val matchedGames: Int = 0,
    val achievementsEarned: Int = 0,
    val achievementsTotal: Int = 0,
    val lastSyncedMs: Long = 0L,
    val message: String? = null,
    val error: Boolean = false,
)

private data class RaGame(
    val id: Int,
    val title: String,
    val consoleId: Int,
    val total: Int,
    val points: Int,
)

private data class RaGameList(
    val fetchedAtMs: Long,
    val byHash: Map<String, RaGame>,
)

private class RaApiException(val code: Int, message: String) : Exception(message)

/**
 * RetroAchievements client built around the public web API.
 *
 * The app stores only the user's own username and web API key in private
 * preferences, hashes ROMs locally, and sends those hashes to RetroAchievements
 * only to look up the matching game. Nothing is uploaded to a third party of
 * our own, no browser is opened, and achievement data stays on device after the
 * lookup so cards remain useful offline.
 *
 * Matching currently covers cartridge systems whose RetroAchievements hash is
 * the ROM file hash. Disc images and arcade sets use different recipes; they are
 * deliberately skipped instead of showing a false match.
 */
class RetroAchievementsRepository(
    context: Context,
    private val preferences: SharedPreferences,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheDir = File(appContext.filesDir, "retroachievements").apply { mkdirs() }

    private val _credentials = MutableStateFlow(readCredentials())
    val credentials: StateFlow<RaCredentials?> = _credentials.asStateFlow()

    private val _progress = MutableStateFlow(readProgress())
    val progress: StateFlow<Map<String, AchievementProgress>> = _progress.asStateFlow()

    private val _status = MutableStateFlow(
        AchievementStatus(
            signedIn = _credentials.value != null,
            username = _credentials.value?.username,
            matchedGames = _progress.value.size,
            achievementsEarned = _progress.value.values.sumOf { it.awarded },
            achievementsTotal = _progress.value.values.sumOf { it.total },
            lastSyncedMs = preferences.getLong(KEY_LAST_SYNC, 0L),
            message = if (_credentials.value == null) {
                "Connect an account to show achievement progress on game cards."
            } else {
                "Saved progress loaded from this device."
            },
        ),
    )
    val status: StateFlow<AchievementStatus> = _status.asStateFlow()

    private val gameLists = mutableMapOf<Int, RaGameList>()
    private var lastGames: List<Game> = emptyList()
    private var syncJob: Job? = null
    private var lastAttemptMs = 0L

    fun start() {
        if (_credentials.value != null) {
            _status.value = _status.value.copy(
                signedIn = true,
                username = _credentials.value?.username,
            )
        }
    }

    fun signIn(username: String, apiKey: String) {
        val cleanUser = username.trim()
        val cleanKey = apiKey.trim()
        if (cleanUser.isBlank() || cleanKey.isBlank()) {
            _status.value = _status.value.copy(
                signedIn = false,
                syncing = false,
                message = "Enter both your RetroAchievements username and web API key.",
                error = true,
            )
            return
        }
        syncJob?.cancel()
        syncJob = scope.launch {
            _status.value = _status.value.copy(
                syncing = true,
                message = "Checking the RetroAchievements account…",
                error = false,
            )
            try {
                val credentials = RaCredentials(cleanUser, cleanKey)
                val displayName = validate(credentials)
                saveCredentials(credentials.copy(username = displayName))
                _credentials.value = credentials.copy(username = displayName)
                syncInternal(_credentials.value!!, lastGames, force = true)
            } catch (error: Exception) {
                _status.value = _status.value.copy(
                    signedIn = false,
                    syncing = false,
                    message = friendlyError(error),
                    error = true,
                )
            }
        }
    }

    fun signOut() {
        syncJob?.cancel()
        saveCredentials(null)
        _credentials.value = null
        _progress.value = emptyMap()
        preferences.edit()
            .remove(KEY_PROGRESS)
            .remove(KEY_HASHES)
            .remove(KEY_LAST_SYNC)
            .apply()
        gameLists.clear()
        cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
        _status.value = AchievementStatus(
            message = "Disconnected. Achievement progress is hidden.",
        )
    }

    /** Called by the library after every scan so newly added ROMs are matched. */
    fun onGamesChanged(games: List<Game>) {
        lastGames = games
        val credentials = _credentials.value ?: return
        if (syncJob?.isActive == true) return
        if (System.currentTimeMillis() - lastAttemptMs < COOLDOWN_MS) return
        syncJob = scope.launch {
            runCatching { syncInternal(credentials, games, force = false) }
        }
    }

    /** Manual refresh from Settings. Reuses cached game lists but re-reads progress. */
    fun refresh() {
        val credentials = _credentials.value ?: return
        syncJob?.cancel()
        syncJob = scope.launch {
            runCatching { syncInternal(credentials, lastGames, force = false) }
        }
    }

    private fun validate(credentials: RaCredentials): String {
        val raw = api(
            credentials,
            "API_GetUserProfile.php",
            "u=" + encode(credentials.username),
        )
        val json = JSONObject(raw)
        val user = json.optString("User").ifBlank { credentials.username }
        if (user.isBlank()) throw IllegalStateException("RetroAchievements returned no user")
        return user
    }

    private suspend fun syncInternal(
        credentials: RaCredentials,
        games: List<Game>,
        force: Boolean,
    ) {
        lastAttemptMs = System.currentTimeMillis()
        _status.value = _status.value.copy(
            signedIn = true,
            username = credentials.username,
            syncing = true,
            message = "Matching local ROM hashes…",
            error = false,
        )

        try {
            val candidates = games.filter { game ->
                game.romUri != null && RaConsoles.idFor(game.romPlatformKey) != null
            }
            val hashes = readHashMap().toMutableMap()
            val matches = ArrayList<Pair<Game, RaGame>>()
            var hashFailures = 0

            candidates.groupBy { RaConsoles.idFor(it.romPlatformKey)!! }.forEach { (consoleId, items) ->
                val list = gameList(credentials, consoleId)
                items.forEach { game ->
                    val hash = hashes[game.id] ?: hashRom(game)?.also { hashes[game.id] = it }
                    if (hash == null) {
                        hashFailures += 1
                        return@forEach
                    }
                    list.byHash[hash.uppercase(Locale.US)]?.let { matches += game to it }
                }
            }

            val liveIds = candidates.map { it.id }.toSet()
            hashes.keys.retainAll(liveIds)
            saveHashMap(hashes)

            if (matches.isEmpty()) {
                _progress.value = emptyMap()
                saveProgress(emptyMap())
                preferences.edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()
                _status.value = _status.value.copy(
                    syncing = false,
                    matchedGames = 0,
                    achievementsEarned = 0,
                    achievementsTotal = 0,
                    lastSyncedMs = System.currentTimeMillis(),
                    message = if (candidates.isEmpty()) {
                        "No cartridge ROMs in the library yet. Disc and arcade sets are not matched."
                    } else {
                        "No local hash matched RetroAchievements yet" +
                            if (hashFailures > 0) " · $hashFailures unreadable files" else ""
                    },
                    error = false,
                )
                return
            }

            val progressRows = fetchProgress(credentials, matches.map { it.second.id }.distinct())
            val now = System.currentTimeMillis()
            val next = buildMap {
                matches.forEach { (game, ra) ->
                    val row = progressRows[ra.id]
                    val total = row?.optInt("NumAchievements", ra.total) ?: ra.total
                    val awarded = row?.optInt("NumAwardedToUser", 0) ?: 0
                    val completion = row?.optString("UserCompletion")
                        ?.removeSuffix("%")
                        ?.toFloatOrNull()
                        ?.div(100f)
                        ?: if (total > 0) awarded.toFloat() / total else 0f
                    put(
                        game.id,
                        AchievementProgress(
                            raGameId = ra.id,
                            title = ra.title,
                            consoleId = ra.consoleId,
                            awarded = awarded.coerceAtMost(total.coerceAtLeast(0)),
                            total = total,
                            completion = completion.coerceIn(0f, 1f),
                            awardKind = row?.optString("HighestAwardKind")
                                ?.takeIf { it.isNotBlank() && it != "null" },
                            updatedAtMs = now,
                        ),
                    )
                }
            }

            _progress.value = next
            saveProgress(next)
            preferences.edit().putLong(KEY_LAST_SYNC, now).apply()
            _status.value = _status.value.copy(
                syncing = false,
                matchedGames = next.size,
                achievementsEarned = next.values.sumOf { it.awarded },
                achievementsTotal = next.values.sumOf { it.total },
                lastSyncedMs = now,
                message = buildString {
                    append("${next.size} game")
                    if (next.size != 1) append("s")
                    append(" matched · ")
                    append(next.values.count { it.mastered })
                    append(" mastered")
                    if (hashFailures > 0) {
                        append(" · $hashFailures files unreadable")
                    }
                },
                error = false,
            )
        } catch (error: Exception) {
            Log.w(TAG, "RetroAchievements sync failed: ${error.javaClass.simpleName}")
            _status.value = _status.value.copy(
                signedIn = _credentials.value != null,
                syncing = false,
                lastSyncedMs = preferences.getLong(KEY_LAST_SYNC, 0L),
                message = friendlyError(error),
                error = true,
            )
        }
    }

    private fun fetchProgress(
        credentials: RaCredentials,
        gameIds: List<Int>,
    ): Map<Int, JSONObject> {
        if (gameIds.isEmpty()) return emptyMap()
        val result = LinkedHashMap<Int, JSONObject>()
        gameIds.chunked(PROGRESS_BATCH).forEach { chunk ->
            val raw = api(
                credentials,
                "API_GetUserProgress.php",
                "u=" + encode(credentials.username) + "&i=" + chunk.joinToString(","),
            )
            val root = JSONObject(raw)
            root.keys().forEach { key ->
                val row = root.optJSONObject(key) ?: return@forEach
                val id = row.optInt("GameID", key.toIntOrNull() ?: return@forEach)
                if (id > 0) result[id] = row
            }
        }
        return result
    }

    private fun gameList(credentials: RaCredentials, consoleId: Int): RaGameList {
        val cached = gameLists[consoleId]
        if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs < GAME_LIST_TTL_MS) {
            return cached
        }
        val file = File(cacheDir, "game-list-$consoleId.json")
        val disk = runCatching {
            val wrapper = JSONObject(file.readText())
            parseGameList(consoleId, wrapper.getJSONArray("data"), wrapper.optLong("fetchedAt", 0L))
        }.getOrNull()
        if (disk != null && System.currentTimeMillis() - disk.fetchedAtMs < GAME_LIST_TTL_MS) {
            gameLists[consoleId] = disk
            return disk
        }

        return try {
            val raw = api(credentials, "API_GetGameList.php", "i=$consoleId&f=1")
            val data = JSONArray(raw)
            val now = System.currentTimeMillis()
            val fresh = parseGameList(consoleId, data, now)
            runCatching {
                file.writeText(
                    JSONObject()
                        .put("fetchedAt", now)
                        .put("data", data)
                        .toString(),
                )
            }
            gameLists[consoleId] = fresh
            fresh
        } catch (error: Exception) {
            if (disk != null) {
                Log.w(TAG, "Using stale RetroAchievements list for console $consoleId")
                gameLists[consoleId] = disk
                disk
            } else {
                throw error
            }
        }
    }

    private fun parseGameList(consoleId: Int, data: JSONArray, fetchedAt: Long): RaGameList {
        val byHash = LinkedHashMap<String, RaGame>()
        for (index in 0 until data.length()) {
            val item = data.optJSONObject(index) ?: continue
            val id = item.optInt("ID", 0)
            if (id <= 0) continue
            val total = item.optInt("NumAchievements", 0)
            if (total <= 0) continue
            val game = RaGame(
                id = id,
                title = item.optString("Title").ifBlank { "Achievement game $id" },
                consoleId = item.optInt("ConsoleID", consoleId),
                total = total,
                points = item.optInt("Points", 0),
            )
            val hashes = item.optJSONArray("Hashes") ?: continue
            for (h in 0 until hashes.length()) {
                val hash = hashes.optString(h).trim().uppercase(Locale.US)
                if (hash.length == 32) byHash[hash] = game
            }
        }
        return RaGameList(fetchedAtMs = fetchedAt, byHash = byHash)
    }

    private fun hashRom(game: Game): String? {
        val uri = game.romUri?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return null
        val extension = game.romFileName
            ?.substringAfterLast('.', "")
            ?.lowercase(Locale.US)
            .orEmpty()
        return runCatching {
            val digest = MessageDigest.getInstance("MD5")
            if (extension == "smc" || extension == "n64" || extension == "v64") {
                val bytes = appContext.contentResolver.openInputStream(uri)?.use { input ->
                    input.readBytes()
                } ?: return null
                if (bytes.isEmpty() || bytes.size > MAX_NORMALIZE_BYTES) return null
                when (extension) {
                    "smc" -> {
                        val offset = if (bytes.size % 1024 == 512) 512 else 0
                        digest.update(bytes, offset, bytes.size - offset)
                    }
                    "v64" -> {
                        var i = 0
                        while (i + 1 < bytes.size) {
                            val a = bytes[i]
                            bytes[i] = bytes[i + 1]
                            bytes[i + 1] = a
                            i += 2
                        }
                        digest.update(bytes)
                    }
                    "n64" -> {
                        var i = 0
                        while (i + 3 < bytes.size) {
                            val a = bytes[i]
                            val b = bytes[i + 1]
                            bytes[i] = bytes[i + 3]
                            bytes[i + 1] = bytes[i + 2]
                            bytes[i + 2] = b
                            bytes[i + 3] = a
                            i += 4
                        }
                        digest.update(bytes)
                    }
                }
            } else {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                    }
                } ?: return null
            }
            digest.digest().joinToString("") { "%02x".format(it) }.uppercase(Locale.US)
        }.getOrNull()
    }

    private fun api(
        credentials: RaCredentials,
        endpoint: String,
        params: String,
    ): String {
        val url = URL(
            API_BASE + endpoint +
                "?z=" + encode(credentials.username) +
                "&y=" + encode(credentials.apiKey) +
                (if (params.isBlank()) "" else "&$params"),
        )
        val connection = url.openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "Astra/0.7 (Android)")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Connection", "close")
            val code = connection.responseCode
            if (code !in 200..299) {
                connection.errorStream?.close()
                throw RaApiException(
                    code,
                    when (code) {
                        401, 403 -> "RetroAchievements rejected that username or web API key."
                        404 -> "RetroAchievements could not find that account."
                        429 -> "RetroAchievements is rate limiting requests. Try again shortly."
                        else -> "RetroAchievements returned HTTP $code."
                    },
                )
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun friendlyError(error: Exception): String = when (error) {
        is RaApiException -> error.message ?: "RetroAchievements request failed."
        is java.net.SocketTimeoutException -> "RetroAchievements timed out. Saved progress stays visible."
        is java.net.UnknownHostException -> "No network route to RetroAchievements."
        else -> error.message ?: "RetroAchievements could not be refreshed."
    }

    private fun readCredentials(): RaCredentials? {
        val user = preferences.getString(KEY_USERNAME, null)?.trim().orEmpty()
        val key = preferences.getString(KEY_API_KEY, null)?.trim().orEmpty()
        return if (user.isNotBlank() && key.isNotBlank()) RaCredentials(user, key) else null
    }

    private fun saveCredentials(credentials: RaCredentials?) {
        preferences.edit().apply {
            if (credentials == null) {
                remove(KEY_USERNAME)
                remove(KEY_API_KEY)
            } else {
                putString(KEY_USERNAME, credentials.username)
                putString(KEY_API_KEY, credentials.apiKey)
            }
        }.apply()
    }

    private fun readHashMap(): Map<String, String> = readStringMap(KEY_HASHES)

    private fun saveHashMap(values: Map<String, String>) {
        val json = JSONObject()
        values.forEach { (gameId, hash) -> json.put(gameId, hash) }
        preferences.edit().putString(KEY_HASHES, json.toString()).apply()
    }

    private fun readProgress(): Map<String, AchievementProgress> {
        val raw = preferences.getString(KEY_PROGRESS, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { gameId ->
                    val item = json.optJSONObject(gameId) ?: return@forEach
                    val total = item.optInt("total", 0)
                    if (total <= 0) return@forEach
                    put(
                        gameId,
                        AchievementProgress(
                            raGameId = item.optInt("raGameId", 0),
                            title = item.optString("title"),
                            consoleId = item.optInt("consoleId", 0),
                            awarded = item.optInt("awarded", 0),
                            total = total,
                            completion = item.optDouble("completion", 0.0).toFloat(),
                            awardKind = item.optString("awardKind").takeIf { it.isNotBlank() },
                            updatedAtMs = item.optLong("updatedAtMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveProgress(values: Map<String, AchievementProgress>) {
        val json = JSONObject()
        values.forEach { (gameId, value) ->
            json.put(
                gameId,
                JSONObject()
                    .put("raGameId", value.raGameId)
                    .put("title", value.title)
                    .put("consoleId", value.consoleId)
                    .put("awarded", value.awarded)
                    .put("total", value.total)
                    .put("completion", value.completion.toDouble())
                    .put("awardKind", value.awardKind.orEmpty())
                    .put("updatedAtMs", value.updatedAtMs),
            )
        }
        preferences.edit().putString(KEY_PROGRESS, json.toString()).apply()
    }

    private fun readStringMap(key: String): Map<String, String> {
        val raw = preferences.getString(key, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { name ->
                    val value = json.optString(name)
                    if (name.isNotBlank() && value.isNotBlank()) put(name, value)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8")

    companion object {
        private const val TAG = "AstraAchievements"
        private const val API_BASE = "https://retroachievements.org/API/"
        private const val PROGRESS_BATCH = 40
        private const val GAME_LIST_TTL_MS = 24L * 60L * 60L * 1000L
        private const val COOLDOWN_MS = 45_000L
        private const val MAX_NORMALIZE_BYTES = 128L * 1024L * 1024L

        private const val KEY_USERNAME = "ra_username"
        private const val KEY_API_KEY = "ra_api_key"
        private const val KEY_PROGRESS = "ra_progress_v1"
        private const val KEY_HASHES = "ra_hashes_v1"
        private const val KEY_LAST_SYNC = "ra_last_sync"
    }
}

/** RetroAchievements console IDs for the platforms Astra can hash directly. */
object RaConsoles {
    private val byPlatform: Map<String, Int> = mapOf(
        "genesis" to 1,
        "n64" to 2,
        "snes" to 3,
        "gb" to 4,
        "gba" to 5,
        "nes" to 7,
        "sms" to 11,
        "gamegear" to 15,
    )

    fun idFor(platformKey: String?): Int? =
        platformKey?.let { byPlatform[it.lowercase(Locale.US)] }

    val supportedLabels: String
        get() = "NES, SNES, N64, Game Boy, Game Boy Advance, Genesis, Master System, Game Gear"
}
