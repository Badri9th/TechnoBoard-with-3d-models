package com.techno.whiteboard.search

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class SearchImageItem(
    val title: String,
    val thumbUrl: String,
    val fullUrl: String
)

object ImageSearchService {

    suspend fun searchImages(query: String): List<SearchImageItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<SearchImageItem>()
        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val endpoint = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=$encodedQuery&gsrnamespace=6&gsrlimit=20&prop=imageinfo&iiprop=url|thumburl&iiurlwidth=800&format=json"

            val url = URL(endpoint)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "TechnoWhiteboard/1.0 (Android; DigitalBoard)")
            connection.connectTimeout = 8000
            connection.readTimeout = 8000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val jsonStr = connection.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(jsonStr)
                val queryObj = root.optJSONObject("query")
                val pagesObj = queryObj?.optJSONObject("pages")

                if (pagesObj != null) {
                    val keys = pagesObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val page = pagesObj.getJSONObject(key)
                        val title = page.optString("title", "Image").replace("File:", "")
                        val imageInfoArray = page.optJSONArray("imageinfo")
                        if (imageInfoArray != null && imageInfoArray.length() > 0) {
                            val info = imageInfoArray.getJSONObject(0)
                            val thumbUrl = info.optString("thumburl", "")
                            val fullUrl = info.optString("url", thumbUrl)
                            if (fullUrl.isNotEmpty()) {
                                results.add(SearchImageItem(title, thumbUrl, fullUrl))
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        results
    }

    suspend fun downloadBitmap(imageUrl: String, referer: String? = null): Bitmap? = withContext(Dispatchers.IO) {
        if (imageUrl.startsWith("data:image/", ignoreCase = true)) {
            try {
                val commaIndex = imageUrl.indexOf(',')
                if (commaIndex != -1) {
                    val base64Data = imageUrl.substring(commaIndex + 1)
                    val decodedBytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                    val opts = BitmapFactory.Options().apply {
                        inScaled = false
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    return@withContext BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size, opts)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            return@withContext null
        }

        var currentUrl = imageUrl
        var redirects = 0
        val maxRedirects = 6

        while (redirects < maxRedirects) {
            try {
                val url = URL(currentUrl)
                val conn = url.openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.requestMethod = "GET"
                conn.setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                )
                conn.setRequestProperty(
                    "Accept",
                    "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8"
                )
                if (!referer.isNullOrEmpty()) {
                    conn.setRequestProperty("Referer", referer)
                } else {
                    conn.setRequestProperty("Referer", "${url.protocol}://${url.host}/")
                }
                conn.connectTimeout = 12000
                conn.readTimeout = 12000

                val status = conn.responseCode
                if (status == HttpURLConnection.HTTP_MOVED_TEMP ||
                    status == HttpURLConnection.HTTP_MOVED_PERM ||
                    status == HttpURLConnection.HTTP_SEE_OTHER ||
                    status == 307 || status == 308
                ) {
                    val loc = conn.getHeaderField("Location")
                    if (!loc.isNullOrEmpty()) {
                        currentUrl = if (loc.startsWith("http://") || loc.startsWith("https://")) {
                            loc
                        } else {
                            URL(url, loc).toString()
                        }
                        redirects++
                        continue
                    }
                }

                if (status == HttpURLConnection.HTTP_OK) {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    val opts = BitmapFactory.Options().apply {
                        inScaled = false
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    if (decoded != null) {
                        return@withContext decoded
                    }
                }
                return@withContext null
            } catch (e: Exception) {
                e.printStackTrace()
                return@withContext null
            }
        }
        null
    }
}
