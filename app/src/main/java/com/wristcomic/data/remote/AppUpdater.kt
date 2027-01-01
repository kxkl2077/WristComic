package com.wristcomic.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.wristcomic.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ReleaseUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val hasUpdate: Boolean,
    val isPreRelease: Boolean = false
)

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object PermissionRequested : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
}

object AppUpdater {
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/kxkl2077/WristComic/releases/latest"
    private const val ALL_RELEASES_API =
        "https://api.github.com/repos/kxkl2077/WristComic/releases?per_page=10"
    private val MIRROR_PREFIXES = listOf(
        "https://gh-proxy.com/",
        "https://ghfast.top/",
        "https://mirror.ghproxy.com/"
    )

    suspend fun checkLatestRelease(
        includePreRelease: Boolean = false,
        useMirrorFallback: Boolean = true
    ): Result<ReleaseUpdateInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val baseUrl = if (includePreRelease) ALL_RELEASES_API else LATEST_RELEASE_API
                val candidates = buildList {
                    add(baseUrl)
                    if (useMirrorFallback) {
                        MIRROR_PREFIXES.forEach { prefix -> add(prefix + baseUrl) }
                    }
                }
                var lastErr: Throwable? = null
                var body = ""
                for (candidateUrl in candidates) {
                    try {
                        val request = Request.Builder()
                            .url(candidateUrl)
                            .header("Accept", "application/vnd.github+json")
                            .header("User-Agent", "WristComic/${BuildConfig.VERSION_NAME}")
                            .build()
                        CopyMangaApi.sharedClient.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) {
                                error("检查失败（HTTP ${response.code}）")
                            }
                            val text = response.body?.string().orEmpty()
                            if (text.isBlank()) error("返回内容为空")
                            body = text
                        }
                        lastErr = null
                        break
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        lastErr = t
                    }
                }
                if (lastErr != null) throw lastErr

                val json = if (includePreRelease) {
                    val list = JSONArray(body)
                    var picked: JSONObject? = null
                    for (i in 0 until list.length()) {
                        val item = list.optJSONObject(i) ?: continue
                        if (item.optBoolean("draft", false)) continue
                        picked = item
                        break
                    }
                    picked ?: error("暂无可用发布版本")
                } else {
                    JSONObject(body)
                }

                val tagName = json.optString("tag_name").trim()
                val versionName = tagName.removePrefix("v").removePrefix("V").trim()
                if (versionName.isBlank()) error("未解析到版本号")

                val isPre = json.optBoolean("prerelease", false) ||
                    versionName.contains('-')
                val notes = json.optString("body").trim()
                val assets = json.optJSONArray("assets")
                var apkName = ""
                var apkUrl = ""
                var apkSize = 0L

                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        val downloadUrl = asset.optString("browser_download_url")
                        if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                            apkName = name
                            apkUrl = downloadUrl
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }

                if (apkUrl.isBlank()) {
                    error("该版本暂未上传 APK 安装包")
                }

                ReleaseUpdateInfo(
                    tagName = tagName,
                    versionName = versionName,
                    releaseNotes = notes,
                    apkName = apkName,
                    apkUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    hasUpdate = isNewerVersion(versionName, BuildConfig.VERSION_NAME),
                    isPreRelease = isPre
                )
            }
        }

    suspend fun downloadApk(
        context: Context,
        info: ReleaseUpdateInfo,
        useMirrorFallback: Boolean = true,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = info.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "wristcomic-${info.versionName}.apk" }
        val targetFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")

        try {
            // Reuse already downloaded complete APK if size matches.
            if (targetFile.isFile && info.apkSizeBytes > 0L && targetFile.length() == info.apkSizeBytes) {
                onProgress(info.apkSizeBytes, info.apkSizeBytes)
                return@withContext Result.success(targetFile)
            }

            // Clean stale cached update files to save watch storage.
            updatesDir.listFiles().orEmpty().forEach { existing ->
                if (existing.name != safeName) existing.delete()
            }

            val downloadCandidates = buildList {
                add(info.apkUrl)
                if (useMirrorFallback) {
                    MIRROR_PREFIXES.forEach { prefix -> add(prefix + info.apkUrl) }
                }
            }

            var lastDownloadErr: Throwable? = null
            for (url in downloadCandidates) {
                partFile.delete()
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "WristComic/${BuildConfig.VERSION_NAME}")
                    .build()

                val call = CopyMangaApi.sharedClient.newCall(request)
                val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                    if (cause != null) call.cancel()
                }
                try {
                    call.execute().use { response ->
                        if (!response.isSuccessful) {
                            error("下载失败（HTTP ${response.code}）")
                        }
                        val body = response.body ?: error("安装包响应为空")
                        val total = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                        var downloaded = 0L
                        var lastEmitAt = 0L

                        body.byteStream().use { input ->
                            FileOutputStream(partFile).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    output.write(buffer, 0, read)
                                    downloaded += read
                                    val now = System.currentTimeMillis()
                                    if (now - lastEmitAt >= 120L || (total > 0L && downloaded >= total)) {
                                        lastEmitAt = now
                                        onProgress(downloaded, total)
                                    }
                                }
                                output.flush()
                            }
                        }
                    }
                    lastDownloadErr = null
                    break
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    if (currentCoroutineContext()[Job]?.isCancelled == true) {
                        throw CancellationException("Download cancelled", t)
                    }
                    lastDownloadErr = t
                } finally {
                    cancelHandle?.dispose()
                }
            }
            if (lastDownloadErr != null) throw lastDownloadErr

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            Result.success(targetFile)
        } catch (ce: CancellationException) {
            partFile.delete()
            throw ce
        } catch (t: Throwable) {
            partFile.delete()
            if (currentCoroutineContext()[Job]?.isCancelled == true) {
                throw CancellationException("Download cancelled", t)
            }
            Result.failure(t)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.isFile) {
            return InstallLaunchResult.Failed("安装包文件不存在，请重新下载")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val openedPerm = runCatching { context.startActivity(permIntent) }.isSuccess
            if (openedPerm) {
                return InstallLaunchResult.PermissionRequested
            }
        }

        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        }.getOrElse { err ->
            InstallLaunchResult.Failed("无法打开系统安装器：${err.message ?: "设备不支持"}")
        }
    }

    fun isNewerVersion(remote: String, local: String): Boolean {
        val rCore = parseVersionNumbers(remote)
        val lCore = parseVersionNumbers(local)
        val maxLen = maxOf(rCore.size, lCore.size)
        for (i in 0 until maxLen) {
            val r = rCore.getOrElse(i) { 0 }
            val l = lCore.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        // Same numeric core: compare pre-release qualifiers (alpha < beta < rc < stable).
        val rPre = parsePreReleaseRank(remote)
        val lPre = parsePreReleaseRank(local)
        if (rPre.first != lPre.first) return rPre.first > lPre.first
        return rPre.second > lPre.second
    }

    private fun parseVersionNumbers(raw: String): List<Int> {
        val core = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        return core.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    private fun parsePreReleaseRank(raw: String): Pair<Int, Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        val suffix = cleaned.substringAfter('-', "").lowercase()
        if (suffix.isBlank()) return 4 to 0 // stable release beats any pre-release
        val stage = when {
            suffix.startsWith("rc") -> 3
            suffix.startsWith("beta") -> 2
            suffix.startsWith("alpha") -> 1
            else -> 0
        }
        val num = Regex("\\d+").find(suffix)?.value?.toIntOrNull() ?: 0
        return stage to num
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format("%.1f MB", mb) else "${bytes / 1024} KB"
    }
}
