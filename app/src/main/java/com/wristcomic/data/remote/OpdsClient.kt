package com.wristcomic.data.remote

import android.content.Context
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader

data class OpdsConfig(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = ""
)

data class OpdsEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val navUrl: String?,
    val downloadUrl: String?,
    val downloadMime: String?
) {
    val isDownloadable: Boolean get() = !downloadUrl.isNullOrBlank()
}

data class OpdsFeed(
    val title: String,
    val entries: List<OpdsEntry>
)

class OpdsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("opds_config", Context.MODE_PRIVATE)

    fun load(): OpdsConfig = OpdsConfig(
        serverUrl = prefs.getString(KEY_URL, "").orEmpty(),
        username = prefs.getString(KEY_USER, "").orEmpty(),
        password = prefs.getString(KEY_PASS, "").orEmpty()
    )

    fun save(config: OpdsConfig) {
        prefs.edit()
            .putString(KEY_URL, config.serverUrl.trim())
            .putString(KEY_USER, config.username.trim())
            .putString(KEY_PASS, config.password)
            .apply()
    }

    private companion object {
        const val KEY_URL = "server_url"
        const val KEY_USER = "username"
        const val KEY_PASS = "password"
    }
}

/**
 * Standard OPDS 1.2 Atom client compatible with Komga, Kavita, Calibre-Web, and LANraragi.
 */
object OpdsClient {
    suspend fun fetchFeed(config: OpdsConfig, targetUrl: String? = null): Result<OpdsFeed> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = normalizeUrl(targetUrl ?: config.serverUrl)
                    ?: error("请填写有效的 OPDS 服务器地址")
                val req = buildRequest(url, config)
                CopyMangaApi.sharedClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("连接失败（HTTP ${resp.code}）")
                    val xml = resp.body?.string().orEmpty()
                    if (xml.isBlank()) error("服务器返回内容为空")
                    parseAtomFeed(xml, url)
                }
            }
        }

    suspend fun downloadEntry(
        config: OpdsConfig,
        entry: OpdsEntry,
        comicsDir: File,
        onProgress: (done: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val url = entry.downloadUrl ?: error("该条目没有可下载的漫画包")
            val req = buildRequest(url, config)
            val safeName = entry.title
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(64)
                .ifBlank { "opds_comic" }
            val ext = if (entry.downloadMime?.contains("zip", ignoreCase = true) == true ||
                url.endsWith(".zip", ignoreCase = true)
            ) "zip" else "cbz"
            val target = File(comicsDir, "$safeName.$ext")
            val part = File(comicsDir, "$safeName.$ext.part")

            CopyMangaApi.sharedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("下载失败（HTTP ${resp.code}）")
                val body = resp.body ?: error("响应为空")
                val total = body.contentLength()
                var done = 0L
                val buf = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(part).use { out ->
                        while (true) {
                            val r = input.read(buf)
                            if (r < 0) break
                            out.write(buf, 0, r)
                            done += r
                            onProgress(done, total)
                        }
                        out.flush()
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            target
        }
    }

    private fun buildRequest(url: String, config: OpdsConfig): Request {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "WristComic/OPDS")
            .header("Accept", "application/atom+xml, application/xml, text/xml, */*")
        if (config.username.isNotBlank()) {
            builder.header("Authorization", Credentials.basic(config.username, config.password))
        }
        return builder.build()
    }

    private fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return withScheme.toHttpUrlOrNull()?.toString()
    }

    private fun resolveHref(baseUrl: String, href: String): String? {
        val base = baseUrl.toHttpUrlOrNull() ?: return null
        return base.resolve(href)?.toString()
    }

    private fun parseAtomFeed(xml: String, baseUrl: String): OpdsFeed {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var feedTitle = "自建书库"
        val entries = ArrayList<OpdsEntry>()
        var inEntry = false
        var curId = ""
        var curTitle = ""
        var curSub = ""
        var curNav: String? = null
        var curDl: String? = null
        var curMime: String? = null
        var currentTag = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.substringAfter(':').lowercase()
                    currentTag = tag
                    if (tag == "entry") {
                        inEntry = true
                        curId = ""
                        curTitle = ""
                        curSub = ""
                        curNav = null
                        curDl = null
                        curMime = null
                    } else if (inEntry && tag == "link") {
                        val href = parser.getAttributeValue(null, "href").orEmpty()
                        val rel = parser.getAttributeValue(null, "rel").orEmpty().lowercase()
                        val type = parser.getAttributeValue(null, "type").orEmpty().lowercase()
                        val resolved = if (href.isNotBlank()) resolveHref(baseUrl, href) else null
                        if (resolved != null) {
                            val isAcq = rel.contains("acquisition") ||
                                type.contains("comicbook") ||
                                type.contains("application/zip") ||
                                href.endsWith(".cbz", true) ||
                                href.endsWith(".zip", true)
                            val isAtom = type.contains("atom+xml") || rel == "subsection"
                            if (isAcq && curDl == null) {
                                curDl = resolved
                                curMime = type
                            } else if (isAtom && curNav == null && !rel.contains("image")) {
                                curNav = resolved
                            }
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        if (inEntry) {
                            when (currentTag) {
                                "id" -> if (curId.isBlank()) curId = text
                                "title" -> if (curTitle.isBlank()) curTitle = text
                                "summary", "content" -> if (curSub.isBlank()) curSub = text
                            }
                        } else if (currentTag == "title" && feedTitle == "自建书库") {
                            feedTitle = text
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name.substringAfter(':').lowercase()
                    if (tag == "entry" && inEntry) {
                        if (curTitle.isNotBlank() && (curNav != null || curDl != null)) {
                            entries += OpdsEntry(
                                id = curId.ifBlank { "$curTitle#${entries.size}" },
                                title = curTitle,
                                subtitle = curSub,
                                navUrl = curNav,
                                downloadUrl = curDl,
                                downloadMime = curMime
                            )
                        }
                        inEntry = false
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return OpdsFeed(title = feedTitle, entries = entries)
    }
}
