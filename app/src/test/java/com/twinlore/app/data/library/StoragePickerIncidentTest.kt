package com.twinlore.app.data.library

import android.content.ContentProvider
import android.content.ContentValues
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.twinlore.app.data.CocoonLogParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** A tree with two siblings. Log all mutation calls, including DocumentsContract calls. */
class IncidentProvider : ContentProvider() {
    val mutations = mutableListOf<String>()
    var disconnected = false
    var writeDir: java.io.File? = null
    var failSnapshotRename = false
    val entries = mutableMapOf(
        "card:Games" to Document.MIME_TYPE_DIR,
        "card:Games/NES" to Document.MIME_TYPE_DIR,
        "card:Games/NES/Test.nes" to "application/octet-stream",
        "card:Games/GameTwin" to Document.MIME_TYPE_DIR,
        "card:Cocoon" to Document.MIME_TYPE_DIR,
        "card:Cocoon/assets" to Document.MIME_TYPE_DIR,
        "card:Cocoon/assets/launch_debug.log" to "text/plain"
    )

    val files = mutableMapOf<String, java.io.File>()
    override fun openFile(uri: Uri, mode: String): android.os.ParcelFileDescriptor {
        if (disconnected) throw SecurityException("Card disconnected")
        val file = files[DocumentsContract.getDocumentId(uri)] ?: throw java.io.FileNotFoundException()
        return android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.parseMode(mode))
    }
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): MatrixCursor {
        if (disconnected) throw SecurityException("Card disconnected")
        val id = DocumentsContract.getDocumentId(uri)
        val columns = projection ?: arrayOf(Document.COLUMN_DOCUMENT_ID)
        val children = uri.lastPathSegment == "children"
        return MatrixCursor(columns).apply {
            for ((path, type) in entries) {
                if (children && path.substringBeforeLast('/', "") != id) continue
                if (!children && path != id) continue
                addRow(columns.map {
                    when (it) {
                        Document.COLUMN_DOCUMENT_ID -> path
                        Document.COLUMN_DISPLAY_NAME -> path.substringAfterLast('/').substringAfter(':')
                        Document.COLUMN_MIME_TYPE -> type
                        Document.COLUMN_FLAGS -> Document.FLAG_DIR_SUPPORTS_CREATE or Document.FLAG_SUPPORTS_WRITE
                        else -> 0
                    }
                })
            }
        }
    }

    override fun getType(uri: Uri) = entries[DocumentsContract.getDocumentId(uri)]
    override fun insert(uri: Uri, values: ContentValues?): Uri? { mutations.add("insert"); return null }
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int {
        mutations.add("update"); return 0
    }
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int {
        mutations.add("delete"); return 0
    }
    override fun call(method: String, arg: String?, extras: android.os.Bundle?): android.os.Bundle? {
        mutations.add(method)
        val dir = writeDir ?: return null
        if (disconnected) throw SecurityException("Card disconnected")
        val uri = extras?.getParcelable<Uri>("uri") ?: return null
        val name = extras.getString(Document.COLUMN_DISPLAY_NAME) ?: return null
        val id = DocumentsContract.getDocumentId(uri)
        val result = when (method) {
            "android:createDocument" -> {
                val path = "$id/$name"
                check(path !in entries)
                val type = requireNotNull(extras.getString(Document.COLUMN_MIME_TYPE))
                entries[path] = type
                if (type != Document.MIME_TYPE_DIR) files[path] = java.io.File.createTempFile("doc", ".tmp", dir)
                path
            }
            "android:renameDocument" -> {
                if (failSnapshotRename && name.endsWith(".gametwin")) throw java.io.IOException("No space")
                val path = id.substringBeforeLast('/') + "/" + name
                check(path !in entries)
                entries[path] = requireNotNull(entries.remove(id))
                files[path] = requireNotNull(files.remove(id))
                path
            }
            else -> return null
        }
        return android.os.Bundle().apply {
            putParcelable("uri", DocumentsContract.buildDocumentUriUsingTree(uri, result))
        }
    }
}

@RunWith(RobolectricTestRunner::class)
class StoragePickerIncidentTest {
    private val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
        override fun checkCallingOrSelfUriPermission(uri: Uri, flags: Int) = PackageManager.PERMISSION_GRANTED
    }
    private val provider = Robolectric.buildContentProvider(IncidentProvider::class.java)
        .create("test.card").get()
    private fun tree(name: String) = DocumentsContract.buildTreeDocumentUri("test.card", "card:$name")
    private val setup = HomeFolderSetupCoordinator(context, mock(), mock(), mock())

    @Test fun existingGameTwinChildIsSelectedInsteadOfGamesRoot() = runTest {
        val home = setup.customHome(tree("Games"))
        assertEquals("card:Games/GameTwin", documentId(home))
        assertEquals("card:Games", DocumentsContract.getTreeDocumentId(home))
        assertTrue(provider.mutations.isEmpty())
    }

    @Test fun conflictingFileNamedGameTwinNeverBecomesHome() = runTest {
        provider.entries["card:Games/GameTwin"] = "application/octet-stream"
        assertTrue(runCatching { setup.customHome(tree("Games")) }.isFailure)
        assertTrue(provider.mutations.isEmpty())
    }

    @Test fun cocoonSuccessRetryLostGrantAndWrongFolderDoNotRequestWrites() = runTest {
        val parser = CocoonLogParser(context)
        val cocoon = tree("Cocoon")
        val log = DocumentsContract.buildDocumentUriUsingTree(cocoon, "card:Cocoon/assets/launch_debug.log")
        val text = """
            [2026-05-16 07:03:22.117] [----] ══════ Launch: Test ══════
            [2026-05-16 07:03:22.118] [INFO] Game: Test | File: Test.nes
            [2026-05-16 07:03:22.119] [INFO] Player: RetroArch - core (com.retroarch/com.retroarch.Main)
            [2026-05-16 07:03:22.124] [INFO] Resolved file: /storage/card/Games/NES/Test.nes (exists=true, hasRealPath=true)
            [2026-05-16 07:03:22.162] [INFO] Launch SUCCESS — taskId=null
        """.trimIndent()
        repeat(3) {
            shadowOf(context.contentResolver).registerInputStream(log, text.byteInputStream())
            assertEquals("Test", parser.findLastLaunchedGame(cocoon)?.gameName)
        }
        assertNull(parser.findLastLaunchedGame(tree("Games")))
        provider.disconnected = true
        assertNull(parser.findLastLaunchedGame(cocoon))
        assertTrue(provider.mutations.isEmpty())
    }

    @Test fun appStorageReopensSameDirectoryWithoutFolderGrant() = runTest {
        val first = setup.defaultHome()
        assertEquals("file", first.scheme)
        assertEquals("GameTwin", first.lastPathSegment)
        assertEquals(first, setup.defaultHome())
        assertTrue(provider.mutations.isEmpty())
    }
}
