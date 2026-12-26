package ai.opencode.feature.settings.update

import ai.opencode.core.dependencies.AppContext
import ai.opencode.core.dependencies.DependencyKey
import ai.opencode.core.dependencies.dependency
import ai.opencode.core.log.AppLog
import ai.opencode.server.OpenCodeTransport
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/** One visual-channel build, as `visual.json` describes it beside the APK on the release. */
data class AppUpdateRelease(
    val versionCode: Int,
    val versionName: String,
    val commit: String?,
    val sha256: String,
    val sizeBytes: Long,
)

enum class AppUpdateError { network, download, verification }

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data object UpToDate : AppUpdateState
    data class Available(val release: AppUpdateRelease) : AppUpdateState
    data class Downloading(val release: AppUpdateRelease, val downloaded: Long, val total: Long) : AppUpdateState {
        val progress: Float get() = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data class Ready(val release: AppUpdateRelease) : AppUpdateState
    data class Failed(val error: AppUpdateError, val release: AppUpdateRelease? = null) : AppUpdateState
}

private class UpdateFailure(val error: AppUpdateError) : Exception(error.name)

/**
 * In-app OTA for the fork's visual channel (`ai.opencode.mobilecode.debug`): reads `visual.json`
 * from the rolling `visual/latest` release, downloads its APK when its version code is newer than
 * the installed one, checks the SHA-256, and hands it to Android's package installer.
 */
class AppUpdateClient(
    private val isEnabled: () -> Boolean = { isVisualChannel() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val scope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

    var state: AppUpdateState by mutableStateOf(AppUpdateState.Idle)
        private set

    private var job: Job? = null
    private var activeCall: Call? = null
    private var lastProgressAt = 0L

    val isEnabled: Boolean get() = isEnabled()

    /** Checks the release feed; keeps a downloaded, verified APK when it is still the newest build. */
    fun check() {
        if (!isEnabled) return
        val previous = state
        if (previous is AppUpdateState.Checking || previous is AppUpdateState.Downloading) return
        state = AppUpdateState.Checking
        job?.cancel()
        job = scope.launch {
            try {
                val release = withContext(io) { fetchLatest() }
                val installed = withContext(io) { installedVersionCode() }
                state = if (release.versionCode > installed) {
                    if (withContext(io) { cachedApkMatches(release) }) AppUpdateState.Ready(release) else AppUpdateState.Available(release)
                } else {
                    withContext(io) { clearDownloaded() }
                    AppUpdateState.UpToDate
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                AppLog.network.notice { "Update check failed: ${error.javaClass.simpleName}" }
                state = if (previous is AppUpdateState.Ready) previous else AppUpdateState.Failed(AppUpdateError.network)
            }
        }
    }

    fun checkIfIdle() {
        if (state is AppUpdateState.Idle) check()
    }

    /** Downloads the APK of the available release (or retries a failed one) and verifies it. */
    fun download() {
        if (!isEnabled) return
        val release = when (val current = state) {
            is AppUpdateState.Available -> current.release
            is AppUpdateState.Failed -> current.release
            else -> null
        } ?: return
        job?.cancel()
        activeCall?.cancel()
        state = AppUpdateState.Downloading(release, 0L, release.sizeBytes)
        job = scope.launch {
            try {
                withContext(io) { downloadApk(release) { done, total -> postProgress(release, done, total) } }
                state = AppUpdateState.Ready(release)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: UpdateFailure) {
                currentCoroutineContext().ensureActive()
                AppLog.network.notice { "Update download failed: ${failure.error.name}" }
                state = AppUpdateState.Failed(failure.error, release)
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                AppLog.network.notice { "Update download failed: ${error.javaClass.simpleName}" }
                state = AppUpdateState.Failed(AppUpdateError.download, release)
            }
        }
    }

    fun cancelDownload() {
        val downloading = state as? AppUpdateState.Downloading ?: return
        activeCall?.cancel()
        job?.cancel()
        state = AppUpdateState.Available(downloading.release)
    }

    /**
     * Opens Android's installer for the downloaded APK. Without the "install unknown apps" grant it
     * opens that setting for this app instead; the caller taps Install again once back.
     */
    fun install() {
        val release = (state as? AppUpdateState.Ready)?.release ?: return
        val context = dependency(AppContext)
        val file = File(updatesDir(context), UPDATE_APK_NAME)
        if (!file.isFile) {
            state = AppUpdateState.Available(release)
            return
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settings) }
            return
        }
        val uri = FileProvider.getUriForFile(context, UpdateFileProvider.authority(context), file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun postProgress(release: AppUpdateRelease, done: Long, total: Long) {
        val now = SystemClock.uptimeMillis()
        if (done != 0L && done != total && now - lastProgressAt < PROGRESS_INTERVAL_MS) return
        lastProgressAt = now
        scope.launch {
            if (state is AppUpdateState.Downloading) state = AppUpdateState.Downloading(release, done, total)
        }
    }

    private fun fetchLatest(): AppUpdateRelease {
        val request = Request.Builder()
            .url(UPDATE_MANIFEST_URL)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .build()
        httpClient(readTimeoutSeconds = 20L).newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw UpdateFailure(AppUpdateError.network)
            return parseAppUpdateRelease(response.body.string()) ?: throw UpdateFailure(AppUpdateError.network)
        }
    }

    private suspend fun downloadApk(release: AppUpdateRelease, onProgress: (Long, Long) -> Unit): Unit = withContext(io) {
        val context = dependency(AppContext)
        val dir = updatesDir(context)
        dir.mkdirs()
        dir.listFiles()?.filter { it.name.endsWith(PART_SUFFIX) }?.forEach { it.delete() }
        val target = File(dir, UPDATE_APK_NAME)
        val part = File(dir, "$UPDATE_APK_NAME.${System.nanoTime()}$PART_SUFFIX")
        val call = httpClient(readTimeoutSeconds = 60L).newCall(Request.Builder().url(UPDATE_APK_URL).build())
        activeCall = call
        try {
            val sha256 = call.execute().use { response ->
                if (!response.isSuccessful) throw UpdateFailure(AppUpdateError.download)
                val body = response.body
                val total = body.contentLength().takeIf { it > 0L } ?: release.sizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                onProgress(0L, total)
                body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    }
                }
                digest.digest().toHex()
            }
            if (release.sizeBytes > 0L && part.length() != release.sizeBytes) throw UpdateFailure(AppUpdateError.verification)
            if (release.sha256.isNotEmpty() && !sha256.equals(release.sha256, ignoreCase = true)) throw UpdateFailure(AppUpdateError.verification)
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
        } catch (cancelled: CancellationException) {
            call.cancel()
            part.delete()
            throw cancelled
        } catch (error: Exception) {
            part.delete()
            throw error
        } finally {
            if (activeCall === call) activeCall = null
        }
    }

    private fun httpClient(readTimeoutSeconds: Long): OkHttpClient = dependency(OpenCodeTransport).request.newBuilder()
        .connectTimeout(20L, TimeUnit.SECONDS)
        .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
        .build()

    private fun installedVersionCode(): Long {
        val context = dependency(AppContext)
        return runCatching {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0)).longVersionCode
        }.getOrDefault(0L)
    }

    private fun updatesDir(context: Context): File = File(context.cacheDir, UPDATE_DIRECTORY)

    private fun cachedApkMatches(release: AppUpdateRelease): Boolean {
        val dir = updatesDir(dependency(AppContext))
        val file = File(dir, UPDATE_APK_NAME)
        if (!file.isFile) return false
        if (release.sizeBytes > 0L && file.length() != release.sizeBytes) {
            file.delete()
            return false
        }
        val sha256 = runCatching {
            file.inputStream().use { input ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
                digest.digest().toHex()
            }
        }.getOrNull()
        val matches = sha256 != null && sha256.equals(release.sha256, ignoreCase = true)
        if (!matches) file.delete()
        return matches
    }

    private fun clearDownloaded() {
        updatesDir(dependency(AppContext)).listFiles()?.forEach { it.delete() }
    }

    companion object Key : DependencyKey<AppUpdateClient> {
        private const val UPDATE_MANIFEST_URL = "https://github.com/tema2637/opencode-mobile/releases/download/visual/latest/visual.json"
        private const val UPDATE_APK_URL = "https://github.com/tema2637/opencode-mobile/releases/download/visual/latest/opencode-visual.apk"
        private const val UPDATE_DIRECTORY = "updates"
        private const val UPDATE_APK_NAME = "opencode-visual.apk"
        private const val PART_SUFFIX = ".part"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val DOWNLOAD_BUFFER_BYTES = 64 * 1024
        private const val PROGRESS_INTERVAL_MS = 120L

        override val liveValue: AppUpdateClient by lazy { AppUpdateClient() }
        override val testValue: AppUpdateClient get() = AppUpdateClient(isEnabled = { false })
    }
}

/** The visual channel is the fork's debug build; the release package has no feed to read. */
private fun isVisualChannel(): Boolean = runCatching { dependency(AppContext).packageName.endsWith(".debug") }.getOrDefault(false)

internal fun parseAppUpdateRelease(json: String): AppUpdateRelease? = runCatching {
    val root = JSONObject(json)
    AppUpdateRelease(
        versionCode = root.getInt("versionCode"),
        versionName = root.getString("versionName"),
        commit = if (root.isNull("commit")) null else root.optString("commit").takeIf { it.isNotEmpty() },
        sha256 = root.getString("sha256").lowercase(Locale.ROOT),
        sizeBytes = root.optLong("size", 0L),
    )
}.getOrNull()

private fun ByteArray.toHex(): String = joinToString("") { byte -> String.format(Locale.ROOT, "%02x", byte) }
