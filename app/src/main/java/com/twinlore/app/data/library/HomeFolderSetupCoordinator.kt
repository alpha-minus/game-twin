package com.twinlore.app.data.library

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.twinlore.app.data.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeFolderSetupCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val mediaSearchPaths: MediaSearchPathRepository,
    private val resourceResolver: ResourceResolver,
) {
    suspend fun defaultHome(): Uri = withContext(Dispatchers.IO) {
        val root = context.getExternalFilesDir(null) ?: context.filesDir
        val home = java.io.File(root, "GameTwin")
        check((home.isDirectory || home.mkdirs()) && home.canWrite()) { "App storage unavailable" }
        Uri.fromFile(home)
    }

    /** Existing snapshots stay directly loadable, including pre-1.4 libraries. */
    suspend fun customHome(parent: Uri): Uri = withContext(Dispatchers.IO) {
        if (findSnapshotsNewestFirst(context, parent, "").isNotEmpty()) return@withContext parent
        val root = requireNotNull(exactTree(context, parent))
        val child = root.findFile("GameTwin") ?: root.createDirectory("GameTwin")
        check(child != null && child.isDirectory && child.canWrite() &&
            documentId(child.uri) != documentId(parent)) { "Cannot use GameTwin subfolder" }
        child.uri
    }

    suspend fun reconcileInternalLibrary() {
        if (settings.homeFolderUri.first() == settings.internalLibraryUri.toString()) {
            mediaSearchPaths.syncAutoFromSettings()
        }
    }

    suspend fun useSafTree(uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        settings.setHomeFolderUri(customHome(uri).toString())
        mediaSearchPaths.syncAutoFromSettings()
        // The resolved tree Uri itself just changed; every cached Uri was built
        // against the old tree and may no longer be valid.
        resourceResolver.invalidateAll()
    }
}
