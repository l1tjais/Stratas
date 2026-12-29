package com.l1tjais.stratas.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import com.l1tjais.stratas.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A version of the app published on GitHub. */
data class Release(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    /** A newer version is out and (usually) already downloaded. Waiting for you to tap Update. */
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    /** Android needs a one-time "allow installs from Stratas" switch before we can update. */
    data class NeedsPermission(val release: Release) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Checks GitHub for a newer version and downloads it ahead of time. The app reminds you that an
 * update is ready; tapping Update installs it over the current app.
 */
object Updater {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private val lock = Mutex()

    internal fun setState(s: UpdateState) { _state.value = s }

    /**
     * Looks for a newer version. If there is one, downloads it (when [download] is true) and
     * shows it as Available, so the app can remind you. Safe to call often.
     */
    suspend fun check(context: Context, background: Boolean = false, download: Boolean = true): Release? {
        if (!lock.tryLock()) return null
        try {
            val current = state.value
            if (!background && current !is UpdateState.Available) setState(UpdateState.Checking)
            val release = try {
                fetchLatest()
            } catch (e: Exception) {
                if (!background && current !is UpdateState.Available) {
                    setState(UpdateState.Failed("Couldn't reach the update server. Check your internet."))
                }
                return null
            }
            if (release == null || release.versionCode <= BuildConfig.VERSION_CODE) {
                if (!background) setState(UpdateState.UpToDate)
                return null
            }
            if (download) {
                try {
                    download(context, release, showProgress = false)
                } catch (_: Exception) {
                    // Not a problem: it downloads again when you tap Update.
                }
            }
            setState(UpdateState.Available(release))
            return release
        } finally {
            lock.unlock()
        }
    }

    /** Called when you tap Update: finishes the download if needed, then installs. */
    suspend fun installUpdate(context: Context, release: Release) {
        com.l1tjais.stratas.Away.markOwnTrip()
        // If a check is still running (it may be fetching this very update), wait for it rather than ignore the tap.
        lock.lock()
        try {
            val apk = try {
                download(context, release, showProgress = true)
            } catch (e: Exception) {
                setState(UpdateState.Failed("The download didn't finish. Try again."))
                return
            }
            if (!context.packageManager.canRequestPackageInstalls()) {
                setState(UpdateState.NeedsPermission(release))
                return
            }
            install(context, release, apk)
        } finally {
            lock.unlock()
        }
    }

    /** Opens the Android screen where the user allows Stratas to install its own updates. */
    fun openInstallPermissionSettings(context: Context) {
        com.l1tjais.stratas.Away.markOwnTrip()
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private suspend fun fetchLatest(): Release? = withContext(Dispatchers.IO) {
        val url = URL("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            setRequestProperty("Accept", "application/vnd.github+json")
            connectTimeout = 15_000
            readTimeout = 15_000
        }
        try {
            if (conn.responseCode == 404) return@withContext null
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.getString("tag_name") // like v0.1.12, where 12 is the build number
            val versionName = tag.removePrefix("v")
            val versionCode = versionName.substringAfterLast('.').toIntOrNull() ?: return@withContext null
            val assets = json.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk")) {
                    return@withContext Release(
                        versionCode = versionCode,
                        versionName = versionName,
                        notes = json.optString("body"),
                        apkUrl = a.getString("browser_download_url"),
                        apkSize = a.optLong("size"),
                    )
                }
            }
            null
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun download(context: Context, release: Release, showProgress: Boolean): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "stratas-${release.versionCode}.apk")
        if (target.exists() && target.length() == release.apkSize) return@withContext target
        dir.listFiles()?.forEach { it.delete() }
        val part = File(dir, "download.part")
        val report = { p: Float -> if (showProgress) setState(UpdateState.Downloading(release, p)) }
        report(0f)
        val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        try {
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            conn.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var lastReported = 0f
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val p = if (total > 0) done.toFloat() / total else 0f
                        if (p - lastReported >= 0.01f) {
                            lastReported = p
                            report(p)
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        if (!part.renameTo(target)) error("Couldn't save the update")
        target
    }

    private suspend fun install(context: Context, release: Release, apk: File) = withContext(Dispatchers.IO) {
        setState(UpdateState.Installing(release))
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            // Lets Android skip the "Do you want to update?" tap when it allows it.
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("stratas.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, InstallResultReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                context, sessionId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(pending.intentSender)
        }
    }
}
