package com.astradeck.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.astradeck.download.DownloadService
import com.astradeck.model.DownloadKind
import com.astradeck.model.DownloadState
import com.astradeck.model.DownloadTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Persistent download queue. Downloads are written to app-private storage,
 * resumed with HTTP Range requests, and verified against the upstream SHA-256
 * digest before they are used. A foreground service keeps active work alive.
 */
class DownloadRepository(
    private val context: Context,
    private val preferences: SharedPreferences,
    private val driverStore: DriverStore,
    private val coreStore: CoreStore,
    private val onCorePackChanged: () -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadDir = File(context.filesDir, "downloads").apply { mkdirs() }

    private val _tasks = MutableStateFlow(loadTasks())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private var worker: Job? = null
    @Volatile
    private var currentId: String? = null
    private var lastPersistAt = 0L

    private val installerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.data?.scheme != "package") return
            val packageName = intent.data?.schemeSpecificPart ?: return
            if (DownloadableCoreCatalog.byPackPackage(packageName) != null) {
                coreStore.onPackageChanged(packageName)
                onCorePackChanged()
            }
            when (intent.action) {
                Intent.ACTION_PACKAGE_ADDED,
                Intent.ACTION_PACKAGE_REPLACED,
                -> {
                    val finished = _tasks.value.filter {
                        (it.kind == DownloadKind.EMULATOR_APK || it.kind == DownloadKind.CORE) &&
                            it.packageName == packageName &&
                            it.state == DownloadState.INSTALLING
                    }.filter { task ->
                        task.kind != DownloadKind.CORE ||
                            coreStore.byCoreId(task.sourceId) != null
                    }
                    finished.forEach { task ->
                        mutate(task.id) {
                            it.copy(
                                state = DownloadState.COMPLETE,
                                detail = if (task.kind == DownloadKind.CORE) {
                                    "Core pack installed · ready to play"
                                } else {
                                    "Installed through Android's package installer"
                                },
                                speedBps = 0,
                            )
                        }
                        task.localPath?.let { File(it).delete() }
                        if (task.kind == DownloadKind.CORE) {
                            DownloadableCoreCatalog.byId(task.sourceId)?.let { core ->
                                File(
                                    this@DownloadRepository.context.cacheDir,
                                    "corepacks/${core.id}-signed.apk",
                                ).delete()
                            }
                        }
                    }
                    if (finished.isNotEmpty()) {
                        persist()
                        syncService()
                    }
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(installerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(installerReceiver, filter)
            }
        }
    }

    fun start() {
        val normalized = _tasks.value.map { task ->
            when (task.state) {
                DownloadState.QUEUED,
                DownloadState.DOWNLOADING,
                DownloadState.VERIFYING,
                DownloadState.EXTRACTING,
                -> task.copy(state = DownloadState.QUEUED, speedBps = 0)
                DownloadState.INSTALLING -> if (task.kind == DownloadKind.CORE) {
                    if (coreStore.byCoreId(task.sourceId) != null) {
                        task.copy(
                            state = DownloadState.COMPLETE,
                            detail = "Core pack installed · ready to play",
                        )
                    } else {
                        task.copy(
                            state = DownloadState.FAILED,
                            detail = "Core pack install was not confirmed",
                            error = "Open Downloads and install the core pack again",
                        )
                    }
                } else {
                    task.copy(
                        state = DownloadState.COMPLETE,
                        detail = "Installer was opened; confirm the package in Android if needed",
                    )
                }
                DownloadState.FAILED -> if (
                    task.kind == DownloadKind.CORE &&
                    coreStore.byCoreId(task.sourceId) != null
                ) {
                    // The pack landed even though an earlier run lost track of
                    // the installer result. Trust the signed, verified package.
                    task.copy(
                        state = DownloadState.COMPLETE,
                        detail = "Core pack installed · ready to play",
                        error = null,
                        speedBps = 0,
                    )
                } else {
                    task
                }
                else -> task
            }
        }
        _tasks.value = normalized
        persist()
        processQueue()
    }

    fun ensureService() {
        syncService()
    }

    fun enqueue(task: DownloadTask) {
        val prepared = task.copy(
            localPath = task.localPath ?: destinationFor(task).absolutePath,
        )
        _tasks.update { current ->
            if (current.any { it.id == prepared.id }) {
                current.map { existing ->
                    if (existing.id == prepared.id &&
                        (existing.state == DownloadState.FAILED || existing.state == DownloadState.PAUSED)
                    ) {
                        existing.copy(state = DownloadState.QUEUED, error = null)
                    } else {
                        existing
                    }
                }
            } else {
                listOf(prepared) + current
            }
        }
        persist()
        syncService()
        processQueue()
    }

    fun forSource(sourceId: String): DownloadTask? =
        _tasks.value.firstOrNull { it.sourceId == sourceId && it.state != DownloadState.COMPLETE }

    fun pause(id: String) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        if (!task.state.isActive) return
        if (task.state == DownloadState.EXTRACTING || task.state == DownloadState.INSTALLING) return
        mutate(id) { it.copy(state = DownloadState.PAUSED, speedBps = 0) }
        if (currentId == id) {
            worker?.cancel()
            currentId = null
        }
        persist()
        syncService()
    }

    fun resume(id: String) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        if (task.state != DownloadState.PAUSED && task.state != DownloadState.FAILED) return
        mutate(id) { it.copy(state = DownloadState.QUEUED, error = null) }
        persist()
        syncService()
        processQueue()
    }

    fun pauseAll() {
        _tasks.update { list ->
            list.map {
                if (it.state == DownloadState.QUEUED ||
                    it.state == DownloadState.DOWNLOADING ||
                    it.state == DownloadState.VERIFYING
                ) {
                    it.copy(state = DownloadState.PAUSED, speedBps = 0)
                } else {
                    it
                }
            }
        }
        worker?.cancel()
        currentId = null
        persist()
        syncService()
    }

    fun resumeAll() {
        _tasks.update { list ->
            list.map {
                if (it.state == DownloadState.PAUSED || it.state == DownloadState.FAILED) {
                    it.copy(state = DownloadState.QUEUED, error = null)
                } else {
                    it
                }
            }
        }
        persist()
        processQueue()
    }

    fun remove(id: String) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        if (currentId == id) {
            worker?.cancel()
            currentId = null
        }
        task.localPath?.let { path ->
            val finalFile = File(path)
            File("$path.part").delete()
            if (task.state != DownloadState.COMPLETE) {
                // Keep a fully downloaded APK so a failed installer attempt can be
                // retried without downloading it again.
                val keepForInstaller = task.kind == DownloadKind.EMULATOR_APK &&
                    task.state == DownloadState.FAILED &&
                    finalFile.isFile
                if (!keepForInstaller) finalFile.delete()
            }
        }
        _tasks.update { list -> list.filterNot { it.id == id } }
        persist()
        syncService()
    }

    fun clearCompleted() {
        _tasks.update { list ->
            list.filterNot { it.state == DownloadState.COMPLETE || it.state == DownloadState.FAILED }
        }
        persist()
    }

    @Synchronized
    private fun processQueue() {
        if (worker?.isActive == true) return
        worker = scope.launch {
            while (true) {
                val next = _tasks.value
                    .sortedBy { it.createdAtEpochMs }
                    .firstOrNull { it.state == DownloadState.QUEUED }
                    ?: break
                currentId = next.id
                mutate(next.id) {
                    it.copy(state = DownloadState.DOWNLOADING, error = null, speedBps = 0)
                }
                persist()
                try {
                    download(next)
                } catch (_: CancellationException) {
                    // pause()/remove() wrote the terminal state before cancelling.
                } catch (error: Exception) {
                    mutate(next.id) {
                        it.copy(
                            state = DownloadState.FAILED,
                            error = error.message ?: "Download failed",
                            speedBps = 0,
                        )
                    }
                } finally {
                    currentId = null
                    persist()
                }
            }
            syncService()
        }
    }

    private suspend fun download(task: DownloadTask) {
        val file = File(task.localPath ?: destinationFor(task).absolutePath)
        file.parentFile?.mkdirs()
        val part = File(file.path + ".part")

        if (file.isFile && task.expectedBytes > 0 && file.length() == task.expectedBytes) {
            finish(task, file)
            return
        }

        var existing = if (part.isFile) part.length() else 0L
        if (task.expectedBytes > 0 && existing == task.expectedBytes) {
            replace(part, file)
            finish(task, file)
            return
        }

        if (transferWithRetry(task, part, file)) return

        if (!part.isFile || part.length() == 0L) {
            error("The download produced an empty file")
        }
        mutate(task.id) {
            it.copy(
                bytesDownloaded = part.length(),
                expectedBytes = if (it.expectedBytes > 0) it.expectedBytes else part.length(),
                speedBps = 0,
                detail = "",
            )
        }
        replace(part, file)
        finish(task, file)
    }

    /**
     * Buildbot and the CDN in front of it occasionally drop long transfers.
     * Retry a few times, keeping the `.part` file so a retry resumes instead of
     * starting over. Only network-shaped failures are retried; a 404 or a
     * rejected resume fails immediately.
     */
    private suspend fun transferWithRetry(task: DownloadTask, part: File, file: File): Boolean {
        var attempt = 0
        while (true) {
            attempt += 1
            try {
                return transfer(task, part, file)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (isRetryable(error) && attempt < MAX_DOWNLOAD_ATTEMPTS) {
                    val waitMs = RETRY_DELAYS_MS[attempt - 1]
                    Log.w(
                        TAG,
                        "Download attempt $attempt/$MAX_DOWNLOAD_ATTEMPTS for ${task.name} " +
                            "failed; retrying in ${waitMs}ms: ${error.javaClass.simpleName}: " +
                            "${error.message}",
                        error,
                    )
                    mutate(task.id) {
                        it.copy(
                            state = DownloadState.DOWNLOADING,
                            detail = "Connection lost · retrying in ${waitMs / 1000}s " +
                                "(${attempt + 1}/$MAX_DOWNLOAD_ATTEMPTS)",
                            error = null,
                            speedBps = 0,
                        )
                    }
                    persist()
                    delay(waitMs)
                    continue
                }
                Log.w(
                    TAG,
                    "Download failed for ${task.name} after $attempt attempt(s): " +
                        "${error.javaClass.simpleName}: ${error.message}",
                    error,
                )
                throw if (isRetryable(error)) {
                    IOException(describeFailure(error, attempt), error)
                } else {
                    error
                }
            }
        }
    }

    private suspend fun transfer(task: DownloadTask, part: File, file: File): Boolean {
        var existing = if (part.isFile) part.length() else 0L
        val connection = Http.open(task.url, timeoutMs = 60_000)
        // Buildbot sits behind Cloudflare; a reused keep-alive socket that the
        // edge already dropped is a common source of spurious stalls.
        connection.setRequestProperty("Connection", "close")
        if (existing > 0L) {
            connection.setRequestProperty("Range", "bytes=$existing-")
        }
        try {
            val code = connection.responseCode
            val append = when (code) {
                206 -> true
                200 -> false
                416 -> {
                    if (existing > 0L) {
                        replace(part, file)
                        finish(task, file)
                        return true
                    }
                    error("Server rejected the resume request")
                }
                else -> {
                    val body = runCatching {
                        connection.errorStream
                            ?.bufferedReader()
                            ?.use { it.readText() }
                            ?.take(180)
                            ?.replace('\n', ' ')
                    }.getOrNull()
                    Log.w(
                        TAG,
                        "HTTP $code for ${task.url}" +
                            (body?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""),
                    )
                    throw HttpStatusException(code, "HTTP $code while downloading ${task.name}")
                }
            }
            if (!append && existing > 0L) existing = 0L
            val contentLength = Http.contentLength(connection)
            val total = when {
                task.expectedBytes > 0 -> task.expectedBytes
                contentLength > 0 && append -> existing + contentLength
                contentLength > 0 -> contentLength
                else -> 0L
            }
            mutate(task.id) {
                it.copy(
                    state = DownloadState.DOWNLOADING,
                    bytesDownloaded = existing,
                    expectedBytes = total,
                    error = null,
                    detail = "",
                )
            }

            var downloaded = existing
            var lastTick = SystemClock.elapsedRealtime()
            var lastBytes = downloaded
            RandomAccessFile(part, "rw").use { output ->
                if (!append) {
                    output.setLength(0)
                }
                output.seek(downloaded)
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastTick >= 350L) {
                            val speed = ((downloaded - lastBytes) * 1000L) /
                                (now - lastTick).coerceAtLeast(1L)
                            mutate(task.id) {
                                it.copy(
                                    bytesDownloaded = downloaded,
                                    expectedBytes = if (total > 0) total else downloaded,
                                    speedBps = speed,
                                )
                            }
                            maybePersist()
                            lastTick = now
                            lastBytes = downloaded
                        }
                    }
                }
            }
            if (total > 0 && downloaded < total) {
                throw IOException(
                    "The server closed the connection after $downloaded of $total bytes",
                )
            }
            mutate(task.id) {
                it.copy(
                    bytesDownloaded = downloaded,
                    expectedBytes = if (total > 0) total else downloaded,
                    speedBps = 0,
                )
            }
            return false
        } finally {
            connection.disconnect()
        }
    }

    private fun isRetryable(error: Exception): Boolean = when (error) {
        is HttpStatusException -> error.status == 408 || error.status == 429 || error.status >= 500
        is IOException -> true
        else -> false
    }

    private fun describeFailure(error: Exception, attempts: Int): String {
        val reason = when (error) {
            is HttpStatusException -> "the server returned HTTP ${error.status}"
            else -> error.message?.takeIf { it.isNotBlank() } ?: "the connection failed"
        }
        return "Download failed after $attempts attempt${if (attempts == 1) "" else "s"}: $reason"
    }

    private fun finish(task: DownloadTask, file: File) {
        mutate(task.id) {
            it.copy(
                state = DownloadState.VERIFYING,
                bytesDownloaded = file.length(),
                expectedBytes = if (it.expectedBytes > 0) it.expectedBytes else file.length(),
                speedBps = 0,
                detail = "Verifying SHA-256",
            )
        }
        persist()

        val expected = task.sha256
            ?.removePrefix("sha256:")
            ?.lowercase(Locale.US)
            ?.takeIf { it.length == 64 }
        if (expected != null) {
            val actual = sha256(file)
            if (actual != expected) {
                file.delete()
                error("SHA-256 mismatch. The download was deleted; try again.")
            }
        }

        when (task.kind) {
            DownloadKind.DRIVER -> {
                mutate(task.id) {
                    it.copy(state = DownloadState.EXTRACTING, detail = "Extracting AdrenoTools pack")
                }
                val installed = driverStore.installZip(
                    zip = file,
                    sourceId = task.sourceId ?: task.id,
                    sourceUrl = task.url,
                    sha256 = expected,
                )
                mutate(task.id) {
                    it.copy(
                        state = DownloadState.COMPLETE,
                        detail = "Staged privately · ${installed.libraryName}",
                        localPath = installed.directory,
                        bytesDownloaded = installed.sizeBytes,
                        expectedBytes = installed.sizeBytes,
                    )
                }
            }

            DownloadKind.RUNTIME -> {
                mutate(task.id) {
                    it.copy(
                        state = DownloadState.COMPLETE,
                        detail = if (expected != null) {
                            "SHA-256 verified · staged · runtime engine not installed"
                        } else {
                            "Downloaded · staged · runtime engine not installed"
                        },
                    )
                }
            }

            DownloadKind.EMULATOR_APK -> {
                mutate(task.id) {
                    it.copy(state = DownloadState.INSTALLING, detail = "Opening Android's package installer")
                }
                persist()
                val installedVersion = installedVersion(task.packageName)
                if (installedVersion != null && task.versionName != null &&
                    installedVersion == task.versionName
                ) {
                    file.delete()
                    mutate(task.id) {
                        it.copy(
                            state = DownloadState.COMPLETE,
                            detail = "Already installed · version $installedVersion",
                        )
                    }
                } else {
                    val result = ApkInstaller.install(context, file)
                    result.exceptionOrNull()?.let { throw it }
                }
            }

            DownloadKind.CORE -> {
                val core = DownloadableCoreCatalog.byId(task.sourceId)
                    ?: error("This download does not match a known core")
                mutate(task.id) {
                    it.copy(
                        state = DownloadState.EXTRACTING,
                        detail = "Verifying the ${core.name} archive",
                    )
                }
                persist()
                val library = File(downloadDir, "${core.id}.so")
                extractCore(file, core, library)
                mutate(task.id) {
                    it.copy(
                        state = DownloadState.EXTRACTING,
                        detail = "Building the ${core.name} core pack",
                    )
                }
                persist()
                val pack = CorePackBuilder.build(context, core, library)
                library.delete()
                mutate(task.id) {
                    it.copy(
                        state = DownloadState.INSTALLING,
                        detail = "Confirm the ${core.name} core pack in Android",
                    )
                }
                persist()
                ApkInstaller.install(context, pack).exceptionOrNull()?.let { throw it }
                mutate(task.id) {
                    it.copy(detail = "Waiting for Android to finish the core pack install")
                }
            }
        }
        persist()
        syncService()
    }

    /**
     * Reads the buildbot ZIP and copies the expected `.so` out. Reading an
     * entry to its end makes ZipInputStream verify the entry CRC, so a
     * truncated or corrupted archive fails here even without an upstream hash.
     */
    private fun extractCore(zip: File, core: DownloadableCore, destination: File) {
        destination.delete()
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                if (entry.isDirectory) continue
                if (entry.name.substringAfterLast('/') != core.fileName) continue
                destination.outputStream().buffered().use { output -> input.copyTo(output) }
                input.closeEntry()
                if (destination.length() <= 0L) {
                    destination.delete()
                    error("The ${core.name} archive contained an empty core")
                }
                return
            }
        }
        destination.delete()
        error("The archive does not contain ${core.fileName}")
    }

    private fun installedVersion(packageName: String?): String? {
        if (packageName.isNullOrBlank()) return null
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageInfo(
                    packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            info.versionName
        }.getOrNull()
    }

    private fun destinationFor(task: DownloadTask): File {
        val extension = when (task.kind) {
            DownloadKind.DRIVER -> "zip"
            DownloadKind.RUNTIME -> "tar"
            DownloadKind.EMULATOR_APK -> "apk"
            DownloadKind.CORE -> "zip"
        }
        val base = task.name
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
            .ifBlank { "download" }
        val suffix = task.id.hashCode().toUInt().toString(16).take(6)
        return File(downloadDir, "$base-$suffix.$extension")
    }

    private fun mutate(id: String, transform: (DownloadTask) -> DownloadTask) {
        _tasks.update { list ->
            list.map { task -> if (task.id == id) transform(task) else task }
        }
    }

    private fun replace(source: File, destination: File) {
        if (destination.exists()) destination.delete()
        if (!source.renameTo(destination)) {
            source.copyTo(destination, overwrite = true)
            source.delete()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun maybePersist() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPersistAt >= 2_000L) {
            lastPersistAt = now
            persist()
        }
    }

    private fun persist() {
        runCatching {
            val array = JSONArray()
            _tasks.value.forEach { task ->
                array.put(
                    JSONObject().apply {
                        put("id", task.id)
                        put("name", task.name)
                        put("detail", task.detail)
                        put("kind", task.kind.name)
                        put("url", task.url)
                        put("sha256", task.sha256)
                        put("expectedBytes", task.expectedBytes)
                        put("bytesDownloaded", task.bytesDownloaded)
                        put("state", task.state.name)
                        put("error", task.error)
                        put("speedBps", task.speedBps)
                        put("createdAtEpochMs", task.createdAtEpochMs)
                        put("sourceId", task.sourceId)
                        put("packageName", task.packageName)
                        put("versionName", task.versionName)
                        put("localPath", task.localPath)
                    },
                )
            }
            preferences.edit().putString(KEY_TASKS, array.toString()).apply()
        }
    }

    private fun loadTasks(): List<DownloadTask> {
        val raw = preferences.getString(KEY_TASKS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        DownloadTask(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            detail = item.optString("detail"),
                            kind = runCatching {
                                DownloadKind.valueOf(item.optString("kind"))
                            }.getOrDefault(DownloadKind.RUNTIME),
                            url = item.optString("url"),
                            sha256 = item.optString("sha256").ifBlank { null },
                            expectedBytes = item.optLong("expectedBytes"),
                            bytesDownloaded = item.optLong("bytesDownloaded"),
                            state = runCatching {
                                DownloadState.valueOf(item.optString("state"))
                            }.getOrDefault(DownloadState.QUEUED),
                            error = item.optString("error").ifBlank { null },
                            speedBps = item.optLong("speedBps"),
                            createdAtEpochMs = item.optLong("createdAtEpochMs"),
                            sourceId = item.optString("sourceId").ifBlank { null },
                            packageName = item.optString("packageName").ifBlank { null },
                            versionName = item.optString("versionName").ifBlank { null },
                            localPath = item.optString("localPath").ifBlank { null },
                        ),
                    )
                }
            }.sortedByDescending { it.createdAtEpochMs }
        }.getOrDefault(emptyList())
    }

    private fun syncService() {
        runCatching {
            val intent = Intent(context, DownloadService::class.java)
            if (_tasks.value.any { it.state.isActive }) {
                context.startForegroundService(intent)
            } else {
                context.stopService(intent)
            }
        }
    }

    companion object {
        private const val KEY_TASKS = "download_tasks_v1"
        private const val TAG = "AstraDownload"
        private const val MAX_DOWNLOAD_ATTEMPTS = 4
        private val RETRY_DELAYS_MS = longArrayOf(1_000L, 2_000L, 4_000L)
    }
}

private class HttpStatusException(val status: Int, message: String) : IOException(message)
