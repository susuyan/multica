package ai.multica.android.data.update

import ai.multica.android.BuildConfig
import ai.multica.android.data.model.MulticaJson
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

@Serializable
data class GitHubReleaseAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0L,
)

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Int?,
    val apkName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val releaseNotes: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AppReleaseInfo) : UpdateState
    data class Downloading(val release: AppReleaseInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val release: AppReleaseInfo, val apkFile: File) : UpdateState
    data class Error(val message: String) : UpdateState
}

class AppUpdater(
    private val context: Context,
    private val githubApiBaseUrl: String = "https://api.github.com",
    private val githubRepo: String = BuildConfig.GITHUB_REPO,
    private val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val flavor: String = BuildConfig.FLAVOR,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _dialogDismissed = MutableStateFlow(false)
    val dialogDismissed: StateFlow<Boolean> = _dialogDismissed.asStateFlow()

    suspend fun checkForUpdate(silent: Boolean = false): AppReleaseInfo? {
        if (!silent) {
            _state.value = UpdateState.Checking
            _dialogDismissed.value = false
        }
        return withContext(Dispatchers.IO) {
            try {
                val url = "${githubApiBaseUrl.trimEnd('/')}/repos/$githubRepo/releases?per_page=15"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Multica-Android/$currentVersionName")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        if (!silent) {
                            _state.value = UpdateState.Error("HTTP ${response.code}")
                        }
                        return@withContext null
                    }
                    val body = response.body?.string().orEmpty()
                    val releases = MulticaJson.decodeFromString<List<GitHubReleaseDto>>(body)
                    val latest = selectLatestAndroidRelease(releases, flavor)
                    if (latest != null && isNewerVersion(latest, currentVersionCode, currentVersionName)) {
                        _dialogDismissed.value = false
                        _state.value = UpdateState.Available(latest)
                        latest
                    } else {
                        if (!silent) {
                            _state.value = UpdateState.UpToDate
                        }
                        null
                    }
                }
            } catch (e: Exception) {
                if (!silent) {
                    _state.value = UpdateState.Error(e.message ?: "Failed to check updates")
                }
                null
            }
        }
    }

    suspend fun downloadUpdate(release: AppReleaseInfo): File? {
        _state.value = UpdateState.Downloading(release, 0f)
        return withContext(Dispatchers.IO) {
            try {
                val updatesDir = File(context.cacheDir, "updates").apply {
                    if (!exists()) mkdirs()
                    // Clean up previous APKs to keep cache lean.
                    listFiles()?.forEach { old ->
                        if (old.name != release.apkName) old.delete()
                    }
                }
                val targetFile = File(updatesDir, release.apkName)
                val tempFile = File(updatesDir, "${release.apkName}.part")

                val request = Request.Builder()
                    .url(release.downloadUrl)
                    .header("User-Agent", "Multica-Android/$currentVersionName")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        _state.value = UpdateState.Error("Download failed: HTTP ${response.code}")
                        return@withContext null
                    }
                    val responseBody = response.body ?: run {
                        _state.value = UpdateState.Error("Empty download body")
                        return@withContext null
                    }
                    val total = responseBody.contentLength().takeIf { it > 0 } ?: release.sizeBytes
                    var downloaded = 0L
                    responseBody.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var read = input.read(buffer)
                            while (read >= 0) {
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (total > 0) {
                                    val progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                    _state.value = UpdateState.Downloading(release, progress)
                                }
                                read = input.read(buffer)
                            }
                            output.flush()
                        }
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                _state.value = UpdateState.ReadyToInstall(release, targetFile)
                targetFile
            } catch (e: Exception) {
                _state.value = UpdateState.Error(e.message ?: "Download failed")
                null
            }
        }
    }

    fun installApk(apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    fun dismissDialog() {
        _dialogDismissed.value = true
    }

    fun reopenDialog() {
        _dialogDismissed.value = false
    }

    companion object {
        private val VERSION_CODE_REGEX = Regex("""<!--\s*versionCode\s*:\s*(\d+)\s*-->""")

        fun selectLatestAndroidRelease(
            releases: List<GitHubReleaseDto>,
            flavor: String = "prod",
        ): AppReleaseInfo? {
            for (release in releases) {
                if (release.draft || release.prerelease) continue
                if (!release.tagName.startsWith("android-v")) continue
                val apkAssets = release.assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
                if (apkAssets.isEmpty()) continue
                val chosenAsset = apkAssets.firstOrNull {
                    it.name.contains("-$flavor-", ignoreCase = true)
                } ?: apkAssets.first()

                val versionName = release.tagName.removePrefix("android-v")
                val versionCode = VERSION_CODE_REGEX.find(release.body)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull()
                val cleanedNotes = release.body
                    .replace(VERSION_CODE_REGEX, "")
                    .trim()

                return AppReleaseInfo(
                    tagName = release.tagName,
                    versionName = versionName,
                    versionCode = versionCode,
                    apkName = chosenAsset.name,
                    downloadUrl = chosenAsset.downloadUrl,
                    sizeBytes = chosenAsset.size,
                    releaseNotes = cleanedNotes,
                )
            }
            return null
        }

        fun isNewerVersion(
            remote: AppReleaseInfo,
            currentVersionCode: Int,
            currentVersionName: String,
        ): Boolean {
            if (remote.versionCode != null) {
                return remote.versionCode > currentVersionCode
            }
            return compareSemVer(remote.versionName, currentVersionName) > 0
        }

        fun compareSemVer(a: String, b: String): Int {
            val partsA = a.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
            val partsB = b.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
            val max = maxOf(partsA.size, partsB.size)
            for (i in 0 until max) {
                val va = partsA.getOrElse(i) { 0 }
                val vb = partsB.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }
    }
}
