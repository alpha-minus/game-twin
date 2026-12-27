package com.twinlore.app.data.library

import android.net.Uri
import com.twinlore.app.data.SettingsRepository
import com.twinlore.app.data.local.ResourceFileDao
import com.twinlore.app.data.local.VaultDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Copy path-preserving resources, leaving the old library usable on failure. */
@Singleton
class StorageFolderMigrationCoordinator @Inject constructor(
    private val resourceDao: ResourceFileDao,
    private val vaultDao: VaultDao,
    private val folder: LibraryFolderManager,
    private val settings: SettingsRepository,
    private val resourceResolver: ResourceResolver
) {

    sealed class Progress {
        data class Working(val current: Int, val total: Int, val filename: String) : Progress()
        data class Failed(val resourceId: String, val cause: Throwable) : Progress()
        data class Done(val migrated: Int, val failed: Int) : Progress()
    }

    /** Number of resource rows that would be migrated (homeRelativePath set). */
    suspend fun countMigratableFiles(): Int = withContext(Dispatchers.IO) {
        resourceDao.getAllOnce().count { it.homeRelativePath != null }
    }

    /** Publish a verified snapshot before switching. Only retire verified app storage originals. */
    suspend fun migrate(
        oldTreeUri: Uri,
        newTreeUri: Uri,
        persist: (suspend () -> LibraryFileSaveOutcome?)? = null,
        progress: (Progress) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val rows = resourceDao.getAllOnce().filter { it.homeRelativePath != null }
        val moving = folder.isDefaultHome(oldTreeUri) && oldTreeUri != newTreeUri
        if (moving) requireNotNull(persist)
        val manifests = mutableSetOf<String>()
        val total = rows.size
        var migrated = 0

        rows.forEachIndexed { idx, row ->
            progress(Progress.Working(idx + 1, total, row.filename))
            try {
                val sourceUri = folder.resolveInTree(oldTreeUri, row.homeRelativePath!!)
                    ?: throw java.io.FileNotFoundException("Source not found: ${row.homeRelativePath}")
                folder.copyVerified(sourceUri, newTreeUri, requireNotNull(row.homeRelativePath), row.id)
                if (row.kind == "group_page") {
                    val manifest = row.homeRelativePath.substringBeforeLast('/') + "/manifest.json"
                    if (manifests.add(manifest)) folder.resolveInTree(oldTreeUri, manifest)?.let {
                        folder.copyVerified(it, newTreeUri, manifest, "manifest")
                    }
                }
                migrated++
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                progress(Progress.Failed(row.id, e))
                throw java.io.IOException("Could not copy ${row.filename}. Original library kept.", e)
            }
        }
        val paths = rows.associate { it.id to it.homeRelativePath }
        suspend fun checkInventory() {
            check(resourceDao.getAllOnce().filter { it.homeRelativePath != null }
                .associate { it.id to it.homeRelativePath } == paths) {
                "Library changed during copy. Retry after downloads finish."
            }
        }
        checkInventory()
        val device = if (persist != null) {
            check(folder.homeFolderUri() == oldTreeUri)
            val id = settings.getOrCreateDeviceId()
            val snapshot = checkNotNull(persist()) { "Could not save library. Originals kept." }
            check(snapshot.sizeBytes > 0 &&
                folder.resolveInTree(newTreeUri, LibraryFileStore.fileName(id)) == snapshot.fileUri)
            id
        } else null
        try {
            settings.setHomeFolderUri(newTreeUri.toString())
            resourceResolver.invalidateAll()
            if (persist != null) {
                check(folder.homeFolderUri() == newTreeUri)
                for (row in rows) {
                    val path = requireNotNull(row.homeRelativePath)
                    val target = checkNotNull(folder.resolveInTree(newTreeUri, path))
                    val resolved = checkNotNull(resourceResolver.resolve(row.id))
                    check(resolved == target || (target.scheme == "content" &&
                        folder.homeFolderFsRoot()?.let { Uri.fromFile(java.io.File(it, path)) } == resolved))
                    check(folder.digest(resolved) == folder.digest(checkNotNull(folder.resolveInTree(oldTreeUri, path))))
                }
                checkInventory()
            }
        } catch (failure: Exception) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                settings.setHomeFolderUri(oldTreeUri.toString())
                resourceResolver.invalidateAll()
            }
            throw failure
        }
        // Cleanup is optional after commit. Never roll back to a partially retired home.
        if (moving && device != null) try {
            val current = resourceDao.getAllOnce()
            val linked = current.mapNotNull { it.absolutePath }.map { raw ->
                val uri = Uri.parse(raw)
                java.io.File(if (uri.scheme == "file") requireNotNull(uri.path) else raw).canonicalPath.lowercase()
            }.toSet()
            val linkedPaths = current.filter { it.source == "local_link" }
                .mapNotNull { it.homeRelativePath?.lowercase() }.toSet()
            fun isLinked(path: String) = path.lowercase() in linkedPaths ||
                java.io.File(oldTreeUri.path, path).canonicalPath.lowercase() in linked
            for (row in rows) {
                val path = requireNotNull(row.homeRelativePath)
                if (row.source != "local_link" && !isLinked(path))
                    folder.retireAppFile(oldTreeUri, newTreeUri, path, row.id)
            }
            for (path in manifests) if (!isLinked(path))
                folder.retireAppFile(oldTreeUri, newTreeUri, path, "manifest")
            if (!isLinked(LibraryFileStore.fileName(device)))
                folder.retireAppSnapshot(oldTreeUri, newTreeUri, device)
        } catch (e: Exception) {
            android.util.Log.w("Storage", "Keeping remaining originals after migration", e)
        }
        progress(Progress.Done(migrated, 0))
        migrated
    }

    /**
     * Switch to [newTreeUri] without copying any files. Existing
     * `resource_files` rows that were anchored to the old tree will fail to
     * resolve until the user moves them manually; the caller is expected to
     * have warned the user before calling this.
     */
    suspend fun switchWithoutMigration(newTreeUri: Uri) = withContext(Dispatchers.IO) {
        settings.setHomeFolderUri(newTreeUri.toString())
        resourceResolver.invalidateAll()
    }

}
