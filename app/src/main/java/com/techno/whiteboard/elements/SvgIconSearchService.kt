package com.techno.whiteboard.elements

import android.graphics.Bitmap
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class SvgIconSource(val label: String) {
    AUTO("Auto (SVG Repo + Iconify)"),
    SVGREPO("SVG Repo"),
    ICONIFY("Iconify")
}

data class OnlineSvgIcon(
    val id: String,
    val name: String,
    val svgUrl: String,
    val sourceLabel: String
)

/**
 * Searches SVG Repo (https://www.svgrepo.com) with automatic Iconify API fallback
 * (https://api.iconify.design) and caches rasterized SVG previews & high-res canvas bitmaps.
 */
object SvgIconSearchService {

    private val svgTextCache = LruCache<String, String>(120)
    private val bitmapCache = LruCache<String, Bitmap>(120)
    private val svgRepoPattern = Regex("""(?:https://www\.svgrepo\.com)?/?svg/(\d+)/([a-zA-Z0-9_-]+)""")

    internal var testTextFetcher: ((String) -> String?)? = null

    suspend fun searchIcons(
        query: String,
        source: SvgIconSource = SvgIconSource.AUTO,
        limit: Int = 36
    ): List<OnlineSvgIcon> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()

        return@withContext when (source) {
            SvgIconSource.SVGREPO -> fetchSvgRepo(cleanQuery, limit)
            SvgIconSource.ICONIFY -> fetchIconify(cleanQuery, limit)
            SvgIconSource.AUTO -> {
                val repoResults = fetchSvgRepo(cleanQuery, limit)
                if (repoResults.isNotEmpty()) repoResults else fetchIconify(cleanQuery, limit)
            }
        }
    }

    private fun fetchSvgRepo(query: String, limit: Int): List<OnlineSvgIcon> {
        val slug = query.lowercase()
            .replace(Regex("""[^a-z0-9\s-]"""), " ")
            .trim()
            .replace(Regex("""\s+"""), "-")
        if (slug.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(slug, "UTF-8").replace("+", "-")
        val url = "https://www.svgrepo.com/vectors/$encoded/"
        val html = fetchText(url) ?: return emptyList()
        return parseSvgRepoSearchHtml(html, limit)
    }

    private fun fetchIconify(query: String, limit: Int): List<OnlineSvgIcon> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.iconify.design/search?query=$encoded&limit=$limit"
        val json = fetchText(url) ?: return emptyList()
        return parseIconifySearchJson(json, limit)
    }

    fun parseSvgRepoSearchHtml(html: String, limit: Int = 36): List<OnlineSvgIcon> {
        val seen = LinkedHashMap<String, OnlineSvgIcon>()
        for (match in svgRepoPattern.findAll(html)) {
            val id = match.groupValues[1]
            val slug = match.groupValues[2].trimEnd('-')
            if (id.isEmpty() || slug.isEmpty()) continue
            if (!seen.containsKey(id)) {
                val title = slug.split('-', '_')
                    .filter { it.isNotEmpty() }
                    .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                    .ifEmpty { "Icon $id" }
                seen[id] = OnlineSvgIcon(
                    id = "svgrepo_$id",
                    name = title,
                    svgUrl = "https://www.svgrepo.com/show/$id/$slug.svg",
                    sourceLabel = "SVG Repo"
                )
                if (seen.size >= limit) break
            }
        }
        return seen.values.toList()
    }

    fun parseIconifySearchJson(jsonStr: String, limit: Int = 36): List<OnlineSvgIcon> {
        val results = mutableListOf<OnlineSvgIcon>()
        return try {
            val root = JSONObject(jsonStr)
            val iconsArr = root.optJSONArray("icons") ?: return emptyList()
            for (i in 0 until iconsArr.length()) {
                val fullId = iconsArr.optString(i).trim()
                val colonIdx = fullId.indexOf(':')
                if (colonIdx <= 0 || colonIdx >= fullId.length - 1) continue
                val prefix = fullId.substring(0, colonIdx)
                val name = fullId.substring(colonIdx + 1)
                val title = name.split('-', '_')
                    .filter { it.isNotEmpty() }
                    .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                results.add(
                    OnlineSvgIcon(
                        id = "iconify_$fullId",
                        name = title.ifEmpty { name },
                        svgUrl = "https://api.iconify.design/$prefix/$name.svg",
                        sourceLabel = "Iconify ($prefix)"
                    )
                )
                if (results.size >= limit) break
            }
            results
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun fetchAndRenderSvg(svgUrl: String, targetSizePx: Int = 160): Bitmap? = withContext(Dispatchers.IO) {
        if (svgUrl.isBlank()) return@withContext null
        val cacheKey = "$svgUrl@$targetSizePx"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

        val svgXml = svgTextCache.get(svgUrl) ?: fetchText(svgUrl)?.also {
            if (it.contains("<svg", ignoreCase = true)) {
                svgTextCache.put(svgUrl, it)
            }
        } ?: return@withContext null

        val bmp = SvgRasterizer.renderSvgToBitmap(svgXml, targetSizePx) ?: return@withContext null
        bitmapCache.put(cacheKey, bmp)
        bmp
    }

    private fun fetchText(urlStr: String): String? {
        testTextFetcher?.let { return it.invoke(urlStr) }
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36")
                setRequestProperty("Accept", "application/json,text/html,image/svg+xml,*/*")
                instanceFollowRedirects = true
                connectTimeout = 9000
                readTimeout = 9000
            }
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (e: Exception) {
            null
        }
    }
}
