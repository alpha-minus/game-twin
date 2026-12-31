package com.twinlore.app.data.ai

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class GeminiModelCatalogTest {
    private val server = MockWebServer()
    private var now = 0L
    private val catalog = GeminiModelCatalog(server.url("/v1beta/models")) { now }

    @After fun close() = server.shutdown()

    private fun page(vararg ids: String, next: String = "") {
        val models = ids.joinToString { id ->
            """{"name":"models/$id","supportedGenerationMethods":["generateContent"]}"""
        }
        server.enqueue(MockResponse().setBody(
            """{"models":[$models,{"name":"models/gemini-other","supportedGenerationMethods":["embedContent"]}],
                "nextPageToken":"$next"}""",
        ))
    }

    @Test fun discoversChatModelsAcrossPagesAndCachesByKey() = runBlocking {
        page("gemini-9-flash", "gemini-9-tts", "gemini-9-image-preview", "gemma-4", next = "a+b")
        page("gemini-flash-latest", "gemini-9-flash", "gemini-9-native-audio", "gemini-bad/path")
        val expected = listOf("gemini-flash-latest", "gemini-9-flash")
        assertEquals(expected, catalog.models("secret"))
        assertEquals(expected, catalog.models("secret"))
        assertEquals(2, server.requestCount)
        val first = server.takeRequest()
        assertEquals("/v1beta/models?pageSize=1000", first.path)
        assertEquals("secret", first.getHeader("x-goog-api-key"))
        assertEquals("a+b", server.takeRequest().requestUrl!!.queryParameter("pageToken"))
        server.enqueue(MockResponse().setResponseCode(403))
        assertEquals(GeminiModelCatalog.FALLBACK, catalog.models("different"))
    }

    @Test fun failedRefreshKeepsPreviousCompleteListAndRetries() = runBlocking {
        page("gemini-original")
        val original = catalog.models("key")
        now += TimeUnit.DAYS.toNanos(1)
        page("gemini-partial", next = "more")
        server.enqueue(MockResponse().setResponseCode(500))
        assertEquals(original, catalog.models("key"))
        page("gemini-new")
        assertEquals(listOf("gemini-new"), catalog.models("key"))
    }

    @Test fun blankKeySkipsNetworkAndInvalidResponsesUseFallback() = runBlocking {
        assertEquals(GeminiModelCatalog.FALLBACK, catalog.models(" "))
        assertEquals(0, server.requestCount)
        page("gemini-live-preview")
        server.enqueue(MockResponse().setBody("malformed"))
        repeat(2) { assertEquals(GeminiModelCatalog.FALLBACK, catalog.models("key")) }
        assertEquals(2, server.requestCount)
    }
}
