package com.twinlore.app.data

import java.io.File
import java.util.zip.ZipFile

/** ZIP entry names are lookup keys only. Never use them as filesystem paths. */
internal object CbzArchive {
    const val MIME = "application/vnd.comicbook+zip"
    private const val MAX_PAGE_BYTES = 64L * 1024 * 1024
    private val extensions = setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "bmp")
    private val numbers = Regex("[0-9]+")

    fun matches(name: String, mime: String?): Boolean =
        name.endsWith(".cbz", true) || when (mime?.substringBefore(';')?.trim()?.lowercase()) {
            MIME, "application/x-cbz" -> true
            else -> false
        }

    fun pages(file: File): List<String> = ZipFile(file).use { zip ->
        require(zip.size() <= 20_000) { "Too many entries in CBZ" }
        zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }
            .filter { name ->
                name.substringAfterLast('.', "").lowercase() in extensions &&
                    name.split('/', '\\').none { it.startsWith('.') || it == "__MACOSX" }
            }
            .sortedBy { path ->
                // Sort unpadded page and chapter numbers without integer overflow.
                numbers.replace(path.lowercase()) {
                    val digits = it.value.trimStart('0')
                    digits.length.toString().padStart(5, '0') + digits
                }
            }.toList().also { require(it.isNotEmpty()) { "No supported images in CBZ" } }
    }

    fun extractPage(file: File, name: String, output: File, checkCancelled: () -> Unit = {}) {
        ZipFile(file).use { zip ->
            val entry = requireNotNull(zip.getEntry(name)) { "Page missing" }
            require(entry.size in 1..MAX_PAGE_BYTES) { "Empty or oversized CBZ page" }
            zip.getInputStream(entry).use { input ->
                output.outputStream().buffered().use { out ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        checkCancelled()
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= entry.size) { "Invalid CBZ page size" }
                        out.write(buffer, 0, count)
                    }
                    require(total == entry.size) { "Incomplete CBZ page" }
                }
            }
        }
    }
}
