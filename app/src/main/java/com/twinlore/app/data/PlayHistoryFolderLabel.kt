package com.twinlore.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile

internal fun playHistoryFolderLabel(context: Context, root: String): String {
    val uri = Uri.parse(root)
    if (uri.scheme == "file") return formatPlayHistoryStoragePath(uri.path.orEmpty())
    if (uri.authority == "com.android.externalstorage.documents") {
        val id = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        if (id != null && ':' in id) {
            val volume = id.substringBefore(':')
            val name = if (volume.equals("primary", ignoreCase = true)) "Internal storage" else "SD card ($volume)"
            return joinFolder(name, id.substringAfter(':'))
        }
    }
    return runCatching { DocumentFile.fromTreeUri(context, uri)?.name }.getOrNull()
        ?.takeIf { it.isNotBlank() } ?: "Selected folder"
}

internal fun formatPlayHistoryStoragePath(path: String): String {
    val normalized = path.trimEnd('/')
    val primary = listOf("/sdcard", "/storage/self/primary", "/mnt/sdcard").firstOrNull {
        normalized == it || normalized.startsWith("$it/")
    }
    if (primary != null) return joinFolder("Internal storage", normalized.removePrefix(primary))
    if (normalized.startsWith("/storage/emulated/")) {
        val relative = normalized.removePrefix("/storage/emulated/").substringAfter('/', "")
        return joinFolder("Internal storage", relative)
    }
    if (normalized.startsWith("/storage/")) {
        val relative = normalized.removePrefix("/storage/")
        return joinFolder("SD card (${relative.substringBefore('/')})", relative.substringAfter('/', ""))
    }
    return normalized.ifEmpty { "Selected folder" }
}

private fun joinFolder(volume: String, relative: String): String =
    relative.trim('/').takeIf { it.isNotEmpty() }?.let { "$volume/$it" } ?: volume
