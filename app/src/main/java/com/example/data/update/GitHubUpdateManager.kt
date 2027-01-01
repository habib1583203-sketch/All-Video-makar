package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.example.BuildConfig
import com.example.core.VersionUtils
import com.example.data.model.DownloadState
import com.example.data.model.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

private const val MAX_APK_DOWNLOAD_BYTES = 200L * 1024L * 1024L

class GitHubUpdateManager {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    /**
     * Checks the latest published (non-draft, non-prerelease) GitHub Release.
     * Returns UpdateInfo only if its tag version is newer than BuildConfig.VERSION_NAME.
     */
    suspend fun checkLatestRelease(
        owner: String,
        repo: String,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        if (cleanOwner.isBlank() || cleanRepo.isBlank()) {
            return@withContext Result.success(null)
        }

        val url = "https://api.github.com/repos/$cleanOwner/$cleanRepo/releases/latest"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "SocialPostMakerAI/$currentVersionName")
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 404) return@use null
                    if (response.code == 403 || response.code == 429) {
                        error("GitHub update check hit a temporary limit. Please try again later.")
                    }
                    error("Could not check GitHub updates (HTTP ${response.code}).")
                }

                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val json = JSONObject(body)

                if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                    return@use null
                }

                val tagName = json.optString("tag_name", "").trim()
                if (!VersionUtils.isNewer(tagName, currentVersionName)) {
                    return@use null
                }

                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                var apkSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        val candidateUrl = asset.optString("browser_download_url", "")
                        if (name.endsWith(".apk", ignoreCase = true) && candidateUrl.startsWith("https://")) {
                            apkUrl = candidateUrl
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }

                UpdateInfo(
                    versionName = tagName,
                    releaseTitle = json.optString("name", tagName).ifBlank { tagName },
                    releaseNotes = json.optString("body", "A new version is available."),
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    htmlUrl = json.optString("html_url", "https://github.com/$cleanOwner/$cleanRepo/releases")
                )
            }
        }.recoverCatching { err ->
            throw mapFriendlyUpdateException(err)
        }
    }

    fun downloadApk(context: Context, update: UpdateInfo): Flow<DownloadState> = flow {
        if (update.apkDownloadUrl.isBlank() || !update.apkDownloadUrl.startsWith("https://")) {
            emit(DownloadState.Error("No secure HTTPS APK file found in this GitHub release."))
            return@flow
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        cleanupStaleUpdates(updatesDir)
        val safeName = update.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val destFile = File(updatesDir, "SocialPostMakerAI_$safeName.apk")

        try {
            val request = Request.Builder()
                .url(update.apkDownloadUrl)
                .header("User-Agent", "SocialPostMakerAI/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    emit(DownloadState.Error("Download failed (HTTP ${response.code})."))
                    return@flow
                }

                val body = response.body ?: run {
                    emit(DownloadState.Error("Download returned an empty file."))
                    return@flow
                }

                val contentLen = body.contentLength()
                if (contentLen > MAX_APK_DOWNLOAD_BYTES) {
                    emit(DownloadState.Error("APK download exceeds safe size limit."))
                    return@flow
                }
                val totalBytes = contentLen.takeIf { it > 0L } ?: update.apkSizeBytes
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > MAX_APK_DOWNLOAD_BYTES) {
                                error("Downloaded APK exceeded safe size limit.")
                            }
                            output.write(buffer, 0, read)
                            val pct = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            emit(DownloadState.Downloading(pct, downloaded, totalBytes))
                        }
                        output.flush()
                    }
                }
            }

            if (!isValidApkFile(destFile)) {
                runCatching { destFile.delete() }
                emit(DownloadState.Error("Downloaded APK failed integrity check. Please try again."))
                return@flow
            }

            emit(DownloadState.ReadyToInstall(destFile.absolutePath))
        } catch (e: Exception) {
            runCatching { destFile.delete() }
            emit(DownloadState.Error(mapFriendlyUpdateException(e).message ?: "Failed to download update."))
        }
    }.flowOn(Dispatchers.IO)

    fun launchInstaller(context: Context, filePath: String): Boolean {
        val file = File(filePath)
        if (!isValidApkFile(file)) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri()
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    internal fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 4L || file.length() > MAX_APK_DOWNLOAD_BYTES) {
            return false
        }
        return runCatching {
            FileInputStream(file).use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                // Every APK is a ZIP archive starting with PK\x03\x04
                read == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }

    private fun cleanupStaleUpdates(updatesDir: File) {
        val cutoffMs = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(3)
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoffMs) {
                runCatching { file.delete() }
            }
        }
    }

    private fun mapFriendlyUpdateException(err: Throwable): Exception = when (err) {
        is UnknownHostException, is ConnectException -> Exception(
            "You appear to be offline. Connect to the internet to check for or download updates."
        )
        is SocketTimeoutException -> Exception(
            "The GitHub connection timed out. Please try again."
        )
        is IOException -> Exception(
            "Network error while contacting GitHub. Please check your connection and try again."
        )
        is Exception -> err
        else -> Exception("Could not check GitHub updates. Please try again.")
    }
}
