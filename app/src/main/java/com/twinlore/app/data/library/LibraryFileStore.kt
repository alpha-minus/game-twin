package com.twinlore.app.data.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class LibraryFileSaveOutcome(val fileUri: Uri, val sizeBytes: Long)

/**
 * Single-file persistence for the library snapshot. Writes to
 * `library.<shortDeviceId>.gametwin` so two devices sharing a synced folder
 * never overwrite each other's snapshot. Atomic `.partial` -> rename. The
 * caller (auto-save observer or explicit Save button) is expected to:
 *   1. Update the library_meta row in Room.
 *   2. PRAGMA wal_checkpoint(TRUNCATE) so the DB file is self-contained.
 *   3. Pass the DB file to [save] with the device UUID.
 *
 * Legacy bare snapshots may be user backups. Never remove them on save.
 */
@Singleton
class LibraryFileStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val folder: LibraryFolderManager
) {

    suspend fun save(sourceDb: File, deviceUuid: String): LibraryFileSaveOutcome? {
        val home = folder.homeFolderUri() ?: return null
        return saveAt(sourceDb, deviceUuid, home)
    }

    internal suspend fun saveAt(sourceDb: File, deviceUuid: String, homeUri: Uri): LibraryFileSaveOutcome? =
        withContext(Dispatchers.IO) {
            val targetName = fileName(deviceUuid)
            if (!safeRelative(targetName)) return@withContext null
            val existing = folder.resolveInTree(homeUri, targetName)
            if (existing != null && !Ownership(context).matches(existing, "snapshot:$deviceUuid") &&
                readSnapshotShortDeviceId(context, existing) != shortDeviceId(deviceUuid)) return@withContext null
            when (homeUri.scheme) {
                "file" -> saveToFileHome(homeUri, sourceDb, targetName)
                "content" -> saveToSafHome(homeUri, sourceDb, targetName)
                else -> null
            }?.also { saved ->
                folder.recordCreated(saved.fileUri, "snapshot:$deviceUuid")
            }
        }

    suspend fun deleteIfPresent(deviceUuid: String): Boolean = withContext(Dispatchers.IO) {
        val homeUri = folder.homeFolderUri() ?: return@withContext false
        val targetName = fileName(deviceUuid)
        val uri = folder.resolveInTree(homeUri, targetName) ?: return@withContext false
        folder.deleteFileUnderHome(uri, "snapshot:$deviceUuid")
    }

    private fun saveToFileHome(homeUri: Uri, sourceDb: File, targetName: String): LibraryFileSaveOutcome? {
        val home = File(homeUri.path ?: return null).apply { mkdirs() }
        val partial = File.createTempFile("snapshot-", PARTIAL_SUFFIX, home)
        val target = File(home, targetName)
        if (target.exists() && !target.isFile) return null
        return runCatching {
            sourceDb.copyTo(partial, overwrite = true)
            try {
                java.nio.file.Files.move(
                    partial.toPath(), target.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: Exception) {
                partial.delete()
                return@runCatching null
            }
            LibraryFileSaveOutcome(Uri.fromFile(target), target.length())
        }.getOrNull()
    }

    private suspend fun saveToSafHome(
        homeUri: Uri, sourceDb: File, targetName: String
    ): LibraryFileSaveOutcome? {
        val root = exactTree(context, homeUri) ?: return null
        val previous = root.findFile(targetName)
        if (previous != null && !previous.isFile) return null
        val resolver = context.contentResolver
        val nonce = java.util.UUID.randomUUID()
        val partial = root.createFile("application/octet-stream", "$nonce.partial") ?: return null
        resolver.openOutputStream(partial.uri)?.use { out ->
            sourceDb.inputStream().use { it.copyTo(out) }
        } ?: return null
        if (resolver.openInputStream(partial.uri)?.sha256() != sourceDb.inputStream().sha256()) return null
        val backup = previous?.let {
            DocumentsContract.renameDocument(resolver, it.uri, "$nonce.previous") ?: return null
        }
        val renamed = runCatching {
            DocumentsContract.renameDocument(resolver, partial.uri, targetName)
        }.getOrNull()
        if (renamed == null || root.findFile(targetName)?.uri != renamed ||
            resolver.openInputStream(renamed)?.sha256() != sourceDb.inputStream().sha256()) {
            if (backup != null) runCatching { DocumentsContract.renameDocument(resolver, backup, targetName) }
            return null
        }
        if (backup != null) runCatching {
            if (DocumentFile.fromSingleUri(context, backup)?.isFile == true)
                DocumentsContract.deleteDocument(resolver, backup)
        }
        return LibraryFileSaveOutcome(renamed, sourceDb.length())
    }

    companion object {
        const val BARE_FILE_NAME = "library.gametwin"
        private const val PARTIAL_SUFFIX = ".partial"
        private val PER_DEVICE_REGEX = Regex("^library\\.[0-9a-f]{8}\\.gametwin$")

        fun shortDeviceId(deviceUuid: String): String {
            val trimmed = deviceUuid.trim()
            if (trimmed.isEmpty()) return ""
            return trimmed.replace("-", "").lowercase().take(8)
        }

        fun fileName(deviceUuid: String): String {
            val short = shortDeviceId(deviceUuid)
            return if (short.isEmpty()) BARE_FILE_NAME else "library.$short.gametwin"
        }

        fun isPerDeviceSnapshotName(name: String): Boolean = PER_DEVICE_REGEX.matches(name)
    }
}
