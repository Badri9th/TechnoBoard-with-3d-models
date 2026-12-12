package com.techno.whiteboard.elements

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class OnlineExcalidrawPack(
    val id: String,
    val name: String,
    val description: String,
    val authors: String,
    val source: String,
    val previewUrl: String,
    val fileNameBase: String
)

/**
 * Searches and downloads official community Excalidraw libraries from
 * https://libraries.excalidraw.com/libraries.json and imports them directly
 * into [ElementsManager] without manual browser download or file picking.
 */
object ExcalidrawRegistryService {

    private const val REGISTRY_URL = "https://libraries.excalidraw.com/libraries.json"
    private const val LIBRARIES_BASE_URL = "https://libraries.excalidraw.com/libraries/"

    @Volatile
    private var cachedCatalog: List<OnlineExcalidrawPack>? = null

    internal var testTextFetcher: ((String) -> String?)? = null

    suspend fun fetchCatalog(forceRefresh: Boolean = false): List<OnlineExcalidrawPack> = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cachedCatalog?.let { if (it.isNotEmpty()) return@withContext it }
        }
        val json = fetchText(REGISTRY_URL) ?: return@withContext cachedCatalog ?: emptyList()
        val parsed = parseCatalogJson(json)
        if (parsed.isNotEmpty()) {
            cachedCatalog = parsed
        }
        parsed
    }

    fun parseCatalogJson(jsonStr: String): List<OnlineExcalidrawPack> {
        val list = mutableListOf<OnlineExcalidrawPack>()
        return try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val name = obj.optString("name").trim()
                val description = obj.optString("description").trim()
                val source = obj.optString("source").trim().trimStart('/')
                val preview = obj.optString("preview").trim().trimStart('/')
                if (name.isEmpty() || source.isEmpty()) continue

                val authorsArr = obj.optJSONArray("authors")
                val authorsList = mutableListOf<String>()
                if (authorsArr != null) {
                    for (a in 0 until authorsArr.length()) {
                        val aName = authorsArr.optJSONObject(a)?.optString("name")?.trim().orEmpty()
                        if (aName.isNotEmpty()) authorsList.add(aName)
                    }
                }
                val authorsText = authorsList.joinToString(", ").ifEmpty { "Excalidraw" }
                val previewUrl = if (preview.isNotEmpty()) "$LIBRARIES_BASE_URL$preview" else ""
                val safeName = name.lowercase()
                    .replace(Regex("""[^a-z0-9]+"""), "_")
                    .trim('_')
                    .take(40)
                    .ifEmpty { "excalidraw" }
                val idSuffix = id.take(6).lowercase().replace(Regex("""[^a-z0-9]"""), "")
                val base = if (idSuffix.isNotEmpty()) "${safeName}_$idSuffix" else safeName

                list.add(
                    OnlineExcalidrawPack(
                        id = id.ifEmpty { source },
                        name = name,
                        description = description,
                        authors = authorsText,
                        source = source,
                        previewUrl = previewUrl,
                        fileNameBase = base
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun filterCatalog(catalog: List<OnlineExcalidrawPack>, query: String): List<OnlineExcalidrawPack> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return catalog
        val terms = q.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        return catalog.filter { pack ->
            val haystack = "${pack.name} ${pack.description} ${pack.authors}".lowercase()
            terms.all { haystack.contains(it) }
        }
    }

    fun isPackInstalled(context: Context, pack: OnlineExcalidrawPack): Boolean {
        val dir = File(context.filesDir, "elements_libraries")
        val target = File(dir, "${pack.fileNameBase}.excalidrawlib")
        return target.isFile && target.length() > 0L
    }

    /**
     * Downloads an Excalidraw pack (or loads from local storage if already installed)
     * and returns (categoryName, parsedElementItems) ready for immediate canvas insertion.
     */
    suspend fun downloadAndOpenPack(
        context: Context,
        pack: OnlineExcalidrawPack
    ): Pair<String, List<ElementItem>>? = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "elements_libraries")
        val existingFile = File(dir, "${pack.fileNameBase}.excalidrawlib")
        if (existingFile.isFile && existingFile.length() > 0L) {
            val formattedName = ElementsManager.formatLibraryName(existingFile.nameWithoutExtension)
            val parsed = ExcalidrawLibraryParser.parseLibrary(context, existingFile.readText(), formattedName)
            if (parsed.isNotEmpty()) {
                return@withContext Pair(formattedName, parsed)
            }
        }

        val url = "$LIBRARIES_BASE_URL${pack.source}"
        val json = fetchText(url) ?: return@withContext null
        ElementsManager.importLibraryFromJson(context, pack.fileNameBase, json)
    }

    private fun fetchText(urlStr: String): String? {
        testTextFetcher?.let { return it.invoke(urlStr) }
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "TechnoBoard/1.0 (Android)")
                instanceFollowRedirects = true
                connectTimeout = 10000
                readTimeout = 12000
            }
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (e: Exception) {
            null
        }
    }
}
