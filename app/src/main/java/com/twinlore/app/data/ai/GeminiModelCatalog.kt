package com.twinlore.app.data.ai

import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.ByteString.Companion.encodeUtf8
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Shared by both pickers. Only retain a successful, complete listing in memory. */
@Singleton
class GeminiModelCatalog internal constructor(
    private val endpoint: HttpUrl,
    private val now: () -> Long = System::nanoTime,
) {
    @Inject constructor() : this("https://generativelanguage.googleapis.com/v1beta/models".toHttpUrl())

    private val http = OkHttpClient.Builder()
        .followRedirects(false)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()
    private val mutex = Mutex()
    private var cached: Listing? = null

    private class Listing(val keyHash: String, val timestamp: Long, val models: List<String>)

    suspend fun models(apiKey: String?): List<String> = mutex.withLock {
        if (apiKey.isNullOrBlank()) {
            cached = null
            return FALLBACK
        }
        val hash = apiKey.encodeUtf8().sha256().hex()
        val previous = cached?.takeIf { it.keyHash == hash }
        if (previous != null && now() - previous.timestamp < TimeUnit.DAYS.toNanos(1)) {
            return previous.models
        }
        val models = try {
            fetch(apiKey)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        if (models.isEmpty()) return previous?.models ?: FALLBACK
        cached = Listing(hash, now(), models)
        models
    }

    private suspend fun fetch(key: String) = withContext(Dispatchers.IO) {
        val ids = linkedSetOf<String>()
        val tokens = mutableSetOf<String>()
        var token: String? = null
        do {
            ensureActive()
            val url = endpoint.newBuilder().addQueryParameter("pageSize", "1000")
            token?.let { url.addQueryParameter("pageToken", it) }
            val request = Request.Builder().url(url.build()).header("x-goog-api-key", key).build()
            val page = http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Model listing failed")
                JsonParser.parseString(response.body!!.string()).asJsonObject
            }
            for (entry in page.getAsJsonArray("models")) {
                val model = entry.asJsonObject
                val name = model.get("name")?.asString ?: continue
                val methods = model.getAsJsonArray("supportedGenerationMethods") ?: continue
                if (!name.startsWith("models/") || methods.none { it.asString == "generateContent" }) continue
                val id = name.removePrefix("models/")
                // Some specialized endpoints also advertise generateContent but cannot reply in chat.
                if (MODEL_ID.matches(id) && !SPECIALIZED.containsMatchIn(id)) ids.add(id)
            }
            token = page.get("nextPageToken")?.asString?.takeIf { it.isNotBlank() }
            if (token != null && !tokens.add(token)) throw IOException("Repeated page token")
        } while (token != null)
        ids.sortedByDescending { it == "gemini-flash-latest" }
    }

    companion object {
        private val MODEL_ID = Regex("gemini-[a-zA-Z0-9._-]+")
        private val SPECIALIZED = Regex("-(image|tts|audio|live|embedding|robotics|computer-use)(-|$)")
        val FALLBACK = listOf(
            "gemini-flash-latest",
            "gemini-3.7-flash",
            "gemini-3.5-flash",
            "gemini-3.5-flash-lite",
            "gemini-2.5-pro",
        )
    }
}
