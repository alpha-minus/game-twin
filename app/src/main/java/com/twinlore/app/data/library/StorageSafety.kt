package com.twinlore.app.data.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

// A picked parent retains the grant. Our home can be a document BELOW that root.
internal fun documentId(uri: Uri): String =
    if (uri.pathSegments.getOrNull(2) == "document") DocumentsContract.getDocumentId(uri)
    else DocumentsContract.getTreeDocumentId(uri)

/** AndroidX can return the grant parent if Android cannot identify the provider.
 * Never read or write a library at that broader root. Resolve the child by id.
 */
internal fun exactTree(context: Context, uri: Uri): DocumentFile? {
    val tree = DocumentFile.fromTreeUri(context, uri) ?: return null
    val wanted = documentId(uri)
    val root = documentId(tree.uri)
    if (root == wanted) return tree
    if (!wanted.startsWith("$root/")) return tree.listFiles().singleOrNull { documentId(it.uri) == wanted }
    val suffix = wanted.removePrefix("$root/")
    if (!safeRelative(suffix)) return null
    var child = tree
    for (segment in suffix.split('/')) child = child.findFile(segment) ?: return null
    return child.takeIf { documentId(it.uri) == wanted }
}

internal fun safeRelative(path: String): Boolean =
    path.split('/').all { it.isNotBlank() && it != "." && it != ".." && '\\' !in it && '\u0000' !in it }

internal fun InputStream.sha256(): String = use { input ->
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(65536)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        digest.update(buffer, 0, n)
    }
    java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(digest.digest())
}

/** A synced database is never proof of ownership. Only successful local writes issue receipts. */
internal class Ownership(private val context: Context) {
    private val receipts = File(context.noBackupFilesDir, "local-file-receipts-v1")

    private fun fingerprint(uri: Uri): String? {
        val identity = try { identityOf(uri) } catch (_: android.system.ErrnoException) { null } ?: return null
        val hash = context.contentResolver.openInputStream(uri)?.sha256() ?: return null
        return "$identity:$hash"
    }

    private fun identityOf(uri: Uri): String? {
        return when (uri.scheme) {
            "file" -> {
                val file = File(uri.path ?: return null)
                if (!file.isFile || file.canonicalFile != file.absoluteFile) return null
                val attrs = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java,
                    LinkOption.NOFOLLOW_LINKS)
                if (!attrs.isRegularFile) return null
                val key = attrs.fileKey() ?: return null
                "$key:${attrs.creationTime()}:${attrs.lastModifiedTime()}"
            }
            "content" -> {
                val doc = DocumentFile.fromSingleUri(context, uri) ?: return null
                if (!doc.isFile) return null
                // Document ids may be recycled paths. Require a real backing file too.
                context.contentResolver.openFileDescriptor(uri, "r")?.use { descriptor ->
                    val stat = android.system.Os.fstat(descriptor.fileDescriptor)
                    if (!android.system.OsConstants.S_ISREG(stat.st_mode) || stat.st_ino == 0L) return null
                    "${stat.st_dev}:${stat.st_ino}:${stat.st_ctime}:${doc.lastModified()}"
                } ?: return null
            }
            else -> return null
        }
    }

    private fun receipt(uri: Uri) = File(receipts, uri.toString().byteInputStream().sha256())

    fun record(uri: Uri, id: String) {
        val proof = fingerprint(uri) ?: return
        receipts.mkdirs()
        receipt(uri).writeText("$id:$proof")
    }

    fun matches(uri: Uri, id: String): Boolean {
        val saved = receipt(uri).takeIf { it.isFile }?.readText() ?: return false
        return saved == "$id:${fingerprint(uri) ?: return false}"
    }

    fun forget(uri: Uri) = receipt(uri).delete()
}
