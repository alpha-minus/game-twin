package com.twinlore.app.ui.screens

import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import okhttp3.mockwebserver.SocketPolicy
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TutorialStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private fun manifest(data: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(data.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val path = "a".repeat(40) + "/tutorials/v1/preview_ai.mp4"
        return """{"preview_ai":{"path":"$path","bytes":${data.length},"sha256":"$hash"}}"""
    }

    @Test fun downloadRefreshAndOfflineFallback() = runBlocking {
        val server = MockWebServer()
        val store = TutorialStore(folder.root, { manifest("one") }, server.url("/").toString())
        fun reply(body: String) = server.enqueue(MockResponse().setBody(body))
        server.enqueue(MockResponse().setResponseCode(404))
        reply("one")
        val progress = mutableListOf<Int>()
        val first = store.load("preview_ai") { progress.add(it) }
        assertEquals("one", first.readText())
        assertEquals(100, progress.last())
        reply(manifest("one"))
        assertEquals(first, store.load("preview_ai") {})
        assertEquals(3, server.requestCount)
        reply(manifest("two"))
        reply("bad")
        assertEquals(first, store.load("preview_ai") {})
        reply(manifest("two"))
        reply("two")
        assertEquals("two", store.load("preview_ai") {}.readText())
        assertFalse(first.exists())
        server.shutdown()
        assertEquals("two", store.load("preview_ai") {}.readText())
    }

    @Test fun previewIgnoresThePreviousGameSeries() = runBlocking {
        MockWebServer().use { server ->
            val current = manifest("metro").replace("{\"path", "{\"series\":\"metro-droid\",\"path")
            val store = TutorialStore(folder.root, { current }, server.url("/").toString())
            server.enqueue(MockResponse().setBody(manifest("previous")))
            server.enqueue(MockResponse().setBody("metro"))
            assertEquals("metro", store.load("preview_ai") {}.readText())
            server.enqueue(MockResponse().setResponseCode(404))
            assertEquals("metro", store.load("preview_ai") {}.readText())
        }
    }

    @Test fun tourRejectsAnOlderTimelineInCacheAndOnline() = runBlocking {
        MockWebServer().use { server ->
            fun tour(data: String) = manifest(data).replace("preview_ai", "tour_essentials")
            val current = tour("new").replace("{\"path", "{\"chapters\":\"${"b".repeat(64)}\",\"path")
            val store = TutorialStore(folder.root, { current }, server.url("/").toString())
            val oldHash = MessageDigest.getInstance("SHA-256").digest("old".toByteArray())
                .joinToString("") { "%02x".format(it) }
            val old = folder.newFile("tour_essentials-$oldHash.mp4").apply { writeText("old") }
            server.enqueue(MockResponse().setBody(tour("old")))
            server.enqueue(MockResponse().setBody("new"))
            val file = store.load("tour_essentials") {}
            assertEquals("new", file.readText())
            assertFalse(old.exists())
            server.enqueue(MockResponse().setResponseCode(404))
            assertEquals(file, store.load("tour_essentials") {})
        }
    }

    @Test fun incompleteOrInvalidFirstDownloadIsNeverCached() = runBlocking {
        MockWebServer().use { server ->
            val store = TutorialStore(folder.root, { manifest("one") }, server.url("/").toString())
            for (bad in listOf("on", "bad", "oversize")) {
                server.enqueue(MockResponse().setBody("malformed"))
                server.enqueue(MockResponse().setBody(bad))
                try {
                    store.load("preview_ai") {}
                    fail("Accepted invalid clip")
                } catch (_: IOException) {
                    assertTrue(folder.root.listFiles()!!.isEmpty())
                }
            }
        }
    }

    @Test fun dismissCancelsStalledVideo() = runBlocking {
        MockWebServer().use { server ->
            val store = TutorialStore(folder.root, { manifest("one") }, server.url("/").toString())
            server.enqueue(MockResponse().setBody(manifest("one")))
            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
            withTimeout(5000) {
                val job = launch { store.load("preview_ai") {} }
                while (server.requestCount < 2) yield()
                job.cancelAndJoin()
                assertTrue(folder.root.listFiles()!!.isEmpty())
            }
        }
    }
}
