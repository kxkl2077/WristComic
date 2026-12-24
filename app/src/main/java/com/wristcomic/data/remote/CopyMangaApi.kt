package com.wristcomic.data.remote

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class CopyMangaApiException(message: String) : Exception(message)

/**
 * 拷贝漫画 (api.copy5000.com) v3 REST API 客户端。
 */
class CopyMangaApi(apiBaseUrl: String = DEFAULT_API_BASE) {

    private val apiBase: String = normalizeApiBase(apiBaseUrl)

    fun search(keyword: String, page: Int, pageSize: Int = 5): OnlineSearchResult {
        val safePage = page.coerceAtLeast(1)
        val offset = (safePage - 1) * pageSize
        val url = buildUrl("api", "v3", "search", "comic") {
            addQueryParameter("platform", PLATFORM)
            addQueryParameter("q", keyword)
            addQueryParameter("limit", pageSize.toString())
            addQueryParameter("offset", offset.toString())
            addQueryParameter("q_type", "")
            addQueryParameter("_update", "true")
        }
        val results = requestResults(url)
        val list = results.optJSONArray("list") ?: JSONArray()
        val items = parseComicList(list, wrappedInComic = false)
        return OnlineSearchResult(
            items = items,
            total = results.optInt("total", items.size),
            page = safePage
        )
    }

    fun popular(page: Int, pageSize: Int = 5): OnlineSearchResult {
        val safePage = page.coerceAtLeast(1)
        val offset = (safePage - 1) * pageSize
        val url = buildUrl("api", "v3", "comics") {
            addQueryParameter("limit", pageSize.toString())
            addQueryParameter("offset", offset.toString())
            addQueryParameter("ordering", "-popular")
            addQueryParameter("_update", "true")
        }
        val results = requestResults(url)
        val list = results.optJSONArray("list") ?: JSONArray()
        val items = parseComicList(list, wrappedInComic = false)
        return OnlineSearchResult(
            items = items,
            total = results.optInt("total", items.size),
            page = safePage
        )
    }

    fun album(pathWord: String, preferredGroup: String? = null): OnlineAlbum {
        val url = buildUrl("api", "v3", "comic2", pathWord) {
            addQueryParameter("platform", PLATFORM)
            addQueryParameter("_update", "true")
        }
        val results = requestResults(url)
        val comic = results.optJSONObject("comic")
            ?: throw CopyMangaApiException("无法解析作品详情")

        val groupsObj = results.optJSONObject("groups")
        val groups = parseGroups(groupsObj)
        val activeGroup = when {
            !preferredGroup.isNullOrBlank() && groups.any { it.pathWord == preferredGroup } -> preferredGroup
            groups.any { it.pathWord == DEFAULT_GROUP } -> DEFAULT_GROUP
            groups.isNotEmpty() -> groups.first().pathWord
            else -> DEFAULT_GROUP
        }

        val chapters = chapters(pathWord, activeGroup)
        val authors = comic.optJSONArray("author").extractNames()
        val tags = comic.optJSONArray("theme").extractNames()
        val status = comic.optJSONObject("status")?.optString("display").orEmpty()

        return OnlineAlbum(
            id = comic.optString("path_word").ifBlank { pathWord },
            name = comic.optString("name").ifBlank { pathWord },
            author = authors.joinToString(" / "),
            status = status,
            brief = comic.optString("brief").trim(),
            tags = tags,
            groups = groups,
            activeGroup = activeGroup,
            chapters = chapters,
            coverUrl = comic.optString("cover")
        )
    }

    fun chapters(pathWord: String, groupPathWord: String = DEFAULT_GROUP): List<OnlineChapter> {
        val all = ArrayList<OnlineChapter>()
        var offset = 0
        while (true) {
            val url = buildUrl("api", "v3", "comic", pathWord, "group", groupPathWord, "chapters") {
                addQueryParameter("limit", CHAPTER_BATCH_LIMIT.toString())
                addQueryParameter("offset", offset.toString())
                addQueryParameter("_update", "true")
            }
            val results = requestResults(url)
            val list = results.optJSONArray("list") ?: break
            if (list.length() == 0) break

            for (i in 0 until list.length()) {
                val obj = list.optJSONObject(i) ?: continue
                val uuid = obj.optString("uuid")
                if (uuid.isBlank()) continue
                all += OnlineChapter(
                    chapterId = uuid,
                    name = obj.optString("name").ifBlank { "第 ${all.size + 1} 话" },
                    sort = obj.optInt("ordered", obj.optInt("index", all.size + 1)),
                    groupPathWord = obj.optString("group_path_word").ifBlank { groupPathWord },
                    pageCount = obj.optInt("size", 0)
                )
            }

            val total = results.optInt("total", all.size)
            offset += list.length()
            if (all.size >= total || list.length() < CHAPTER_BATCH_LIMIT) break
        }
        return all
    }

    fun chapter(pathWord: String, chapterId: String): OnlineChapterDetail {
        val url = buildUrl("api", "v3", "comic", pathWord, "chapter2", chapterId) {
            addQueryParameter("platform", PLATFORM)
            addQueryParameter("_update", "true")
        }
        val results = requestResults(url)
        val chapterObj = results.optJSONObject("chapter")
            ?: throw CopyMangaApiException("无法解析章节数据")
        val contents = chapterObj.optJSONArray("contents")
            ?: throw CopyMangaApiException("章节没有图片")
        val words = chapterObj.optJSONArray("words")

        val ordered = ArrayList<Pair<Int, String>>(contents.length())
        for (i in 0 until contents.length()) {
            val itemUrl = contents.optJSONObject(i)?.optString("url").orEmpty()
            if (itemUrl.isBlank()) continue
            val order = if (words != null && i < words.length()) words.optInt(i, i) else i
            ordered += order to itemUrl
        }
        if (ordered.isEmpty()) throw CopyMangaApiException("章节没有图片")

        val images = ordered
            .sortedBy { it.first }
            .mapIndexed { idx, (_, imgUrl) ->
                OnlineImage(
                    url = imgUrl,
                    filename = "%03d".format(idx + 1)
                )
            }

        return OnlineChapterDetail(
            chapterId = chapterId,
            name = chapterObj.optString("name").ifBlank { "第 1 话" },
            images = images
        )
    }

    fun ping(): Long {
        val start = System.currentTimeMillis()
        val url = buildUrl("api", "v3", "comics") {
            addQueryParameter("limit", "1")
            addQueryParameter("offset", "0")
            addQueryParameter("ordering", "-popular")
            addQueryParameter("_update", "true")
        }
        requestResults(url)
        return (System.currentTimeMillis() - start).coerceAtLeast(1L)
    }

    fun fetchImage(url: String): ByteArray {
        val parsed = url.toHttpUrlOrNull()
            ?: throw CopyMangaApiException("图片地址无效")
        val request = Request.Builder()
            .url(parsed)
            .header("User-Agent", IMAGE_USER_AGENT)
            .header("Referer", WEB_REFERER)
            .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            .build()

        sharedClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw CopyMangaApiException("图片下载失败：HTTP ${response.code}")
            }
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val bytes = response.body?.bytes() ?: throw CopyMangaApiException("图片内容为空")
            if (!contentType.startsWith("image/") && bytes.size < 1024) {
                throw CopyMangaApiException("返回的不是图片（${contentType.ifBlank { "unknown" }}）")
            }
            if (bytes.size < 128) throw CopyMangaApiException("图片内容过短")
            return bytes
        }
    }

    private fun buildUrl(
        vararg segments: String,
        query: HttpUrl.Builder.() -> Unit = {}
    ): HttpUrl {
        val builder = apiBase.toHttpUrlOrNull()?.newBuilder()
            ?: throw CopyMangaApiException("接口地址无效：$apiBase")
        segments.forEach { builder.addPathSegment(it) }
        builder.query()
        return builder.build()
    }

    private fun requestResults(url: HttpUrl): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", API_USER_AGENT)
            .header("platform", PLATFORM)
            .header("version", API_VERSION)
            .header("region", REGION)
            .header("webp", WEBP)
            .header("Accept", "application/json")
            .build()

        sharedClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val hint = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                val msg = if (hint.isNotBlank()) "HTTP ${response.code}：$hint" else "接口请求失败：HTTP ${response.code}"
                throw CopyMangaApiException(msg)
            }
            if (body.isBlank()) throw CopyMangaApiException("接口返回为空")

            val root = runCatching { JSONObject(body) }.getOrNull()
                ?: throw CopyMangaApiException("接口返回格式异常")
            val code = root.optInt("code", 200)
            if (code != 200) {
                val msg = root.optString("message").ifBlank { "接口错误 ($code)" }
                throw CopyMangaApiException(msg)
            }
            return root.optJSONObject("results")
                ?: throw CopyMangaApiException("接口未返回 results")
        }
    }

    private fun parseComicList(array: JSONArray, wrappedInComic: Boolean): List<OnlineSearchItem> {
        val items = ArrayList<OnlineSearchItem>(array.length())
        for (i in 0 until array.length()) {
            val raw = array.optJSONObject(i) ?: continue
            val obj = if (wrappedInComic) (raw.optJSONObject("comic") ?: raw) else raw
            val pathWord = obj.optString("path_word")
            if (pathWord.isBlank()) continue
            val authors = obj.optJSONArray("author").extractNames()
                .ifEmpty {
                    obj.optString("author_alias")
                        .takeIf { it.isNotBlank() }
                        ?.let { listOf(it) }
                        .orEmpty()
                }
            items += OnlineSearchItem(
                id = pathWord,
                name = obj.optString("name").ifBlank { pathWord },
                author = authors.joinToString(" / "),
                coverUrl = obj.optString("cover")
            )
        }
        return items
    }

    private fun parseGroups(groupsObj: JSONObject?): List<OnlineChapterGroup> {
        if (groupsObj == null) return emptyList()
        val list = ArrayList<OnlineChapterGroup>()
        val keys = groupsObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val obj = groupsObj.optJSONObject(key) ?: continue
            val pathWord = obj.optString("path_word").ifBlank { key }
            val name = obj.optString("name").ifBlank { pathWord }
            val count = obj.optInt("count", 0)
            if (count > 0 || pathWord == DEFAULT_GROUP) {
                list += OnlineChapterGroup(pathWord = pathWord, name = name, count = count)
            }
        }
        return list.sortedWith(compareByDescending<OnlineChapterGroup> { it.pathWord == DEFAULT_GROUP }.thenBy { it.name })
    }

    private fun JSONArray?.extractNames(): List<String> {
        if (this == null) return emptyList()
        val result = ArrayList<String>(length())
        for (i in 0 until length()) {
            val name = optJSONObject(i)?.optString("name").orEmpty().trim()
            if (name.isNotBlank()) result += name
        }
        return result
    }

    companion object {
        const val DEFAULT_API_BASE = "https://api.copy5000.com"
        const val WEB_REFERER = "https://www.copy5000.com/"
        private const val DEFAULT_GROUP = "default"
        private const val CHAPTER_BATCH_LIMIT = 500
        private const val PLATFORM = "1"
        private const val API_VERSION = "2025.01.08"
        private const val REGION = "0"
        private const val WEBP = "1"
        private const val API_USER_AGENT = "COPY/3.0.6"
        private const val IMAGE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Wear OS) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

        fun normalizeApiBase(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isBlank()) return DEFAULT_API_BASE
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val parsed = withScheme.toHttpUrlOrNull() ?: return withScheme
            // www.* only serves search JSON on /api/v3; full comic/chapter endpoints live on api.*.
            return when (parsed.host.lowercase()) {
                "www.copy5000.com", "copy5000.com" -> DEFAULT_API_BASE
                "www.copy4000.com", "copy4000.com" -> "https://api.copy4000.com"
                "www.mangacopy.com", "mangacopy.com" -> "https://api.mangacopy.com"
                else -> withScheme
            }
        }

        val sharedClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .dispatcher(Dispatcher().apply {
                maxRequests = 12
                maxRequestsPerHost = 6
            })
            .build()
    }
}
