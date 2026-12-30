package com.twinlore.app.data.catalog

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.twinlore.app.data.GameNameSuggestionProvider
import com.twinlore.app.data.GuideSeriesCatalog
import com.twinlore.app.data.codewheel.CodeWheelCatalog
import com.twinlore.app.data.gamefaqs.GameFaqsCatalog
import com.twinlore.app.data.steam.SteamGuideCatalog
import com.twinlore.app.data.strategywiki.StrategyWikiCatalog
import com.twinlore.app.data.vgmaps.VgmapsCatalog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Keeps the last valid GitHub copy of each catalog, with APK assets available offline. */
@Singleton
class GameTwinCatalogs @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: OkHttpClient,
) {
    internal val gameNames = Catalog(GameNameSuggestionProvider.CSV_ASSET_PATH, GameNameSuggestionProvider.Companion::parse)
    internal val gameFaqs = Catalog(GameFaqsCatalog.ASSET_PATH, GameFaqsCatalog.Companion::parse)
    internal val steam = Catalog(SteamGuideCatalog.ASSET_PATH, SteamGuideCatalog.Companion::parse) { remote, bundled ->
        val remoteTitles = remote.mapTo(hashSetOf()) { it.title.lowercase() }
        remote + bundled.filter { it.exactTitleOnly && it.title.lowercase() !in remoteTitles }
    }
    internal val strategyWiki = Catalog(StrategyWikiCatalog.ASSET_PATH, StrategyWikiCatalog.Companion::parse)
    internal val vgMaps = Catalog(VgmapsCatalog.ASSET_PATH, VgmapsCatalog.Companion::parse)
    internal val codeWheels = Catalog(CodeWheelCatalog.ASSET_PATH, CodeWheelCatalog.Companion::parse)
    internal val guideSeries = Catalog(GuideSeriesCatalog.ASSET_PATH, GuideSeriesCatalog.Companion::parse) { remote, bundled ->
        remote.zip(bundled) { downloaded, local -> downloaded.ifEmpty { local } }
    }
    private val catalogs = listOf(gameNames, gameFaqs, steam, strategyWiki, vgMaps, codeWheels, guideSeries)

    private val _revision = MutableStateFlow(0)
    val revision = _revision.asStateFlow()

    private val refreshLock = Mutex()
    private var lastAttempt: Long? = null

    suspend fun refreshIfDue() = withContext(Dispatchers.IO) {
        refreshLock.withLock {
            val now = SystemClock.elapsedRealtime()
            if (lastAttempt?.let { now - it < RETRY_INTERVAL_MS } == true) return@withLock
            lastAttempt = now
            val changed = coroutineScope {
                catalogs.map { catalog ->
                    async {
                        try {
                            catalog.refreshIfStale()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Could not refresh ${catalog.assetPath}", e)
                            false
                        }
                    }
                }.awaitAll().any { it }
            }
            if (changed) _revision.value += 1
        }
    }

    internal inner class Catalog<T : Collection<*>>(
        val assetPath: String,
        private val parse: (String) -> T,
        private val withBundled: ((remote: T, bundled: T) -> T)? = null,
    ) {
        private val cacheFile: File
            get() = File(context.filesDir, "game-twin-catalogs/$assetPath")
        private val lock = Any()
        private var value: T? = null

        private val bundled by lazy {
            parse(context.assets.open(assetPath).bufferedReader().use { it.readText() })
        }

        fun get(): T = synchronized(lock) {
            value ?: (readCache() ?: bundled).also { value = it }
        }

        private fun readCache(): T? {
            val file = cacheFile
            if (!file.isFile) return null
            return runCatching { parseNonEmpty(file.readText()) }
                .onFailure { Log.w(TAG, "Could not read cached $assetPath", it) }
                .getOrNull()
        }

        private fun parseNonEmpty(body: String): T {
            val remote = parse(body)
            require(remote.isNotEmpty()) { "Empty $assetPath" }
            return withBundled?.invoke(remote, bundled) ?: remote
        }

        fun refreshIfStale(): Boolean {
            val file = cacheFile
            val age = System.currentTimeMillis() - file.lastModified()
            if (file.isFile && age in 0 until REFRESH_INTERVAL_MS) return false
            val request = Request.Builder().url("$BASE_URL/$assetPath")
                .header("Cache-Control", "no-cache")
                .build()
            val body = httpClient.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "GitHub returned HTTP ${response.code}" }
                val source = checkNotNull(response.body).source()
                check(!source.request(MAX_CATALOG_BYTES + 1)) { "Catalog exceeds size limit" }
                source.readUtf8()
            }
            val updated = parseNonEmpty(body)
            writeCatalogAtomically(file, body)
            return synchronized(lock) {
                val changed = value != updated
                value = updated
                changed
            }
        }
    }

    private companion object {
        const val TAG = "GameTwinCatalogs"
        const val BASE_URL = "https://raw.githubusercontent.com/alpha-minus/game-twin/main/app/src/main/assets"
        const val MAX_CATALOG_BYTES = 8L * 1024 * 1024
        val REFRESH_INTERVAL_MS = TimeUnit.DAYS.toMillis(1)
        val RETRY_INTERVAL_MS = TimeUnit.MINUTES.toMillis(15)
    }
}

internal fun writeCatalogAtomically(destination: File, body: String) {
    val directory = checkNotNull(destination.parentFile)
    directory.mkdirs()
    val staged = File.createTempFile(destination.name, ".tmp", directory)
    try {
        staged.writeText(body)
        Files.move(staged.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } finally {
        staged.delete()
    }
}
