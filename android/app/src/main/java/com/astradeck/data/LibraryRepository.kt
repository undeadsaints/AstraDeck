package com.astradeck.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import com.astradeck.emulation.EmbeddedCoreCatalog
import com.astradeck.emulation.EmbeddedPlayerActivity
import com.astradeck.model.ArtMotif
import com.astradeck.model.Compatibility
import com.astradeck.model.Game
import com.astradeck.model.GameCategory
import com.astradeck.model.GameSource
import com.astradeck.model.LaunchEvent
import com.astradeck.model.formatBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class RomFolder(
    val uri: String,
    val name: String,
)

private data class RomPlatform(
    val label: String,
    val emulatorId: String,
    val extensions: Set<String>,
)

private data class RomPlatformMatch(
    val key: String,
    val platform: RomPlatform,
)

/**
 * Platform matching decides which emulator and which automatic RetroArch core
 * a ROM receives. Core filenames and alternatives live in RetroArchCoreCatalog
 * so the detail screen can offer a per-game override.
 */
private val RomPlatforms: Map<String, RomPlatform> = mapOf(
    "nes" to RomPlatform("NES", "retroarch", setOf("nes", "fds", "unf", "unif")),
    "snes" to RomPlatform(
        "SNES", "retroarch", setOf("sfc", "smc", "swc", "fig", "bs"),
    ),
    "n64" to RomPlatform(
        "Nintendo 64", "retroarch", setOf("n64", "z64", "v64"),
    ),
    "genesis" to RomPlatform(
        "Genesis", "retroarch", setOf("md", "gen", "smd", "32x"),
    ),
    "sms" to RomPlatform("Master System", "retroarch", setOf("sms", "sg")),
    "gamegear" to RomPlatform("Game Gear", "retroarch", setOf("gg")),
    "gb" to RomPlatform("Game Boy", "retroarch", setOf("gb", "gbc")),
    "gba" to RomPlatform("Game Boy Advance", "retroarch", setOf("gba")),
    "ps1" to RomPlatform("PlayStation", "retroarch", setOf("cue", "m3u")),
    "psp" to RomPlatform("PSP", "ppsspp", setOf("cso", "cso2")),
    "gamecube" to RomPlatform("GameCube", "dolphin", setOf("gcm")),
    "wii" to RomPlatform("Wii", "dolphin", setOf("wbfs", "wad")),
    "gcwii" to RomPlatform("GameCube / Wii", "dolphin", setOf("rvz")),
    "3ds" to RomPlatform("Nintendo 3DS", "azahar", setOf("3ds", "cia", "cci", "cxi", "3dsx")),
    "arcade" to RomPlatform("Arcade", "retroarch", emptySet()),
    "archive" to RomPlatform("Compressed ROM", "retroarch", setOf("zip")),
)

private val AMBIGUOUS_DISC_EXTENSIONS = setOf("iso", "pbp", "chd")

class LibraryRepository(
    private val context: Context,
    private val preferences: SharedPreferences,
    private val emulators: EmulatorRepository,
    private val sessions: PlaySessionRepository? = null,
    private val playStats: PlayStatsRepository? = null,
    private val achievements: RetroAchievementsRepository? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val packageManager = context.packageManager

    private val _games = MutableStateFlow<List<Game>>(emptyList())
    val games: StateFlow<List<Game>> = _games.asStateFlow()

    private val _romFolders = MutableStateFlow(readRomFolders())
    val romFolders: StateFlow<List<RomFolder>> = _romFolders.asStateFlow()

    private val _events = MutableStateFlow(readEvents())
    val events: StateFlow<List<LaunchEvent>> = _events.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var scanJob: Job? = null

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.data?.scheme == "package") refresh()
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(packageReceiver, filter)
            }
        }
        playStats?.let { stats ->
            scope.launch {
                stats.stats.collect { values ->
                    _games.update { games ->
                        games.map { game ->
                            val entry = values[game.id]
                            game.copy(
                                playtimeMinutes = entry?.playtimeMinutes ?: 0,
                                playSessionCount = entry?.sessions ?: 0,
                                lastPlayedEpochMs = maxOf(
                                    game.lastPlayedEpochMs,
                                    entry?.lastPlayedMs ?: 0L,
                                ),
                            )
                        }
                    }
                }
            }
        }
        achievements?.let { repository ->
            scope.launch {
                repository.progress.collect { values ->
                    _games.update { games ->
                        games.map { game -> game.copy(achievement = values[game.id]) }
                    }
                }
            }
        }
        refresh()
    }

    fun refresh() {
        if (scanJob?.isActive == true) return
        scanJob = scope.launch {
            _scanning.value = true
            _error.value = null
            val scanned = runCatching { scan() }
            scanned.exceptionOrNull()?.let { _error.value = it.message ?: "Library scan failed" }
            scanned.getOrNull()?.let { games ->
                val liveProgress = achievements?.progress?.value.orEmpty()
                val merged = if (liveProgress.isEmpty()) {
                    games
                } else {
                    games.map { game -> game.copy(achievement = liveProgress[game.id]) }
                }
                _games.value = merged
                achievements?.onGamesChanged(merged)
            }
            _scanning.value = false
        }
    }

    private fun scan(): List<Game> {
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= 33) {
            packageManager.queryIntentActivities(
                launchIntent,
                PackageManager.ResolveInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launchIntent, 0)
        }
        val byPackage = LinkedHashMap<String, android.content.pm.ResolveInfo>()
        resolved.forEach { info ->
            val packageName = info.activityInfo?.packageName ?: return@forEach
            byPackage.putIfAbsent(packageName, info)
        }

        val launches = readLaunchTimes()
        val result = ArrayList<Game>()
        byPackage.forEach { (packageName, info) ->
            val appInfo = info.activityInfo?.applicationInfo ?: return@forEach
            if (packageName == context.packageName) return@forEach
            if (!appInfo.enabled) return@forEach
            val emulator = EmulatorRegistry.forPackage(packageName)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val isGame = appInfo.category == ApplicationInfo.CATEGORY_GAME
            if (isSystem && !isUpdatedSystem && emulator == null && !isGame) return@forEach

            val label = runCatching { info.loadLabel(packageManager).toString() }.getOrDefault(packageName)
            if (label.isBlank()) return@forEach
            val versionName = runCatching {
                if (Build.VERSION.SDK_INT >= 33) {
                    packageManager.getPackageInfo(
                        packageName,
                        PackageManager.PackageInfoFlags.of(0L),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getPackageInfo(packageName, 0)
                }
            }.getOrNull()?.versionName
            val installTime = runCatching {
                if (Build.VERSION.SDK_INT >= 33) {
                    packageManager.getPackageInfo(
                        packageName,
                        PackageManager.PackageInfoFlags.of(0L),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getPackageInfo(packageName, 0)
                }
            }.getOrNull()?.firstInstallTime ?: 0L
            val sizeBytes = runCatching {
                var total = File(appInfo.sourceDir).length()
                appInfo.splitSourceDirs?.forEach { path -> total += File(path).length() }
                total
            }.getOrDefault(0L)
            val category = when {
                emulator != null -> GameCategory.EMULATOR
                isGame -> GameCategory.GAME
                else -> GameCategory.APP
            }
            val lastLaunch = launches[packageName] ?: 0L
            val genre = when (category) {
                GameCategory.EMULATOR -> "Emulator · ${emulator?.systems.orEmpty()}"
                GameCategory.GAME -> "Android game"
                GameCategory.APP -> "Android app"
            }
            val tagline = when (category) {
                GameCategory.EMULATOR -> "Play ${emulator?.systems.orEmpty()} from one library"
                GameCategory.GAME -> "Installed on this device · launched through Android"
                GameCategory.APP -> "Installed app · available to the frontend"
            }
            val description = when (category) {
                GameCategory.EMULATOR -> {
                    "${label} is installed on this device. Astra can launch the emulator " +
                        "directly and hand ROM files to it with a scoped Android content URI. " +
                        "The emulator manages its own cores and BIOS files."
                }
                else -> {
                    "$label is installed on this device. Astra launches it with the " +
                        "standard Android launcher intent and keeps per-app launch history " +
                        "locally on the device."
                }
            }
            result += Game(
                id = packageName,
                title = label,
                source = if (emulator != null) GameSource.EMULATOR else GameSource.ANDROID,
                developer = versionName?.let { "v$it" } ?: packageName,
                releaseYear = 0,
                playtimeMinutes = playStats?.minutesFor(packageName) ?: 0,
                playSessionCount = playStats?.statsFor(packageName)?.sessions ?: 0,
                lastPlayed = relativeTime(lastLaunch),
                sizeGb = sizeBytes.toDouble() / (1024.0 * 1024.0 * 1024.0),
                compatibility = Compatibility.VERIFIED,
                installed = true,
                tagline = tagline,
                description = description,
                palette = paletteFor(packageName),
                motif = motifFor(packageName),
                genre = genre,
                engine = if (category == GameCategory.EMULATOR) "Standalone emulator" else "Native Android",
                runtime = "Android ${Build.VERSION.RELEASE} · ${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}",
                driver = "System graphics",
                network = "Direct",
                controls = "Touch + gamepad",
                storage = "${formatBytes(sizeBytes)} · Internal",
                packageName = packageName,
                versionName = versionName,
                category = category,
                lastPlayedEpochMs = lastLaunch,
                installPath = appInfo.sourceDir,
                installedAtEpochMs = installTime,
            )
        }
        result += scanRoms()
        return result.sortedWith(
            compareBy<Game> { it.category == GameCategory.APP }
                .thenByDescending { it.lastPlayedEpochMs }
                .thenBy { it.title.lowercase(Locale.US) },
        )
    }

    /**
     * Recursively scans user-granted document trees. SAF keeps the ROMs in
     * place and grants Astra read access, so nothing is copied or moved.
     */
    private fun scanRoms(): List<Game> {
        val launches = readLaunchTimes()
        val coreOverrides = readCoreOverrides()
        val embeddedCoreOverrides = readEmbeddedCoreOverrides()
        val result = ArrayList<Game>()
        val seen = HashSet<String>()

        readRomFolders().forEach { folder ->
            val treeUri = runCatching { Uri.parse(folder.uri) }.getOrNull() ?: return@forEach
            val rootId = runCatching {
                DocumentsContract.getTreeDocumentId(treeUri)
            }.getOrNull() ?: return@forEach

            fun walk(documentId: String, depth: Int, path: String) {
                if (depth > 12 || result.size >= MAX_ROM_ENTRIES) return
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri,
                    documentId,
                )
                val cursor = runCatching {
                    context.contentResolver.query(
                        childrenUri,
                        ROM_PROJECTION,
                        null,
                        null,
                        null,
                    )
                }.getOrNull() ?: return

                cursor.use { rows ->
                    while (rows.moveToNext() && result.size < MAX_ROM_ENTRIES) {
                        val childId = rows.getString(0) ?: continue
                        val name = rows.getString(1) ?: continue
                        if (name.isBlank() || name.startsWith(".")) continue
                        val mime = rows.getString(2)
                        val size = if (rows.isNull(3)) 0L else rows.getLong(3)
                        val modified = if (rows.isNull(4)) 0L else rows.getLong(4)

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (name.equals("Android", ignoreCase = true)) continue
                            walk(childId, depth + 1, "$path/$name")
                            continue
                        }

                        val extension = name.substringAfterLast('.', "").lowercase(Locale.US)
                        if (extension.isEmpty()) continue
                        val match = matchRomPlatform(extension, "$path/$name") ?: continue
                        val platform = match.platform
                        val emulatorDef = EmulatorRegistry.defs
                            .firstOrNull { it.id == platform.emulatorId } ?: continue
                        val documentUri = DocumentsContract.buildDocumentUriUsingTree(
                            treeUri,
                            childId,
                        )
                        if (!seen.add(documentUri.toString())) continue

                        val installedPackage = emulatorDef.packageNames
                            .firstOrNull { isPackageInstalled(it) }
                        val assignedPackage = installedPackage ?: emulatorDef.packageName
                        val id = "rom-" + Integer.toHexString(documentUri.toString().hashCode())
                        val lastLaunch = launches["rom:$id"] ?: 0L
                        val title = prettyRomTitle(name)
                        val sizeGb = size.toDouble() / (1024.0 * 1024.0 * 1024.0)
                        val storageLabel = if (size > 0L) {
                            "${formatBytes(size)} · ${folder.name}"
                        } else {
                            "Size unavailable · ${folder.name}"
                        }
                        val relativePath = childId.removePrefix(rootId).trimStart('/')
                        val usesRetroArch = emulatorDef.id == "retroarch"
                        val safPath = if (usesRetroArch) {
                            buildRetroArchSafPath(treeUri, relativePath)
                        } else {
                            null
                        }
                        val defaultCore = if (usesRetroArch) {
                            RetroArchCoreCatalog.defaultFor(match.key)
                        } else {
                            null
                        }
                        val selectedCore = if (usesRetroArch) {
                            coreOverrides[id]
                                ?.let(RetroArchCoreCatalog::find)
                                ?: defaultCore
                        } else {
                            null
                        }
                        val embeddedOptions = EmbeddedCoreCatalog.optionsForPlatform(match.key)
                        val embeddedDefault = embeddedOptions.firstOrNull()
                        val embeddedCore = embeddedCoreOverrides[id]
                            ?.let { chosen -> embeddedOptions.firstOrNull { it.id == chosen } }
                            ?: embeddedDefault

                        result += Game(
                            id = id,
                            title = title,
                            source = GameSource.EMULATOR,
                            developer = platform.label,
                            releaseYear = 0,
                            playtimeMinutes = playStats?.minutesFor(id) ?: 0,
                            playSessionCount = playStats?.statsFor(id)?.sessions ?: 0,
                            achievement = achievements?.progress?.value?.get(id),
                            lastPlayed = relativeTime(lastLaunch),
                            sizeGb = sizeGb,
                            compatibility = Compatibility.PLAYABLE,
                            installed = installedPackage != null,
                            tagline = when {
                                embeddedCore != null ->
                                    "${platform.label} ROM · plays in Astra with " +
                                        embeddedCore.name
                                installedPackage == null ->
                                    "${platform.label} ROM · install ${emulatorDef.name} to play"
                                usesRetroArch && selectedCore != null ->
                                    "${platform.label} ROM · opens in RetroArch with " +
                                        selectedCore.name
                                usesRetroArch ->
                                    "${platform.label} ROM · choose a core in RetroArch"
                                else ->
                                    "${platform.label} ROM · opens in ${emulatorDef.name}"
                            },
                            description = buildString {
                                append(
                                    "$title is a ${platform.label} ROM discovered in " +
                                        "${folder.name}. ",
                                )
                                if (embeddedCore != null) {
                                    append(
                                        "Astra runs it in the on-device ${embeddedCore.name} " +
                                            "core. Video, audio, input, and save RAM stay " +
                                            "inside Astra; the ROM itself stays in the " +
                                            "folder you granted.",
                                    )
                                } else if (usesRetroArch) {
                                    append(
                                        "Astra launches RetroArch's direct-play activity " +
                                            "with a scoped SAF path",
                                    )
                                    if (selectedCore != null) {
                                        append(" and a matched libretro core")
                                    }
                                    append(
                                        ". RetroArch manages its own cores, BIOS files, and " +
                                            "save data; Astra never copies the ROM into " +
                                            "private storage or modifies it.",
                                    )
                                } else {
                                    append(
                                        "Astra hands the file to ${emulatorDef.name} with " +
                                            "a read-only Android content URI. The emulator " +
                                            "manages its own cores, BIOS files, and save data; " +
                                            "Astra never copies the ROM into private " +
                                            "storage or modifies it.",
                                    )
                                }
                            },
                            palette = paletteFor(documentUri.toString()),
                            motif = motifFor(documentUri.toString()),
                            genre = "${platform.label} ROM",
                            engine = embeddedCore?.name ?: emulatorDef.name,
                            runtime = "Android ${Build.VERSION.RELEASE} · " +
                                Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
                            driver = if (embeddedCore != null) {
                                "Astra on-device core"
                            } else {
                                "Emulator-managed"
                            },
                            network = "Direct",
                            controls = "Touch + gamepad",
                            storage = storageLabel,
                            packageName = null,
                            category = GameCategory.GAME,
                            lastPlayedEpochMs = lastLaunch,
                            installedAtEpochMs = modified,
                            romUri = documentUri.toString(),
                            romFileName = name,
                            emulatorPackage = assignedPackage,
                            emulatorName = emulatorDef.name,
                            romTreeUri = treeUri.toString(),
                            romSafPath = safPath,
                            romPlatformKey = match.key,
                            retroArchCore = selectedCore?.file,
                            retroArchCoreName = selectedCore?.name,
                            retroArchCoreDefault = defaultCore?.file,
                            retroArchCoreDefaultName = defaultCore?.name,
                            embeddedCoreId = embeddedCore?.id,
                            embeddedCoreName = embeddedCore?.name,
                            embeddedCoreDefaultId = embeddedDefault?.id,
                            embeddedCoreDefaultName = embeddedDefault?.name,
                        )
                    }
                }
            }

            walk(rootId, 0, folder.name)
        }
        return result
    }

    fun addRomFolder(uri: Uri): String? {
        return try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            val folders = readRomFolders()
            val next = if (folders.any { it.uri == uri.toString() }) {
                folders
            } else {
                folders + RomFolder(uri.toString(), treeDisplayName(uri))
            }
            saveRomFolders(next)
            _romFolders.value = next
            refresh()
            null
        } catch (error: SecurityException) {
            "Android did not grant persistent access to that folder"
        } catch (error: Exception) {
            error.message ?: "Could not add that ROM folder"
        }
    }

    fun removeRomFolder(uri: String) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val next = readRomFolders().filterNot { it.uri == uri }
        saveRomFolders(next)
        _romFolders.value = next
        refresh()
    }

    private fun treeDisplayName(uri: Uri): String = runCatching {
        val documentId = DocumentsContract.getTreeDocumentId(uri)
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(uri, documentId)
        context.contentResolver.query(
            documentUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull().orEmpty().ifBlank { "ROM folder" }

    private fun readRomFolders(): List<RomFolder> {
        val raw = preferences.getString(KEY_ROM_FOLDERS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val uri = item.optString("uri")
                    if (uri.isBlank()) continue
                    add(
                        RomFolder(
                            uri = uri,
                            name = item.optString("name").ifBlank { "ROM folder" },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveRomFolders(folders: List<RomFolder>) {
        val array = JSONArray().apply {
            folders.forEach { folder ->
                put(
                    JSONObject().apply {
                        put("uri", folder.uri)
                        put("name", folder.name)
                    },
                )
            }
        }
        preferences.edit().putString(KEY_ROM_FOLDERS, array.toString()).apply()
    }

    private fun isPackageInstalled(packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
    }.isSuccess

    private fun matchRomPlatform(extension: String, path: String): RomPlatformMatch? {
        val lower = path.lowercase(Locale.US)
        fun hinted(vararg needles: String): Boolean = needles.any { lower.contains(it) }
        fun match(key: String) = RomPlatformMatch(key, RomPlatforms.getValue(key))

        if (hinted("ps2", "playstation 2")) return null

        if (extension in AMBIGUOUS_DISC_EXTENSIONS) {
            if (hinted("psp", "playstation portable")) return match("psp")
            if (hinted("gamecube", "game cube", "/gc/", "ngc")) return match("gamecube")
            if (hinted("wii")) return match("wii")
            if (hinted("ps1", "psx", "playstation")) return match("ps1")
        }

        if (extension == "iso") {
            return if (isPackageInstalled("org.dolphinemu.dolphinemu")) {
                match("gamecube")
            } else if (isPackageInstalled("org.ppsspp.ppsspp")) {
                match("psp")
            } else {
                match("gamecube")
            }
        }

        if (extension == "pbp" || extension == "chd") {
            return match("ps1")
        }

        if (extension == "zip" &&
            hinted("mame", "arcade", "fbneo", "fba", "neogeo", "cps1", "cps2", "capcom")
        ) {
            return match("arcade")
        }

        return RomPlatforms.entries
            .firstOrNull { extension in it.value.extensions }
            ?.let { RomPlatformMatch(it.key, it.value) }
    }

    private fun prettyRomTitle(fileName: String): String {
        val base = fileName.substringBeforeLast('.')
        return RomTitleCleaner.stripLeadingIndex(base)
            .replace('_', ' ')
            .replace('.', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { fileName }
    }

    /**
     * RetroArch serializes SAF content as saf://<encoded tree URI>/<path>.
     * It percent-encodes '%' and '/' in the tree URI, keeps ':' literal, and
     * appends the path below the granted tree without extra encoding.
     */
    private fun buildRetroArchSafPath(treeUri: Uri, relativePath: String): String {
        val encodedTree = Uri.encode(treeUri.toString(), ":")
        return if (relativePath.isBlank()) {
            "saf://$encodedTree"
        } else {
            "saf://$encodedTree/$relativePath"
        }
    }

    /** Cores the detail screen may offer for this ROM's matched platform. */
    fun retroArchCoreOptions(game: Game): List<RetroArchCore> {
        if (!game.usesRetroArch) return emptyList()
        return RetroArchCoreCatalog.forPlatform(game.romPlatformKey)
    }

    /**
     * Stores a per-ROM core override. Passing null (or the platform default)
     * clears the override so the automatic match applies again. The game list
     * is updated in place so the next launch and the detail screen use the new
     * core without a rescan.
     */
    fun setRetroArchCore(gameId: String, coreFile: String?): String? {
        val game = _games.value.firstOrNull { it.id == gameId }
            ?: return "ROM not found in the library"
        if (!game.usesRetroArch) return "Only RetroArch ROMs use a libretro core"
        val options = RetroArchCoreCatalog.forPlatform(game.romPlatformKey)
        if (options.isEmpty()) {
            return "No curated cores are available for ${game.developer}"
        }
        val default = options.first()
        val chosen = when {
            coreFile == null || coreFile == default.file -> null
            else -> options.firstOrNull { it.file == coreFile }?.file
                ?: return "That core does not match ${game.developer}"
        }
        val overrides = readCoreOverrides().toMutableMap()
        if (chosen == null) {
            overrides.remove(gameId)
        } else {
            overrides[gameId] = chosen
        }
        saveCoreOverrides(overrides)
        val selected = chosen?.let(RetroArchCoreCatalog::find) ?: default
        _games.update { list ->
            list.map { item ->
                if (item.id != gameId) {
                    item
                } else {
                    item.copy(
                        retroArchCore = selected.file,
                        retroArchCoreName = selected.name,
                        tagline = "${game.developer} ROM · opens in RetroArch with " +
                            selected.name,
                    )
                }
            }
        }
        return null
    }

    /** Installed core packs first, then bundled cores that match this ROM. */
    fun embeddedCoreOptions(game: Game): List<com.astradeck.emulation.EmbeddedCore> =
        EmbeddedCoreCatalog.optionsForPlatform(game.romPlatformKey)

    /**
     * Stores a per-ROM on-device core choice. Passing null (or the automatic
     * first option) clears the override.
     */
    fun setEmbeddedCore(gameId: String, coreId: String?): String? {
        val game = _games.value.firstOrNull { it.id == gameId }
            ?: return "ROM not found in the library"
        if (game.romUri == null) return "Only ROMs use an on-device core"
        val options = EmbeddedCoreCatalog.optionsForPlatform(game.romPlatformKey)
        if (options.isEmpty()) {
            return "No on-device core is available for ${game.developer}"
        }
        val default = options.first()
        val chosen = when {
            coreId == null || coreId == default.id -> null
            else -> options.firstOrNull { it.id == coreId }?.id
                ?: return "That core does not match ${game.developer}"
        }
        val overrides = readEmbeddedCoreOverrides().toMutableMap()
        if (chosen == null) {
            overrides.remove(gameId)
        } else {
            overrides[gameId] = chosen
        }
        saveEmbeddedCoreOverrides(overrides)
        val selected = chosen?.let(EmbeddedCoreCatalog::byId) ?: default
        _games.update { list ->
            list.map { item ->
                if (item.id != gameId) {
                    item
                } else {
                    val previousName = item.embeddedCoreName
                    item.copy(
                        embeddedCoreId = selected.id,
                        embeddedCoreName = selected.name,
                        engine = selected.name,
                        tagline = "${item.developer} ROM · plays in Astra with " +
                            selected.name,
                        description = if (previousName != null &&
                            previousName != selected.name
                        ) {
                            item.description.replace(
                                "on-device $previousName core",
                                "on-device ${selected.name} core",
                            )
                        } else {
                            item.description
                        },
                    )
                }
            }
        }
        return null
    }

    fun launch(target: Game): String? {
        val rom = target.romUri
        if (rom != null) {
            val embedded = target.embeddedCore
            if (embedded != null && EmbeddedCoreCatalog.isAvailable(context, embedded)) {
                val error = EmbeddedPlayerActivity.start(context, target, embedded)
                if (error == null) {
                    recordLaunch(
                        target,
                        trackProcess = false,
                        embeddedCoreName = embedded.name,
                    )
                }
                return error
            }
            if (!target.installed) {
                return if (embedded != null) {
                    "${embedded.name} is not available. Install or update it in Downloads."
                } else {
                    "${target.emulatorName ?: "The emulator"} is not installed"
                }
            }
            val emulatorPackage = target.emulatorPackage
                ?: return "No emulator is assigned to this ROM"
            val error = if (target.usesRetroArch) {
                val safPath = target.romSafPath
                val core = target.retroArchCore
                when {
                    safPath == null ->
                        "Rescan the ROM folder before launching ${target.title}"
                    core == null ->
                        "No RetroArch core is matched for ${target.developer}. Choose " +
                            "one on the Launch tab or install a core in RetroArch."
                    else -> emulators.launchRetroArch(
                        packageName = emulatorPackage,
                        romSafPath = safPath,
                        coreFile = core,
                        documentUri = Uri.parse(rom),
                        treeUri = target.romTreeUri?.let(Uri::parse),
                    )
                }
            } else {
                emulators.launchRom(
                    packageName = emulatorPackage,
                    romUri = Uri.parse(rom),
                    fileName = target.romFileName,
                )
            }
            if (error == null) recordLaunch(target)
            return error
        }

        val packageName = target.packageName ?: return "App not found"
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?: return "No launcher activity for ${target.title}"
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            recordLaunch(target)
            null
        } catch (error: Exception) {
            error.message ?: "Could not launch ${target.title}"
        }
    }

    fun launch(packageName: String): String? {
        val game = _games.value.firstOrNull { it.packageName == packageName } ?: return "App not found"
        return launch(game)
    }

    fun recordLaunch(
        game: Game,
        trackProcess: Boolean = true,
        embeddedCoreName: String? = null,
    ) {
        val launchKey = game.launchKey
        if (launchKey.isBlank()) return
        val now = System.currentTimeMillis()
        val times = readLaunchTimes().toMutableMap()
        times[launchKey] = now
        preferences.edit()
            .putString(KEY_LAST_LAUNCHES, JSONObject(times as Map<*, *>).toString())
            .apply()

        val event = LaunchEvent(
            packageName = launchKey,
            title = game.title,
            launchedAtEpochMs = now,
            detail = when {
                embeddedCoreName != null -> "ROM opened in the on-device $embeddedCoreName core"
                game.romUri != null -> buildString {
                    append("ROM handed to ${game.emulatorName ?: "the emulator"}")
                    if (game.usesRetroArch && game.retroArchCoreName != null) {
                        append(" · ${game.retroArchCoreName}")
                    }
                }
                game.category == GameCategory.EMULATOR -> "Emulator launched from Astra"
                else -> "Android launcher intent"
            },
        )
        val updated = (listOf(event) + _events.value).take(40)
        _events.value = updated
        preferences.edit()
            .putString(KEY_EVENTS, eventsToJson(updated).toString())
            .apply()

        _games.update { list ->
            list.map { item ->
                if (item.id == game.id) {
                    item.copy(lastPlayed = "Just now", lastPlayedEpochMs = now)
                } else {
                    item
                }
            }
        }
        if (trackProcess) sessions?.begin(game)
    }

    fun openAppInfo(packageName: String): String? = try {
        val intent = Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        null
    } catch (error: Exception) {
        error.message ?: "Could not open app info"
    }

    fun uninstall(packageName: String, title: String): String? = try {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        null
    } catch (error: Exception) {
        error.message ?: "Could not uninstall $title"
    }

    fun gameFor(packageName: String?): Game? =
        _games.value.firstOrNull { it.packageName == packageName }

    private fun readCoreOverrides(): Map<String, String> {
        val raw = preferences.getString(KEY_CORE_OVERRIDES, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { key ->
                    val file = json.optString(key)
                    if (key.isNotBlank() && file.isNotBlank()) put(key, file)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveCoreOverrides(overrides: Map<String, String>) {
        val json = JSONObject()
        overrides.forEach { (gameId, file) -> json.put(gameId, file) }
        preferences.edit().putString(KEY_CORE_OVERRIDES, json.toString()).apply()
    }

    private fun readEmbeddedCoreOverrides(): Map<String, String> {
        val raw = preferences.getString(KEY_EMBEDDED_CORE_OVERRIDES, null)
            ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { key ->
                    val id = json.optString(key)
                    if (key.isNotBlank() && id.isNotBlank()) put(key, id)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveEmbeddedCoreOverrides(overrides: Map<String, String>) {
        val json = JSONObject()
        overrides.forEach { (gameId, id) -> json.put(gameId, id) }
        preferences.edit()
            .putString(KEY_EMBEDDED_CORE_OVERRIDES, json.toString())
            .apply()
    }

    private fun readLaunchTimes(): Map<String, Long> {
        val raw = preferences.getString(KEY_LAST_LAUNCHES, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { key ->
                    val value = json.optLong(key, 0L)
                    if (value > 0L) put(key, value)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun readEvents(): List<LaunchEvent> {
        val raw = preferences.getString(KEY_EVENTS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        LaunchEvent(
                            packageName = item.optString("package"),
                            title = item.optString("title"),
                            launchedAtEpochMs = item.optLong("at"),
                            detail = item.optString("detail"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun eventsToJson(events: List<LaunchEvent>): JSONArray =
        JSONArray().apply {
            events.forEach { event ->
                put(
                    JSONObject().apply {
                        put("package", event.packageName)
                        put("title", event.title)
                        put("at", event.launchedAtEpochMs)
                        put("detail", event.detail)
                    },
                )
            }
        }

    companion object {
        private const val KEY_LAST_LAUNCHES = "last_launch_ms"
        private const val KEY_EVENTS = "launch_events"
        private const val KEY_ROM_FOLDERS = "rom_folders"
        private const val KEY_CORE_OVERRIDES = "retroarch_core_overrides"
        private const val KEY_EMBEDDED_CORE_OVERRIDES = "embedded_core_overrides"
        private const val MAX_ROM_ENTRIES = 1500

        private val ROM_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        fun relativeTime(epochMs: Long): String {
            if (epochMs <= 0L) return "Not played"
            val delta = (System.currentTimeMillis() - epochMs).coerceAtLeast(0L)
            val minutes = TimeUnit.MILLISECONDS.toMinutes(delta)
            val hours = TimeUnit.MILLISECONDS.toHours(delta)
            val days = TimeUnit.MILLISECONDS.toDays(delta)
            return when {
                minutes < 1 -> "Just now"
                minutes < 60 -> "${minutes}m ago"
                hours < 24 -> "${hours}h ago"
                days == 1L -> "Yesterday"
                days < 7 -> "${days}d ago"
                else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(epochMs))
            }
        }
    }
}
