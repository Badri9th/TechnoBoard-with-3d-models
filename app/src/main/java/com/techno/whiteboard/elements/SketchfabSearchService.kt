package com.techno.whiteboard.elements

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class SketchfabModelItem(
    val uid: String,
    val name: String,
    val thumbUrl: String,
    val author: String = "Sketchfab",
    val isLocal: Boolean = false,
    val localModelId: String = ""
)

object SketchfabSearchService {

    suspend fun searchModels(query: String): List<SketchfabModelItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<SketchfabModelItem>()
        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val endpoint = "https://api.sketchfab.com/v3/search?type=models&q=$encodedQuery"

            val url = URL(endpoint)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 11; Mobile)")
            connection.connectTimeout = 8000
            connection.readTimeout = 8000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val jsonStr = connection.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(jsonStr)
                val resultsArray = root.optJSONArray("results")
                if (resultsArray != null) {
                    for (i in 0 until resultsArray.length()) {
                        val itemObj = resultsArray.getJSONObject(i)
                        val uid = itemObj.optString("uid")
                        val name = itemObj.optString("name")
                        val userObj = itemObj.optJSONObject("user")
                        val author = userObj?.optString("username") ?: "Sketchfab"

                        var thumbUrl = ""
                        val thumbnailsObj = itemObj.optJSONObject("thumbnails")
                        val imagesArr = thumbnailsObj?.optJSONArray("images")
                        if (imagesArr != null && imagesArr.length() > 0) {
                            // Pick medium resolution thumbnail
                            val bestIdx = (imagesArr.length() - 2).coerceAtLeast(0)
                            thumbUrl = imagesArr.getJSONObject(bestIdx).optString("url")
                        }

                        if (uid.isNotEmpty() && name.isNotEmpty()) {
                            results.add(SketchfabModelItem(uid, name, thumbUrl, author))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext results
    }

    suspend fun downloadThumbnail(imageUrl: String): Bitmap? = withContext(Dispatchers.IO) {
        if (imageUrl.isEmpty()) return@withContext null
        try {
            val url = URL(imageUrl)
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 11; Mobile)")
            conn.connectTimeout = 8000
            conn.readTimeout = 8000

            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                conn.inputStream.use { input ->
                    BitmapFactory.decodeStream(input)
                }
            } else null
        } catch (e: Exception) {
            null
        }
    }

    fun getBuiltIn3DModels(): List<SketchfabModelItem> {
        val builtIn = ElementsManager.getBuiltIn3DModels()
        return builtIn.map { item ->
            SketchfabModelItem(
                uid = item.id,
                name = item.name,
                thumbUrl = "",
                author = "Offline Built-in",
                isLocal = true,
                localModelId = item.model3DId ?: "cube"
            )
        }
    }
}
