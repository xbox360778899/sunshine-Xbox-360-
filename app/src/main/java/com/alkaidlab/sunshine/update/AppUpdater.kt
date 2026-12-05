package com.alkaidlab.sunshine.update

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import com.alkaidlab.sunshine.BuildConfig
import com.alkaidlab.sunshine.ui.MainActivity
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal data class UpdateState(val release: ReleaseApk? = null, val checking: Boolean = false,
    val downloading: Boolean = false, val progress: Int = -1, val ready: Boolean = false,
    val downloadedBytes: Long = 0,
    val message: String = "Automatically check for releases on the official website, or check manually.")

/** One owner in the UI process; no networking or download polling in the stream engine. */
internal object AppUpdater {
    const val OPEN_UPDATE = "show_update"
    private const val CHANNEL = "sunshine_updates"
    private const val NOTIFICATION = 2042
    private const val JOB = 2043
    private const val INTERVAL = 6 * 60 * 60 * 1000L
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val transferLock = Mutex()
    private var downloadMonitor: Job? = null
    private var directJob: Job? = null
    private var directDownloader: UpdatePackageDownloader? = null
    @Volatile private var downloadEpoch = 0L
    private val client = OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS).build()
    private val gson = Gson()
    private val mutableState = MutableStateFlow(UpdateState())
    val state = mutableState.asStateFlow()
    val dialogOpen = MutableStateFlow(false)
    private val prefs get() = app.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private val downloads get() = app.getSystemService(DownloadManager::class.java)
    private val notifications get() = app.getSystemService(NotificationManager::class.java)

    @Synchronized fun initialize(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "Software update", NotificationManager.IMPORTANCE_DEFAULT))
        val saved = runCatching { gson.fromJson(prefs.getString("release", null), ReleaseApk::class.java) }.getOrNull()
        if (saved != null && ReleasePolicy.trustedAsset(saved.tag, saved.name, saved.url) &&
            ReleaseVersion.parse(saved.tag)!! > (ReleaseVersion.parse(BuildConfig.VERSION_NAME) ?: return)) {
            mutableState.value = UpdateState(release = saved, downloading = prefs.getBoolean("direct_pending", false),
                message = "New version ${saved.tag} found")
        } else {
            val oldId = prefs.getLong("download_id", -1)
            if (oldId != -1L) runCatching { downloads.remove(oldId) }
            prefs.edit().remove("release").remove("download_id").remove("direct_pending").remove("direct_ready").apply()
            notifications.cancel(NOTIFICATION)
        }
        val scheduler = app.getSystemService(JobScheduler::class.java)
        val job = JobInfo.Builder(JOB, ComponentName(app, UpdateCheckJobService::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(INTERVAL).setPersisted(true).build()
        if (scheduler.getPendingJob(JOB) == null) scheduler.schedule(job)
        scope.launch {
            if (mutableState.value.release != null && prefs.getString("download_backend", null) == "direct") {
                if (prefs.getBoolean("direct_pending", false)) {
                    try { UpdateDownloadService.start(app) }
                    catch (_: RuntimeException) { fail("Download paused. Open the update window to resume.") }
                } else if (prefs.getBoolean("direct_ready", false)) {
                    try {
                        lock.withLock {
                            verifyApk(checkNotNull(mutableState.value.release))
                            mutableState.value = mutableState.value.copy(ready = true, progress = 100, message = "Download complete. Package verification passed.")
                        }
                    } catch (_: Exception) { prefs.edit().remove("direct_ready").apply() }
                }
            } else { refreshDownload(); monitorDownload() }
            check(false)
        }
    }

    fun open() { dialogOpen.value = true }
    fun dismiss() { dialogOpen.value = false }
    fun checkNow() { open(); scope.launch { check(true) } }

    suspend fun check(force: Boolean): Boolean = lock.withLock {
        if (mutableState.value.downloading || mutableState.value.ready) return@withLock true
        if (!force && System.currentTimeMillis() - prefs.getLong("last_check", 0) < INTERVAL) return@withLock true
        mutableState.value = mutableState.value.copy(checking = true, message = "Checking for updates…")
        try {
            val release = fetchLatest()
            prefs.edit().putLong("last_check", System.currentTimeMillis()).putString("release", release?.let(gson::toJson)).apply()
            mutableState.value = UpdateState(release = release, message = release?.let { "New version ${it.tag} found" } ?: "You’re on the latest release (${BuildConfig.VERSION_NAME})")
            if (release != null) notifyAvailable(release, false)
            else notifications.cancel(NOTIFICATION)
            true
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            mutableState.value = mutableState.value.copy(checking = false, message = "Check failed: ${e.message ?: "Network unavailable"}. You can try again later.")
            false
        }
    }

    private fun fetchLatest(): ReleaseApk? {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25)
        try {
            return ReleasePolicy.website(readPublicPage(ReleasePolicy.WEBSITE, deadline), BuildConfig.VERSION_NAME, Build.SUPPORTED_ABIS.toList())
        } catch (error: Exception) {
            com.alkaidlab.sunshine.service.SunshineLogManager.log("UPDATE", "Website update source unavailable: ${error.javaClass.simpleName}; trying GitHub")
        }
        val request = Request.Builder().url(ReleasePolicy.API).header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28").header("User-Agent", "Sunshine-Android/${BuildConfig.VERSION_NAME}").build()
        try {
            client.newCall(request).apply { timeout().deadlineNanoTime(deadline) }.execute().use { response ->
                if (response.isSuccessful) return ReleasePolicy.latest(response.body?.string() ?: error("GitHub returned an empty response"), BuildConfig.VERSION_NAME, Build.SUPPORTED_ABIS.toList())
                check(response.code == 403 || response.code == 429) { "GitHub returned HTTP ${response.code}" }
            }
        } catch (e: Exception) {
            com.alkaidlab.sunshine.service.SunshineLogManager.log("UPDATE", "Release API unavailable: ${e.javaClass.simpleName}; trying public release feed")
        }
        val candidates = ReleasePolicy.feedVersions(readPublicPage(ReleasePolicy.FEED, deadline), BuildConfig.VERSION_NAME)
        for ((tag, notes) in candidates.take(5)) {
            val html = readPublicPage("https://github.com/${ReleasePolicy.REPO}/releases/expanded_assets/$tag", deadline)
            ReleasePolicy.expandedAsset(tag, html, Build.SUPPORTED_ABIS.toList(), notes)?.let { return it }
        }
        return null
    }

    private fun readPublicPage(url: String, deadline: Long): String = client.newCall(Request.Builder().url(url)
        .header("User-Agent", "Sunshine-Android/${BuildConfig.VERSION_NAME}").build())
        .apply { timeout().deadlineNanoTime(deadline) }.execute().use { response ->
        check(response.isSuccessful) { "Update service returned HTTP ${response.code}" }
        val body = response.body ?: error("Update service returned empty content")
        check(body.contentLength() <= 1048576) { "Release list is too large" }
        val bytes = body.byteStream().use { it.readBytesLimited(1048576) }
        bytes.toString(Charsets.UTF_8)
    }

    private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) { val count = read(buffer); if (count < 0) break; check(output.size() + count <= limit) { "Release list is too large" }; output.write(buffer, 0, count) }
        return output.toByteArray()
    }

    fun download(force: Boolean = false) { scope.launch { lock.withLock {
        val release = mutableState.value.release ?: return@withLock
        if (mutableState.value.downloading) return@withLock
        try {
            check(ReleasePolicy.trustedAsset(release.tag, release.name, release.url)) { "Download URL is not a release file for this project" }
            val oldId = prefs.getLong("download_id", -1)
            if (oldId != -1L) downloads.remove(oldId)
            downloadMonitor?.cancel(); downloadMonitor = null
            val file = apkFile(release)
            if (!force && file.isFile && runCatching { verifyApk(release) }.isSuccess) {
                prefs.edit().putString("download_backend", "direct").putBoolean("direct_pending", false).putBoolean("direct_ready", true).apply()
                mutableState.value = mutableState.value.copy(downloading = false, ready = true, progress = 100,
                    message = "Download complete. Package verification passed.")
                return@withLock
            }
            if (file.exists()) check(file.delete()) { "Unable to replace the previous download file" }
            prefs.edit().remove("download_id").putString("download_backend", "direct")
                .putBoolean("direct_pending", true).putBoolean("direct_ready", false).commit()
            mutableState.value = mutableState.value.copy(downloading = true, ready = false,
                progress = if (mutableState.value.ready) 0 else mutableState.value.progress.coerceAtLeast(0),
                message = "Connecting to the download source; the download will resume automatically…")
            UpdateDownloadService.start(app)
        } catch (e: Exception) {
            prefs.edit().putBoolean("direct_pending", false).apply()
            fail("Unable to start download: ${e.message}")
        }
    } } }

    @Synchronized fun runManagedDownload() {
        if (directJob?.isActive == true || !mutableState.value.downloading) return
        val release = mutableState.value.release ?: return
        val epoch = ++downloadEpoch
        val downloader = UpdatePackageDownloader()
        directDownloader = downloader
        directJob = scope.launch {
            try {
                val sources = ReleasePolicy.downloadSources(release)
                transferLock.withLock {
                    if (epoch != downloadEpoch) return@withLock
                    val file = apkFile(release)
                    if (!file.isFile || runCatching { verifyApk(release) }.isFailure) {
                        downloader.download(DownloadSpec(sources, release.size, release.sha256), file) { progress ->
                            mutableState.update { current ->
                                if (epoch != downloadEpoch || !current.downloading) current
                                else {
                                    val percentage = if (progress.total > 0) (progress.bytes * 100 / progress.total).toInt().coerceIn(0, 100) else -1
                                    val amount = "%.1f".format(progress.bytes / 1048576.0) + if (progress.total > 0) "/${"%.1f".format(progress.total / 1048576.0)} MB" else " MB"
                                    val speed = if (progress.bytesPerSecond >= 1048576) "%.1f MB/s".format(progress.bytesPerSecond / 1048576.0)
                                        else "%.0f KB/s".format(progress.bytesPerSecond / 1024.0)
                                    current.copy(progress = percentage, downloadedBytes = progress.bytes,
                                        message = "$amount · $speed · ${progress.source}")
                                }
                            }
                        }
                    }
                }
                lock.withLock {
                    if (epoch != downloadEpoch) return@withLock
                    verifyApk(release)
                    prefs.edit().putBoolean("direct_pending", false).putBoolean("direct_ready", true).commit()
                    mutableState.value = mutableState.value.copy(downloading = false, progress = 100, ready = true, message = "Download complete. Package verification passed.")
                    notifyAvailable(release, true)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (epoch == downloadEpoch) lock.withLock {
                    prefs.edit().putBoolean("direct_pending", false).apply()
                    fail("${error.message ?: "Download interrupted"}; resume point saved; you can continue downloading")
                }
            } finally {
                if (epoch == downloadEpoch) { directDownloader = null; directJob = null }
            }
        }
    }

    fun cancelDownload() { scope.launch { lock.withLock {
        if (!mutableState.value.downloading) return@withLock
        suspendManagedDownload()
        val oldId = prefs.getLong("download_id", -1)
        if (oldId != -1L) runCatching { downloads.remove(oldId) }
        prefs.edit().remove("download_id").putBoolean("direct_pending", false).apply()
        mutableState.value = mutableState.value.copy(downloading = false, message = "Download paused. Resume point saved.")
    } } }

    @Synchronized fun suspendManagedDownload() {
        ++downloadEpoch
        directDownloader?.cancel(); directDownloader = null
        directJob?.cancel(); directJob = null
        if (mutableState.value.downloading)
            mutableState.value = mutableState.value.copy(downloading = false, message = "Download paused. You can resume it.")
    }

    @Synchronized private fun monitorDownload() {
        if (downloadMonitor?.isActive == true || !mutableState.value.downloading) return
        downloadMonitor = scope.launch {
            while (isActive && mutableState.value.downloading) { refreshDownload(); delay(1000) }
        }
    }

    suspend fun refreshDownload(completedId: Long? = null) = lock.withLock {
        if (prefs.getString("download_backend", null) == "direct") return@withLock
        val id = prefs.getLong("download_id", -1)
        if (id == -1L || (completedId != null && completedId != id)) return@withLock
        val release = mutableState.value.release ?: return@withLock
        try {
            downloads.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                check(cursor != null && cursor.moveToFirst()) { "Download task was removed. Please download again." }
                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        verifyApk(release)
                        mutableState.value = mutableState.value.copy(downloading = false, progress = 100, ready = true, message = "Download complete. Package verification passed.")
                        notifyAvailable(release, true)
                    }
                    DownloadManager.STATUS_FAILED -> error("Download failed (${cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))}); please try again")
                    else -> {
                        val bytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val progress = if (total > 0) (bytes * 100 / total).toInt().coerceIn(0, 100) else -1
                        val text = if (status == DownloadManager.STATUS_PAUSED) "Download temporarily paused, waiting for the network to recover…" else "Downloading ${release.tag}…"
                        mutableState.value = mutableState.value.copy(downloading = true, ready = false, progress = progress, message = text)
                    }
                }
            }
        } catch (e: Exception) {
            prefs.edit().remove("download_id").apply()
            runCatching { downloads.remove(id) }
            fail(e.message ?: "Downloaded file verification failed. Please download again.")
        }
    }

    suspend fun installationFile(): File? = withContext(Dispatchers.IO) { lock.withLock {
        val release = mutableState.value.release ?: return@withLock null
        try { verifyApk(release) } catch (e: Exception) { fail("Package unavailable: ${e.message}. Please download it again."); null }
    } }

    private fun apkFile(release: ReleaseApk): File {
        val directory = File(checkNotNull(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)), "updates")
        check(directory.isDirectory || directory.mkdirs()) { "Unable to create update directory" }
        return File(directory, release.name)
    }

    private fun verifyApk(release: ReleaseApk): File {
        val file = apkFile(release)
        check(file.isFile && file.length() in 1..268435456 && (release.size == -1L || file.length() == release.size)) { "Package size does not match" }
        if (release.sha256 != null) {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input -> val buffer = ByteArray(65536); while (true) { val size = input.read(buffer); if (size < 0) break; digest.update(buffer, 0, size) } }
            check(digest.digest().joinToString("") { "%02x".format(it) } == release.sha256) { "Package SHA-256 does not match" }
        }
        val pm = app.packageManager
        @Suppress("DEPRECATION")
        val archive = pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES) ?: error("Not a valid APK")
        check(archive.packageName == app.packageName && archive.versionName == release.tag) { "Package identity or version does not match" }
        @Suppress("DEPRECATION")
        val installed = pm.getPackageInfo(app.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        check(archive.longVersionCode > installed.longVersionCode) { "Package is not a newer version" }
        val signing = archive.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        val current = installed.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        check(signing.isNotEmpty() && signing == current) { "Package signature does not match the current app" }
        return file
    }

    fun installationError(message: String) { mutableState.value = mutableState.value.copy(message = message) }
    private fun fail(message: String) { mutableState.value = mutableState.value.copy(downloading = false, ready = false, progress = -1, message = message) }

    private fun notifyAvailable(release: ReleaseApk, ready: Boolean) {
        val key = release.tag + if (ready) ":ready" else ":available"
        if (prefs.getString("notified", null) == key) return
        val intent = Intent(app, MainActivity::class.java).putExtra(OPEN_UPDATE, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(app, NOTIFICATION, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(app, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(if (ready) "Sunshine update downloaded" else "Sunshine ${release.tag} is available")
            .setContentText(if (ready) "Tap Back to install the update" else "Tap to view and download the update in the app")
            .setContentIntent(pending).setAutoCancel(true).build()
        try {
            if (androidx.core.app.NotificationManagerCompat.from(app).areNotificationsEnabled()) {
                notifications.notify(NOTIFICATION, notification)
                prefs.edit().putString("notified", key).apply()
            }
        } catch (_: SecurityException) { /* The in-app entry stays available without notification permission. */ }
    }
}
