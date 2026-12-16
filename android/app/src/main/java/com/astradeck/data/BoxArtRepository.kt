package com.astradeck.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.astradeck.model.Game
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Box art scraper backed by the public libretro-thumbnails GitHub catalog.
 *
 * The catalog is keyless: one Git tree request builds a platform index of
 * Named_Boxarts filenames, matching happens on-device, and the chosen PNG is
 * downloaded, downscaled, and cached as WebP in app-private storage. No
 * artwork is bundled with Astra, and nothing is uploaded.
 */
class BoxArtRepository(
    private val context: Context,
    private val preferences: SharedPreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val boxArtDir = File(context.filesDir, "boxart")
    private val indexDir = File(boxArtDir, "index")
    private val lock = Any()

    @Volatile
    private var entries: Map<String, BoxArtEntry> = readEntries()

    private val _covers = MutableStateFlow(entries.mapValues { it.value.path })
    val covers: StateFlow<Map<String, String>> = _covers.asStateFlow()

    private val _cacheBytes = MutableStateFlow(
        entries.values.sumOf { runCatching { File(it.path).length() }.getOrDefault(0L) },
    )
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    private val _changes = MutableSharedFlow<String>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val changes = _changes.asSharedFlow()

    private val _progress = MutableStateFlow(BoxArtProgress())
    val progress: StateFlow<BoxArtProgress> = _progress.asStateFlow()

    private var batchJob: Job? = null

    data class BoxArtEntry(
        val path: String,
        val sourceUrl: String,
        val matchedName: String,
        val fetchedAtMs: Long,
    )

    data class BoxArtResult(
        val path: String?,
        val matchedName: String?,
        val message: String,
    )

    /**
     * One real catalog entry, ranked on-device. [relevance] is filename/catalog
     * relevance in percent; it is not a guarantee that the artwork is correct.
     */
    data class BoxArtCandidate(
        val name: String,
        val repo: String,
        val region: String,
        val relevance: Int,
    ) {
        val sourceLabel: String
            get() = repo.replace("_-_", " · ").replace('_', ' ')
    }

    data class BoxArtCandidateResult(
        val candidates: List<BoxArtCandidate> = emptyList(),
        val message: String? = null,
    )

    data class BoxArtProgress(
        val running: Boolean = false,
        val completed: Int = 0,
        val total: Int = 0,
        val found: Int = 0,
        val failed: Int = 0,
        val phase: String? = null,
        val message: String? = null,
    )

    private data class IndexedArt(
        val name: String,
        val normalized: String,
        val bucket: String,
        val region: String,
        val repo: String,
    )

    private data class PlatformIndex(
        val byNormalized: Map<String, List<IndexedArt>>,
        val byBucket: Map<String, List<IndexedArt>>,
        val all: List<IndexedArt>,
    )

    private data class CachedIndex(
        val fetchedAtMs: Long,
        val names: List<String>,
    )

    fun entry(gameId: String): BoxArtEntry? {
        val entry = synchronized(lock) { entries[gameId] } ?: return null
        return entry.takeIf { File(it.path).isFile }
    }

    fun cachedPath(gameId: String): String? = entry(gameId)?.path

    /**
     * Fetches one cover. This performs the index download on first use for a
     * platform and then reuses the cached index for later games.
     */
    suspend fun fetch(game: Game): BoxArtResult = withContext(Dispatchers.IO) {
        if (game.romUri == null) {
            return@withContext BoxArtResult(
                null,
                null,
                "Android apps use their own launcher icon; box art applies to ROMs.",
            )
        }
        entry(game.id)?.let { cached ->
            return@withContext BoxArtResult(
                cached.path,
                cached.matchedName,
                "Box art is already cached for ${game.title}",
            )
        }
        val (platformKey, unavailable) = platformKeyOrMessage(game)
        if (platformKey == null) {
            return@withContext BoxArtResult(null, null, unavailable.orEmpty())
        }
        try {
            val index = loadIndex(platformKey)
            fetchWithIndex(game, index)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Box art fetch failed for ${game.title}", error)
            BoxArtResult(null, null, error.message ?: "Box art fetch failed.")
        }
    }

    /**
     * Returns real catalog entries for a picker. With a blank [query] the list
     * is ranked against the ROM filename so abbreviated names can still surface
     * near candidates; a manual query searches every title in that platform's
     * catalog. Nothing is downloaded until a candidate is chosen.
     */
    suspend fun candidates(
        game: Game,
        query: String = "",
        limit: Int = 10,
    ): BoxArtCandidateResult = withContext(Dispatchers.IO) {
        val (platformKey, unavailable) = platformKeyOrMessage(game)
        if (platformKey == null) {
            return@withContext BoxArtCandidateResult(message = unavailable)
        }
        try {
            val index = loadIndex(platformKey)
            val trimmedQuery = query.trim()
            val targetName = if (trimmedQuery.isBlank()) game.title else trimmedQuery
            val target = normalizeForMatch(targetName)
            if (target.isBlank()) {
                return@withContext BoxArtCandidateResult(
                    message = "Enter a title to search the catalog.",
                )
            }
            val tokens = matchTokens(targetName)
            val scored = index.all.asSequence()
                .mapNotNull { art ->
                    val relevance = if (trimmedQuery.isBlank()) {
                        titleRelevance(target, tokens, art, game)
                    } else {
                        searchRelevance(target, tokens, art)
                    }
                    if (relevance < MIN_CANDIDATE_RELEVANCE) null else art to relevance
                }
                .sortedWith(
                    compareByDescending<Pair<IndexedArt, Float>> { it.second }
                        .thenBy { it.first.name.length }
                        .thenBy { it.first.name },
                )
                .distinctBy { it.first.name to it.first.repo }
                .take(limit)
                .toList()

            val candidates = scored.map { (art, relevance) ->
                BoxArtCandidate(
                    name = art.name,
                    repo = art.repo,
                    region = art.region.ifBlank { "Region not tagged" },
                    relevance = (relevance.coerceIn(0f, 1f) * 100f).toInt(),
                )
            }
            BoxArtCandidateResult(
                candidates = candidates,
                message = when {
                    candidates.isNotEmpty() -> null
                    trimmedQuery.isBlank() ->
                        "No near matches for \"${game.title}\". Search the catalog by title."
                    else ->
                        "No catalog titles contain \"$trimmedQuery\" for this platform."
                },
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Box art candidate search failed for ${game.title}", error)
            BoxArtCandidateResult(
                message = error.message ?: "Could not read the box art catalog.",
            )
        }
    }

    /**
     * Downloads the exact catalog entry the user picked. The candidate must
     * still exist in the freshly loaded index, so no arbitrary URL can be
     * injected through the picker.
     */
    suspend fun fetchCandidate(
        game: Game,
        candidate: BoxArtCandidate,
    ): BoxArtResult = withContext(Dispatchers.IO) {
        val (platformKey, unavailable) = platformKeyOrMessage(game)
        if (platformKey == null) {
            return@withContext BoxArtResult(null, null, unavailable.orEmpty())
        }
        try {
            val index = loadIndex(platformKey)
            val art = index.all.firstOrNull {
                it.name == candidate.name && it.repo == candidate.repo
            } ?: return@withContext BoxArtResult(
                null,
                null,
                "That catalog entry is no longer available. Search again.",
            )
            storeMatch(game, art)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Box art candidate download failed for ${game.title}", error)
            BoxArtResult(null, null, error.message ?: "Box art download failed.")
        }
    }

    private fun platformKeyOrMessage(game: Game): Pair<String?, String?> {
        if (game.romUri == null) {
            return null to "Android apps use their own launcher icon; box art applies to ROMs."
        }
        val platformKey = game.romPlatformKey
            ?: return null to "No ROM platform is mapped for this file."
        if (platformKey == "archive") {
            return null to "Compressed archives have no platform match. Extract the ROM and rescan."
        }
        if (!BOX_ART_REPOS.containsKey(platformKey)) {
            return null to "Box art is not available for ${game.developer} in this build."
        }
        return platformKey to null
    }

    /**
     * Fetches every ROM that has no cached cover. The batch continues when a
     * single title misses, and reports progress through [progress].
     */
    fun fetchMissing(games: List<Game>) {
        if (batchJob?.isActive == true) return
        batchJob = scope.launch {
            val roms = games
                .filter { it.romUri != null && BOX_ART_REPOS.containsKey(it.romPlatformKey) }
                .distinctBy { it.id }
            val pending = roms.filter { cachedPath(it.id) == null }
            if (pending.isEmpty()) {
                _progress.value = BoxArtProgress(
                    running = false,
                    total = 0,
                    message = if (roms.isEmpty()) {
                        "No ROMs with box art catalogs are in the library yet."
                    } else {
                        "All ${roms.size} ROMs already have cached box art."
                    },
                )
                return@launch
            }

            _progress.value = BoxArtProgress(
                running = true,
                total = pending.size,
                phase = "Preparing the box art catalog…",
            )
            var found = 0
            var failed = 0
            try {
                val groups = pending.groupBy { it.romPlatformKey.orEmpty() }
                val indexes = mutableMapOf<String, PlatformIndex>()
                groups.keys.forEach { platformKey ->
                    ensureActive()
                    _progress.update {
                        it.copy(phase = "Reading the ${platformLabel(platformKey)} catalog…")
                    }
                    try {
                        indexes[platformKey] = loadIndex(platformKey)
                    } catch (error: Exception) {
                        Log.w(TAG, "Box art catalog unavailable for $platformKey", error)
                        val skipped = groups[platformKey].orEmpty().size
                        failed += skipped
                        _progress.update {
                            it.copy(completed = it.completed + skipped)
                        }
                    }
                }
                indexes.forEach { (platformKey, index) ->
                    ensureActive()
                    _progress.update {
                        it.copy(phase = "Fetching ${platformLabel(platformKey)} covers…")
                    }
                    groups[platformKey].orEmpty().chunked(BATCH_CONCURRENCY).forEach { chunk ->
                        ensureActive()
                        val results = coroutineScope {
                            chunk.map { game ->
                                async { game to fetchWithIndex(game, index) }
                            }.awaitAll()
                        }
                        results.forEach { (game, result) ->
                            if (result.path != null) {
                                found += 1
                            } else {
                                failed += 1
                                Log.i(TAG, "No box art for ${game.title}: ${result.message}")
                            }
                            _progress.update {
                                it.copy(completed = it.completed + 1, found = found, failed = failed)
                            }
                        }
                    }
                }
                _progress.update {
                    it.copy(
                        running = false,
                        phase = null,
                        message = "Box art scan finished · $found found · $failed missed",
                    )
                }
            } catch (error: CancellationException) {
                _progress.update {
                    it.copy(
                        running = false,
                        phase = null,
                        message = "Box art fetch cancelled · $found cached so far",
                    )
                }
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Box art batch failed", error)
                _progress.update {
                    it.copy(
                        running = false,
                        phase = null,
                        message = error.message ?: "Box art scan failed.",
                    )
                }
            }
        }
    }

    fun cancel() {
        batchJob?.cancel()
    }

    fun clearFor(gameId: String) {
        val entry = synchronized(lock) {
            val current = entries[gameId]
            if (current != null) {
                entries = entries - gameId
                saveEntries(entries)
                _covers.value = entries.mapValues { it.value.path }
            }
            current
        }
        entry?.let {
            val length = runCatching { File(it.path).length() }.getOrDefault(0L)
            runCatching { File(it.path).delete() }
            _cacheBytes.value = (_cacheBytes.value - length).coerceAtLeast(0L)
            _changes.tryEmit(gameId)
        }
    }

    fun clearAll() {
        synchronized(lock) {
            entries.values.forEach { runCatching { File(it.path).delete() } }
            entries = emptyMap()
            saveEntries(emptyMap())
            _covers.value = emptyMap()
            _cacheBytes.value = 0L
            indexDir.listFiles()?.forEach { runCatching { it.delete() } }
        }
        _changes.tryEmit(CLEAR_ALL)
    }

    private suspend fun fetchWithIndex(game: Game, index: PlatformIndex): BoxArtResult {
        val match = match(index, game)
            ?: return BoxArtResult(
                null,
                null,
                "No box art match found for ${game.title}. Search the catalog to pick one.",
            )
        return storeMatch(game, match)
    }

    private suspend fun storeMatch(game: Game, match: IndexedArt): BoxArtResult {
        val sourceUrl = "https://raw.githubusercontent.com/libretro-thumbnails/" +
            "${match.repo}/master/Named_Boxarts/${Uri.encode("${match.name}.png")}"
        return try {
            val bytes = downloadLimited(sourceUrl, MAX_IMAGE_BYTES)
            if (bytes.size < 8 ||
                bytes[0] != 0x89.toByte() ||
                bytes[1] != 0x50.toByte() ||
                bytes[2] != 0x4E.toByte() ||
                bytes[3] != 0x47.toByte()
            ) {
                return BoxArtResult(null, null, "The matched box art was not a PNG image.")
            }
            val bitmap = decodeScaled(bytes) ?: run {
                return BoxArtResult(null, null, "The matched box art could not be decoded.")
            }
            saveBitmap(game.id, bitmap)
            val file = File(boxArtDir, "${game.id}.webp")
            val entry = BoxArtEntry(
                path = file.absolutePath,
                sourceUrl = sourceUrl,
                matchedName = match.name,
                fetchedAtMs = System.currentTimeMillis(),
            )
            synchronized(lock) {
                val previousLength = entries[game.id]
                    ?.let { runCatching { File(it.path).length() }.getOrDefault(0L) }
                    ?: 0L
                entries = entries + (game.id to entry)
                saveEntries(entries)
                _covers.value = entries.mapValues { it.value.path }
                _cacheBytes.value =
                    (_cacheBytes.value + file.length() - previousLength).coerceAtLeast(0L)
            }
            _changes.tryEmit(game.id)
            Log.i(
                TAG,
                "Cached box art for ${game.title} from ${match.name} (${file.length()} bytes)",
            )
            BoxArtResult(file.absolutePath, match.name, "Box art added for ${game.title}")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not download box art for ${game.title}", error)
            BoxArtResult(null, null, error.message ?: "Box art download failed.")
        }
    }

    private suspend fun loadIndex(platformKey: String): PlatformIndex {
        val repos = BOX_ART_REPOS[platformKey]
            ?: throw IllegalStateException("No box art catalog for this platform.")
        val indexes = ArrayList<PlatformIndex>()
        var lastError: Exception? = null
        repos.forEach { repo ->
            try {
                indexes += loadRepoIndex(repo)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                lastError = error
                Log.w(TAG, "Box art catalog unavailable for $repo", error)
            }
        }
        if (indexes.isEmpty()) {
            throw IllegalStateException(
                "Could not load the ${platformLabel(platformKey)} box art catalog: " +
                    (lastError?.message ?: "network error"),
            )
        }
        return mergeIndexes(indexes)
    }

    private suspend fun loadRepoIndex(repo: String): PlatformIndex {
        val cached = readIndex(repo)
        val now = System.currentTimeMillis()
        if (cached != null && now - cached.fetchedAtMs < INDEX_TTL_MS) {
            return buildIndex(cached.names, repo)
        }
        return try {
            val names = fetchIndex(repo)
            if (names.isEmpty()) throw IllegalStateException("The box art catalog is empty.")
            writeIndex(repo, names)
            buildIndex(names, repo)
        } catch (error: Exception) {
            if (cached != null) {
                Log.w(TAG, "Using a stale box art index for $repo", error)
                buildIndex(cached.names, repo)
            } else {
                throw error
            }
        }
    }

    private fun mergeIndexes(indexes: List<PlatformIndex>): PlatformIndex {
        if (indexes.size == 1) return indexes.first()
        val byNormalized = HashMap<String, MutableList<IndexedArt>>()
        val byBucket = HashMap<String, MutableList<IndexedArt>>()
        val all = ArrayList<IndexedArt>()
        indexes.forEach { index ->
            all += index.all
            index.byNormalized.forEach { (key, values) ->
                byNormalized.getOrPut(key) { ArrayList() } += values
            }
            index.byBucket.forEach { (key, values) ->
                byBucket.getOrPut(key) { ArrayList() } += values
            }
        }
        return PlatformIndex(byNormalized, byBucket, all)
    }

    private suspend fun fetchIndex(repo: String): List<String> {
        val url = URL(
            "https://api.github.com/repos/libretro-thumbnails/$repo/" +
                "git/trees/master?recursive=1",
        )
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Astra/${appVersion()}")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Accept-Encoding", "identity")
        }
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                val remaining = connection.getHeaderField("X-RateLimit-Remaining")
                val detail = if (code == 403 && remaining == "0") {
                    "GitHub API rate limit reached. Try again later."
                } else {
                    "GitHub returned HTTP $code."
                }
                throw IllegalStateException(detail)
            }
            val body = readLimited(connection.inputStream, MAX_INDEX_BYTES)
            val json = JSONObject(body.toString(Charsets.UTF_8))
            if (json.optBoolean("truncated")) {
                Log.w(TAG, "GitHub returned a truncated tree for $repo")
            }
            val tree = json.optJSONArray("tree") ?: return emptyList()
            val names = ArrayList<String>()
            for (index in 0 until tree.length()) {
                val item = tree.optJSONObject(index) ?: continue
                val path = item.optString("path")
                if (!path.startsWith("Named_Boxarts/")) continue
                val name = path.removePrefix("Named_Boxarts/")
                if (!name.endsWith(".png", ignoreCase = true)) continue
                names += name.removeSuffix(".png").removeSuffix(".PNG")
            }
            Log.i(TAG, "Loaded $repo catalog with ${names.size} covers")
            return names
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun downloadLimited(url: String, limit: Long): ByteArray {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Astra/${appVersion()}")
            setRequestProperty("Accept", "image/png,image/*;q=0.8")
        }
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Box art download returned HTTP $code.")
            }
            val type = connection.contentType.orEmpty()
            if (!type.startsWith("image/", ignoreCase = true)) {
                throw IllegalStateException("The box art source returned $type.")
            }
            val declared = connection.contentLengthLong
            if (declared > limit) {
                throw IllegalStateException("The box art image is larger than ${limit / 1024} KB.")
            }
            return readLimited(connection.inputStream, limit)
        } finally {
            connection.disconnect()
        }
    }

    private fun readLimited(stream: java.io.InputStream, limit: Long): ByteArray {
        return stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > limit) {
                    throw IllegalStateException("The response exceeded ${limit / 1024} KB.")
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
    }

    private fun decodeScaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_IMAGE_DIMENSION) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        val longest = max(decoded.width, decoded.height)
        if (longest <= MAX_IMAGE_DIMENSION) return decoded
        val scale = MAX_IMAGE_DIMENSION.toFloat() / longest
        val width = (decoded.width * scale).toInt().coerceAtLeast(1)
        val height = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(decoded, width, height, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun saveBitmap(gameId: String, bitmap: Bitmap) {
        boxArtDir.mkdirs()
        val target = File(boxArtDir, "$gameId.webp")
        val temp = File(boxArtDir, "$gameId.webp.tmp")
        try {
            FileOutputStream(temp).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 86, output)) {
                    throw IllegalStateException("The box art image could not be encoded.")
                }
                output.flush()
            }
            if (target.exists() && !target.delete()) {
                throw IllegalStateException("The old box art file could not be replaced.")
            }
            if (!temp.renameTo(target)) {
                throw IllegalStateException("The box art file could not be saved.")
            }
        } finally {
            bitmap.recycle()
            if (temp.exists()) temp.delete()
        }
    }

    private fun buildIndex(names: List<String>, repo: String): PlatformIndex {
        val byNormalized = HashMap<String, MutableList<IndexedArt>>(names.size)
        val byBucket = HashMap<String, MutableList<IndexedArt>>(names.size)
        val all = ArrayList<IndexedArt>(names.size)
        names.forEach { name ->
            val normalized = normalizeForMatch(name)
            if (normalized.isEmpty()) return@forEach
            val bucket = matchTokens(name).firstOrNull() ?: return@forEach
            val art = IndexedArt(name, normalized, bucket, regionOf(name), repo)
            all += art
            byNormalized.getOrPut(normalized) { ArrayList() } += art
            byBucket.getOrPut(bucket) { ArrayList() } += art
        }
        return PlatformIndex(
            byNormalized = byNormalized.mapValues { it.value.toList() },
            byBucket = byBucket.mapValues { it.value.toList() },
            all = all,
        )
    }

    private fun match(index: PlatformIndex, game: Game): IndexedArt? {
        // The display title has already lost its shelf number, but the raw file
        // name is kept as a fallback for catalogs that index the numbered form.
        val targets = buildList {
            add(normalizeForMatch(game.title))
            game.romFileName?.substringBeforeLast('.')?.let { add(normalizeForMatch(it)) }
        }.filter { it.isNotBlank() }.distinct()
        if (targets.isEmpty()) return null

        targets.forEach { target ->
            index.byNormalized[target]?.let { return pick(it, game) }
            if (target.endsWith("1")) {
                val base = target.removeSuffix("1")
                index.byNormalized[base]?.let { return pick(it, game) }
            }
        }

        val tokenSources = buildList {
            add(game.title)
            game.romFileName?.substringBeforeLast('.')?.let { add(it) }
        }
        val bucket = tokenSources
            .firstNotNullOfOrNull { matchTokens(it).firstOrNull() }
            ?: return null
        val pool = index.byBucket[bucket] ?: return null
        var best: IndexedArt? = null
        var bestScore = 0.0
        pool.forEach { candidate ->
            val similarity = targets.maxOf { target -> similarity(target, candidate.normalized) }
            if (similarity < FUZZY_THRESHOLD) return@forEach
            val score = similarity + regionScore(candidate, game) / 1000.0
            if (score > bestScore) {
                best = candidate
                bestScore = score
            }
        }
        return best
    }

    private fun pick(candidates: List<IndexedArt>, game: Game): IndexedArt? {
        return candidates.maxWithOrNull(
            compareBy<IndexedArt> { regionScore(it, game) }
                .thenByDescending { it.name.length },
        )
    }

    private fun regionScore(candidate: IndexedArt, game: Game): Int {
        val userRegion = regionOf(game.romFileName ?: game.title).lowercase(Locale.US)
        val candidateRegion = candidate.region.lowercase(Locale.US)
        if (userRegion.isNotBlank()) {
            when {
                candidateRegion.contains(userRegion) -> return 60
                userRegion.contains("usa") &&
                    (candidateRegion.contains("world") || candidateRegion.contains("europe")) ->
                    return 35
                userRegion.contains("europe") &&
                    (candidateRegion.contains("world") || candidateRegion.contains("usa")) ->
                    return 30
            }
            return 0
        }
        return when {
            candidateRegion.contains("usa") || candidateRegion.contains("world") -> 40
            candidateRegion.contains("europe") -> 30
            candidateRegion.contains("japan") -> 10
            else -> 5
        }
    }

    private fun normalizeForMatch(name: String): String {
        var value = name.replace(TAG_REGEX, " ")
        value = RomTitleCleaner.stripLeadingIndex(value).lowercase(Locale.US)
            .replace("&", " and ")
        value = value.replace(Regex("[^a-z0-9]+"), " ")
        return value.split(' ')
            .filter { it.isNotBlank() && it !in MATCH_STOPWORDS }
            .joinToString(separator = "")
    }

    private fun matchTokens(name: String): List<String> {
        var value = name.replace(TAG_REGEX, " ")
        value = RomTitleCleaner.stripLeadingIndex(value).lowercase(Locale.US)
            .replace("&", " and ")
        return value.replace(Regex("[^a-z0-9]+"), " ")
            .split(' ')
            .filter { it.isNotBlank() && it.length > 1 && it !in MATCH_STOPWORDS }
    }

    private fun regionOf(name: String): String {
        return TAG_REGEX.findAll(name)
            .map { it.value.trim('(', ')', '[', ']') }
            .joinToString(" ")
    }

    private fun titleRelevance(
        target: String,
        tokens: List<String>,
        art: IndexedArt,
        game: Game,
    ): Float {
        if (art.normalized == target) return 1f
        if (target.length >= 3 && art.normalized.startsWith(target)) return 0.97f
        if (art.normalized.length >= 3 && target.startsWith(art.normalized)) return 0.95f
        val raw = rawSimilarity(target, art.normalized)
        val dice = tokenDice(tokens, matchTokens(art.name))
        return (maxOf(raw, dice * 0.94f) + regionScore(art, game) / 1000f)
            .coerceIn(0f, 1f)
    }

    private fun searchRelevance(
        target: String,
        tokens: List<String>,
        art: IndexedArt,
    ): Float {
        val candidateTokens = matchTokens(art.name)
        val fullMatch = art.normalized.contains(target)
        val tokenMatch = tokens.isNotEmpty() && tokens.all { queryToken ->
            candidateTokens.any { candidate -> tokenMatches(queryToken, candidate) }
        }
        if (!fullMatch && !tokenMatch) return 0f
        if (art.normalized == target) return 1f
        if (art.normalized.startsWith(target)) return 0.96f
        if (fullMatch) return 0.9f
        val coverage = tokens.count { queryToken ->
            candidateTokens.any { candidate -> tokenMatches(queryToken, candidate) }
        }.toFloat() / tokens.size
        return 0.55f + 0.35f * coverage
    }

    private fun tokenMatches(queryToken: String, candidate: String): Boolean {
        if (queryToken == candidate) return true
        if (queryToken.length >= 3 && candidate.startsWith(queryToken)) return true
        return candidate.length >= 3 && queryToken.startsWith(candidate)
    }

    private fun tokenDice(left: List<String>, right: List<String>): Float {
        if (left.isEmpty() || right.isEmpty()) return 0f
        val matches = left.count { token ->
            right.any { candidate -> tokenMatches(token, candidate) }
        }
        return (2f * matches) / (left.size + right.size)
    }

    private fun rawSimilarity(left: String, right: String): Float {
        val longest = max(left.length, right.length)
        if (longest == 0) return 1f
        return (1f - levenshtein(left, right).toFloat() / longest).coerceIn(0f, 1f)
    }

    private fun similarity(left: String, right: String): Double {
        if (left == right) return 1.0
        val longest = max(left.length, right.length)
        if (longest == 0) return 1.0
        if (abs(left.length - right.length) > longest * 0.12) return 0.0
        return 1.0 - levenshtein(left, right).toDouble() / longest
    }

    private fun levenshtein(left: String, right: String): Int {
        if (left.isEmpty()) return right.length
        if (right.isEmpty()) return left.length
        var previous = IntArray(right.length + 1) { it }
        var current = IntArray(right.length + 1)
        left.forEachIndexed { leftIndex, leftChar ->
            current[0] = leftIndex + 1
            right.forEachIndexed { rightIndex, rightChar ->
                val cost = if (leftChar == rightChar) 0 else 1
                current[rightIndex + 1] = min(
                    min(current[rightIndex] + 1, previous[rightIndex + 1] + 1),
                    previous[rightIndex] + cost,
                )
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[right.length]
    }

    private fun readIndex(platformKey: String): CachedIndex? {
        val file = File(indexDir, "$platformKey.txt")
        if (!file.isFile) return null
        return runCatching {
            val lines = file.readLines()
            val stamp = lines.firstOrNull()
                ?.removePrefix("# fetchedAt=")
                ?.toLongOrNull()
                ?: 0L
            CachedIndex(stamp, lines.drop(1).filter { it.isNotBlank() })
        }.getOrNull()
    }

    private fun writeIndex(platformKey: String, names: List<String>) {
        indexDir.mkdirs()
        val file = File(indexDir, "$platformKey.txt")
        val temp = File(indexDir, "$platformKey.txt.tmp")
        temp.writeText(
            buildString {
                append("# fetchedAt=")
                append(System.currentTimeMillis())
                append('\n')
                names.forEach { append(it).append('\n') }
            },
        )
        if (file.exists()) file.delete()
        temp.renameTo(file)
    }

    private fun readEntries(): Map<String, BoxArtEntry> {
        val raw = preferences.getString(KEY_ENTRIES, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { gameId ->
                    val item = json.optJSONObject(gameId) ?: return@forEach
                    val path = item.optString("path")
                    if (path.isBlank()) return@forEach
                    put(
                        gameId,
                        BoxArtEntry(
                            path = path,
                            sourceUrl = item.optString("sourceUrl"),
                            matchedName = item.optString("matchedName"),
                            fetchedAtMs = item.optLong("fetchedAtMs"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveEntries(next: Map<String, BoxArtEntry>) {
        val json = JSONObject()
        next.forEach { (gameId, entry) ->
            json.put(
                gameId,
                JSONObject()
                    .put("path", entry.path)
                    .put("sourceUrl", entry.sourceUrl)
                    .put("matchedName", entry.matchedName)
                    .put("fetchedAtMs", entry.fetchedAtMs),
            )
        }
        preferences.edit().putString(KEY_ENTRIES, json.toString()).apply()
    }

    private fun platformLabel(platformKey: String): String = when (platformKey) {
        "nes" -> "NES"
        "snes" -> "SNES"
        "n64" -> "N64"
        "genesis" -> "Genesis"
        "gb" -> "Game Boy"
        "gba" -> "Game Boy Advance"
        "ps1" -> "PlayStation"
        "psp" -> "PSP"
        "gamecube" -> "GameCube"
        "wii" -> "Wii"
        "gcwii" -> "GameCube / Wii"
        "3ds" -> "Nintendo 3DS"
        else -> "ROM"
    }

    private fun appVersion(): String = runCatching {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "0" }

    companion object {
        private const val TAG = "AstraBoxArt"
        private const val KEY_ENTRIES = "boxart_entries"
        private const val CLEAR_ALL = "*"
        private const val INDEX_TTL_MS = 14L * 24L * 60L * 60L * 1000L
        private const val MAX_IMAGE_BYTES = 12L * 1024L * 1024L
        private const val MAX_INDEX_BYTES = 24L * 1024L * 1024L
        private const val MAX_IMAGE_DIMENSION = 900
        private const val BATCH_CONCURRENCY = 4
        private const val FUZZY_THRESHOLD = 0.94
        private const val MIN_CANDIDATE_RELEVANCE = 0.24f

        private val MATCH_STOPWORDS = setOf("the", "and", "a", "of")
        private val TAG_REGEX = Regex("\\([^)]*\\)|\\[[^]]*]")

        /**
         * Platform keys come from LibraryRepository. Each maps to one or more
         * libretro-thumbnails repositories. The catalog is public and keyless.
         * `rvz` files share one library key, so both disc catalogs are merged.
         */
        private val BOX_ART_REPOS: Map<String, List<String>> = mapOf(
            "nes" to listOf("Nintendo_-_Nintendo_Entertainment_System"),
            "snes" to listOf("Nintendo_-_Super_Nintendo_Entertainment_System"),
            "n64" to listOf("Nintendo_-_Nintendo_64"),
            "genesis" to listOf("Sega_-_Mega_Drive_-_Genesis"),
            "gb" to listOf("Nintendo_-_Game_Boy"),
            "gba" to listOf("Nintendo_-_Game_Boy_Advance"),
            "ps1" to listOf("Sony_-_PlayStation"),
            "psp" to listOf("Sony_-_PlayStation_Portable"),
            "gamecube" to listOf("Nintendo_-_GameCube"),
            "wii" to listOf("Nintendo_-_Wii"),
            "gcwii" to listOf("Nintendo_-_GameCube", "Nintendo_-_Wii"),
            "3ds" to listOf("Nintendo_-_Nintendo_3DS"),
        )
    }
}
