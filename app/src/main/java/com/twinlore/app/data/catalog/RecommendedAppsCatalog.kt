package com.twinlore.app.data.catalog

import android.content.Context
import android.util.Log
import com.twinlore.app.domain.Category
import com.twinlore.app.domain.DeviceType
import com.twinlore.app.domain.RecommendedApp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Loads RJNY’s latest pack, with cached and bundled catalogs available offline. */
@Singleton
class RecommendedAppsCatalog @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: OkHttpClient,
) {
    private val refreshLock = Mutex()
    private val _isCombinedPack = MutableStateFlow(false)
    val isCombinedPack = _isCombinedPack.asStateFlow()

    suspend fun load(type: DeviceType): List<RecommendedApp> = withContext(Dispatchers.IO) {
        val cachedPack = readCatalog("cached release") {
            val file = releaseCacheFile
            if (!file.isFile) return@readCatalog null
            val pack = JSONObject(file.readText())
            val combined = !pack.has("dual")
            val key = if (type == DeviceType.DualScreen && !combined) "dual" else "standard"
            parseNonEmpty(pack.getJSONObject(key).toString()) to combined
        }
        if (cachedPack != null) {
            _isCombinedPack.value = cachedPack.second
            return@withContext cachedPack.first
        }

        _isCombinedPack.value = false
        readCatalog("legacy cache for $type") {
            val file = File(context.filesDir, type.assetFile)
            if (file.isFile) parseNonEmpty(file.readText()) else null
        } ?: readCatalog("bundled asset for $type") {
            parseNonEmpty(context.assets.open(type.assetFile).bufferedReader().use { it.readText() })
        }.orEmpty()
    }

    sealed class RefreshResult {
        data class Success(val tag: String, val standardCount: Int, val dualCount: Int) : RefreshResult()
        data class Failure(val message: String) : RefreshResult()
    }

    suspend fun refresh(): RefreshResult = withContext(Dispatchers.IO) {
        refreshLock.withLock {
            try {
                val release = JSONObject(httpGet(LATEST_RELEASE_API_URL))
                val tag = release.optString("tag_name", "?")
                val assets = release.getJSONArray("assets")
                val jsonAssets = (0 until assets.length()).mapNotNull { index ->
                    val asset = assets.getJSONObject(index)
                    val name = asset.optString("name")
                    val url = asset.optString("browser_download_url")
                    if (name.endsWith(".json", ignoreCase = true) && url.isNotBlank()) name to url else null
                }
                val dual = jsonAssets.singleOrNull { (name, _) -> name.contains("dual-screen", ignoreCase = true) }
                val standard = jsonAssets.singleOrNull { it != dual }
                    ?: return@withLock failure("Release $tag has no usable app catalog.")
                val standardBody = httpGet(standard.second)
                val dualBody = dual?.let { httpGet(it.second) }
                val standardCount = parseNonEmpty(standardBody).size
                val dualCount = dualBody?.let { parseNonEmpty(it).size } ?: standardCount

                val pack = JSONObject().put("standard", JSONObject(standardBody))
                if (dualBody != null) pack.put("dual", JSONObject(dualBody))
                writeCatalogAtomically(releaseCacheFile, pack.toString())
                RefreshResult.Success(tag, standardCount, dualCount)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not refresh recommended apps", e)
                failure(e.message ?: "Unknown error")
            }
        }
    }

    private val releaseCacheFile: File
        get() = File(context.filesDir, "catalog/release.json")

    private fun <T> readCatalog(description: String, read: () -> T?): T? =
        runCatching(read).onFailure { Log.w(TAG, "Could not read $description", it) }.getOrNull()

    private fun parseNonEmpty(json: String): List<RecommendedApp> =
        parse(json).also { require(it.isNotEmpty()) { "App catalog has no valid entries." } }

    private fun httpGet(url: String): String {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        return httpClient.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "GitHub returned HTTP ${response.code}." }
            checkNotNull(response.body) { "GitHub returned an empty response." }.string()
        }
    }

    private fun failure(message: String): RefreshResult.Failure {
        Log.w(TAG, "Refresh failure: $message")
        return RefreshResult.Failure(message)
    }

    /**
     * Parses the upstream JSON document. The upstream shape is
     * `{ "apps": [ { id, url, name, author, categories, additionalSettings, ... } ] }`.
     * `additionalSettings` is a stringified inner JSON containing the `about`
     * text we surface as the row's second line.
     */
    internal fun parse(jsonBody: String): List<RecommendedApp> {
        val root = JSONObject(jsonBody)
        val arr = root.optJSONArray("apps") ?: return emptyList()
        val out = ArrayList<RecommendedApp>(arr.length())
        for (i in 0 until arr.length()) {
            val entry = arr.getJSONObject(i)
            val id = entry.optString("id")
            if (id.isBlank()) continue
            val name = entry.optString("name", id)
            val author = entry.optString("author")
            val sourceUrl = entry.optString("url")
            val category = mapCategory(entry.optJSONArray("categories"))
                ?: Category.Utility
            val about = runCatching {
                JSONObject(entry.optString("additionalSettings", "{}")).optString("about")
            }.getOrDefault("")
            out.add(
                RecommendedApp(
                    id = id,
                    name = name,
                    author = author,
                    category = category,
                    sourceUrl = sourceUrl,
                    about = about,
                    entryJson = entry.toString()
                )
            )
        }
        return out
    }

    private fun mapCategory(arr: org.json.JSONArray?): Category? {
        if (arr == null) return null
        for (i in 0 until arr.length()) {
            when (arr.optString(i)) {
                "Emulator", "PC Emulation" -> return Category.Emulator
                "Frontend" -> return Category.Frontend
                "Streaming" -> return Category.Streaming
                "Track Only" -> return Category.TrackOnly
                "Utilities" -> return Category.Utility
            }
        }
        return null
    }

    companion object {
        private const val TAG = "RecommendedAppsCatalog"
        private const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/RJNY/Obtainium-Emulation-Pack/releases/latest"
        private const val USER_AGENT = "game-twin-recommended-apps-catalog/1"
    }
}
