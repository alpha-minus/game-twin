package com.twinlore.app.ui.screens

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

internal class TutorialStore(
    private val directory: File,
    private val bundled: () -> String,
    private val base: String = "https://raw.githubusercontent.com/alpha-minus/game-twin/",
) {
    companion object {
        private val lock = Mutex()
        private val client = OkHttpClient.Builder().followRedirects(false)
            .readTimeout(15, TimeUnit.SECONDS).build()
    }

    private data class Clip(val path: String, val size: Long, val hash: String, val edition: String)

    private fun parse(json: String, name: String): Clip {
        val item = JSONObject(json).getJSONObject(name)
        val path = item.getString("path")
        val size = item.getLong("bytes")
        val hash = item.getString("sha256")
        require(path.matches(Regex("[a-f0-9]{40}/(app/src/main/res/raw|tutorials/v1)/$name\\.mp4")))
        require(size in 1..32_000_000L && hash.matches(Regex("[a-f0-9]{64}")))
        val chapters = item.optString("chapters")
        require(chapters.isEmpty() || chapters.matches(Regex("[a-f0-9]{64}")))
        val series = item.optString("series")
        require(series.matches(Regex("[a-z0-9-]{0,32}")))
        return Clip(path, size, hash, chapters.ifEmpty { series })
    }

    // Cancel the socket as soon as the dialog leaves composition.
    private suspend fun <T> fetch(path: String, seconds: Long, read: (java.io.InputStream) -> T): T =
        coroutineScope {
            val call = client.newCall(Request.Builder().url(base + path).build())
            call.timeout().timeout(seconds, TimeUnit.SECONDS)
            val result = async(Dispatchers.IO) {
                call.execute().use {
                    if (!it.isSuccessful) throw IOException("HTTP " + it.code)
                    read(it.body!!.byteStream())
                }
            }
            try { result.await() } finally { call.cancel() }
        }

    suspend fun load(name: String, progress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        lock.withLock {
            require(name.matches(Regex("[a-z_]+")))
            directory.mkdirs()
            // Keep the preview series and tour timeline consistent with the bundled index.
            val fallback = parse(bundled(), name)
            val prefix = if (fallback.edition.isEmpty()) name else "$name-${fallback.edition}"
            val old = directory.listFiles().orEmpty().filter {
                it.name.startsWith("$prefix-") && it.extension == "mp4"
            }.sortedByDescending { it.lastModified() }.firstOrNull {
                it.inputStream().use { stream ->
                    val digest = MessageDigest.getInstance("SHA-256")
                    val buffer = ByteArray(65536)
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                    it.name == "$prefix-${digest.hex()}.mp4"
                }
            }
            val remote = try {
                fetch("main/app/src/main/assets/tutorials-v1.json", 3) {
                    val bytes = it.readNBytes(65537)
                    require(bytes.size <= 65536)
                    parse(bytes.decodeToString(), name).takeIf { it.edition == fallback.edition }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) { null }
            if (remote == null && old != null) return@withLock old

            for (clip in listOfNotNull(remote, fallback).distinct()) {
                val target = File(directory, "$prefix-${clip.hash}.mp4")
                if (old == target) return@withLock old
                val temp = File(directory, "$name.part")
                try {
                    progress(0)
                    fetch(clip.path, 120) { input ->
                        val digest = MessageDigest.getInstance("SHA-256")
                        var total = 0L
                        temp.outputStream().use { output ->
                            val buffer = ByteArray(65536)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                if (total > clip.size) throw IOException("Oversized clip")
                                digest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                                progress((100 * total / clip.size).toInt())
                            }
                        }
                        if (total != clip.size || digest.hex() != clip.hash) throw IOException("Invalid clip")
                    }
                    ensureActive()
                    if (!temp.renameTo(target)) throw IOException("Cannot save clip")
                    directory.listFiles().orEmpty().filter {
                        it != target && it.name.startsWith("$name-") && it.extension == "mp4"
                    }.forEach { it.delete() }
                    return@withLock target
                } catch (_: IOException) {
                    ensureActive()
                    if (old != null) return@withLock old
                } finally { temp.delete() }
            }
            throw IOException("Tutorial unavailable")
        }
    }

    private fun MessageDigest.hex() = digest().joinToString("") { "%02x".format(it) }
}
