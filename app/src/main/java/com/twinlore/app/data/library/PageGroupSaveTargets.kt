package com.twinlore.app.data.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Filesystem helpers for page-group save targets. Mirrors `LibrarySaveHelpers`'
 * file:// vs SAF (content://) branching but targets
 * `<home>/<vaultName>/<groupFolderName>/page-N.mht`.
 *
 * `groupFolderName` is the sanitized group title chosen once at save time
 * (collision-resolved via [resolveUniqueGroupFolderName]) and persisted on
 * `saved_tabs.group_folder_name` so deletes can find the folder later.
 *
 * Legacy groups created before the v31→v32 migration have a null folder
 * name; the [legacyGroupFolder] helpers preserve the `groups/<groupTabId>/`
 * layout so existing data continues to load until the user re-saves.
 */
object PageGroupSaveTargets {
    data class Outcome(val pageFile: String, val homeRelativePath: String, val sizeBytes: Long, val uri: Uri)

    /**
     * Canonicalize `<home>/<segments…>` and return it only when it lands
     * strictly inside [home]. Null means "refuse".
     *
     * Synced folder names are untrusted even when they came from a valid snapshot.
     */
    internal fun resolveDirUnderHome(home: File, vararg segments: String): File? {
        var dir = home
        for (segment in segments) dir = File(dir, segment)
        return try {
            val canonical = dir.canonicalFile
            val homeCanonical = home.canonicalFile
            if (canonical.path.startsWith(homeCanonical.path + File.separator)) canonical else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Compute a folder name unique among existing immediate children of
     * `<home>/<vaultName>/`. Starts from `sanitizeForPath(groupTitle)`,
     * appending `-2`, `-3`, ... until no collision exists.
     */
    suspend fun resolveUniqueGroupFolderName(
        context: Context,
        folder: LibraryFolderManager,
        vaultName: String,
        groupTitle: String
    ): String? = withContext(Dispatchers.IO) {
        val base = LibraryFolderManager.sanitizeForPath(groupTitle).ifBlank { "Page group" }
        val homeUri = folder.homeFolderUri() ?: return@withContext base
        when (homeUri.scheme) {
            "file" -> {
                val vaultDir = File(File(homeUri.path ?: return@withContext base), vaultName)
                if (!vaultDir.exists()) return@withContext base
                pickUnique(base) { candidate -> File(vaultDir, candidate).exists() }
            }
            "content" -> {
                val vaultDocUri = folder.findOrCreateChildDir(homeUri, vaultName) ?: return@withContext base
                val existingNames = listChildDirNames(context, homeUri, vaultDocUri)
                pickUnique(base) { candidate -> candidate in existingNames }
            }
            else -> base
        }
    }

    suspend fun moveIntoGroupFolder(
        context: Context,
        folder: LibraryFolderManager,
        vaultName: String,
        groupFolderName: String,
        pageIndex: Int,
        tempMht: File
    ): Outcome? = withContext(Dispatchers.IO) {
        val homeUri = folder.homeFolderUri() ?: return@withContext null
        when (homeUri.scheme) {
            "file" -> writeFile(homeUri, vaultName, groupFolderName, pageIndex, tempMht)
            "content" -> writeSaf(context, folder, homeUri, vaultName, groupFolderName, pageIndex, tempMht)
            else -> null
        }
    }

    /**
     * Write a small text file (in practice `manifest.json`) into
     * `<home>/<vaultName>/<groupFolderName>/`.
     *
     * [groupFolder] can only return a real path for `file://` homes — on a SAF
     * home it hands back a cache-dir placeholder, so a `File`-based manifest
     * write landed in app-private storage and never reached the library folder.
     * A group replicated to another device therefore arrived as bare page files
     * with nothing describing them. This writes through SAF so the manifest sits
     * next to its pages on every home type.
     */
    suspend fun writeGroupTextFile(
        context: Context,
        folder: LibraryFolderManager,
        vaultName: String,
        groupFolderName: String,
        filename: String,
        mimeType: String,
        content: String
    ): Boolean = withContext(Dispatchers.IO) {
        val homeUri = folder.homeFolderUri() ?: return@withContext false
        if (homeUri.scheme == "file") {
            val home = File(homeUri.path ?: return@withContext false)
            val groupDir = (resolveDirUnderHome(home, vaultName, groupFolderName) ?: return@withContext false).apply { mkdirs() }
            val target = File(groupDir, filename)
            val uri = Uri.fromFile(target)
            if (target.exists() && !Ownership(context).matches(uri, "manifest")) return@withContext false
            return@withContext runCatching {
                target.writeText(content)
                folder.recordCreated(uri, "manifest")
            }.isSuccess
        }
        val vaultDocUri = folder.findOrCreateChildDir(homeUri, vaultName) ?: return@withContext false
        val groupDocUri = folder.findOrCreateChildDirUnder(homeUri, vaultDocUri, groupFolderName)
            ?: return@withContext false
        val groupDoc = exactTree(context, groupDocUri) ?: return@withContext false
        // createFile would uniquify into "manifest (1).json" if one is already
        // there, so replace rather than add — the manifest is rewritten on every
        // group mutation.
        val existing = groupDoc.findFile(filename)
        if (existing != null && (!existing.isFile || !Ownership(context).matches(existing.uri, "manifest"))) return@withContext false
        val target = existing ?: groupDoc.createFile(mimeType, filename) ?: return@withContext false
        runCatching {
            context.contentResolver.openOutputStream(target.uri, "wt")?.use { it.write(content.toByteArray()) }
                ?: throw java.io.IOException("openOutputStream returned null for ${target.uri}")
            folder.recordCreated(target.uri, "manifest")
        }.isSuccess
    }

    /**
     * Returns the on-disk folder path for a saved page-group. For file://
     * homes this is the real folder; for SAF homes a cache-dir placeholder
     * for callers that require a File.
     */
    suspend fun groupFolder(
        context: Context,
        folder: LibraryFolderManager,
        vaultName: String,
        groupFolderName: String
    ): File = withContext(Dispatchers.IO) {
        val homeUri = folder.homeFolderUri()
        if (homeUri?.scheme == "file") {
            val home = File(homeUri.path ?: return@withContext fallbackFolder(context, groupFolderName))
            File(File(home, vaultName), groupFolderName)
        } else {
            fallbackFolder(context, groupFolderName)
        }
    }

    /** Legacy resolver matching the v0 `groups/<groupTabId>/` layout. */
    suspend fun legacyGroupFolder(
        context: Context,
        folder: LibraryFolderManager,
        vaultName: String,
        groupTabId: String
    ): File = withContext(Dispatchers.IO) {
        val homeUri = folder.homeFolderUri()
        if (homeUri?.scheme == "file") {
            val home = File(homeUri.path ?: return@withContext fallbackFolder(context, groupTabId))
            File(File(File(home, vaultName), "groups"), groupTabId)
        } else {
            fallbackFolder(context, groupTabId)
        }
    }

    private fun fallbackFolder(context: Context, key: String): File =
        File(File(context.cacheDir, "page-groups"), key)

    private fun writeFile(
        homeUri: Uri, vaultName: String, groupFolderName: String, pageIndex: Int,
        tempMht: File
    ): Outcome? {
        val home = File(homeUri.path ?: return null)
        val groupDir = (resolveDirUnderHome(home, vaultName, groupFolderName) ?: return null).apply { mkdirs() }
        val pageFile = "page-${pageIndex + 1}.mht"
        val target = File(groupDir, pageFile)
        tempMht.copyTo(target, overwrite = false)
        tempMht.delete()
        return Outcome(
            pageFile = pageFile,
            homeRelativePath = "$vaultName/$groupFolderName/$pageFile",
            uri = Uri.fromFile(target), sizeBytes = target.length()
        )
    }

    private suspend fun writeSaf(
        context: Context,
        folder: LibraryFolderManager,
        homeUri: Uri,
        vaultName: String,
        groupFolderName: String,
        pageIndex: Int,
        tempMht: File
    ): Outcome? = withContext(Dispatchers.IO) {
        // The first call resolves against the home tree root (correct use of
        // findOrCreateChildDir, since homeUri IS the tree URI). The second
        // level must use findOrCreateChildDirUnder — chaining findOrCreateChildDir
        // with the returned doc URI would collapse back to the tree root
        // because DocumentsContract.getTreeDocumentId always returns the root.
        val vaultDocUri = folder.findOrCreateChildDir(homeUri, vaultName) ?: return@withContext null
        val groupDocUri = folder.findOrCreateChildDirUnder(homeUri, vaultDocUri, groupFolderName)
            ?: return@withContext null
        val groupDoc = exactTree(context, groupDocUri) ?: return@withContext null

        val pageFile = "page-${pageIndex + 1}.mht"
        val target = groupDoc.createFile("multipart/related", pageFile) ?: return@withContext null
        val ok = context.contentResolver.openOutputStream(target.uri)?.use { out ->
            tempMht.inputStream().use { it.copyTo(out) }; true
        } ?: false
        if (!ok) { if (target.isFile) target.delete(); return@withContext null }
        tempMht.delete()

        Outcome(
            pageFile = pageFile,
            homeRelativePath = "$vaultName/$groupFolderName/$pageFile",
            uri = target.uri, sizeBytes = target.length()
        )
    }

    private inline fun pickUnique(base: String, exists: (String) -> Boolean): String {
        if (!exists(base)) return base
        var idx = 2
        while (true) {
            val candidate = "$base-$idx"
            if (!exists(candidate)) return candidate
            idx++
        }
    }

    private fun listChildDirNames(
        context: Context,
        treeUri: Uri,
        parentDocUri: Uri
    ): Set<String> {
        val parentDocId = try {
            DocumentsContract.getDocumentId(parentDocUri)
        } catch (_: Throwable) { return emptySet() }
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        return try {
            val out = mutableSetOf<String>()
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    if (c.getString(1) == DocumentsContract.Document.MIME_TYPE_DIR) {
                        out += c.getString(0)
                    }
                }
            }
            out
        } catch (_: Throwable) {
            emptySet()
        }
    }

    private fun findChildDirByQuery(context: Context, treeUri: Uri, displayName: String): Uri? {
        val parentDocId = try {
            documentId(treeUri)
        } catch (_: Throwable) { return null }
        return findChildDirByParentDocId(context, treeUri, parentDocId, displayName)
    }

    private fun findChildDirUnderDoc(
        context: Context,
        treeUri: Uri,
        parentDocUri: Uri,
        displayName: String
    ): Uri? {
        val parentDocId = try {
            DocumentsContract.getDocumentId(parentDocUri)
        } catch (_: Throwable) { return null }
        return findChildDirByParentDocId(context, treeUri, parentDocId, displayName)
    }

    private fun findChildDirByParentDocId(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        displayName: String
    ): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        return try {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    if (c.getString(1) == displayName &&
                        c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR
                    ) {
                        return@use DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0))
                    }
                }
                null
            }
        } catch (_: Throwable) {
            null
        }
    }
}
