package com.twinlore.app.data.library

import android.content.ContentProvider
import android.content.ContentValues
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.room.Room
import com.twinlore.app.data.CocoonLogParser
import com.twinlore.app.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import org.mockito.kotlin.whenever
import com.twinlore.app.data.local.MediaSearchPathEntity
import com.twinlore.app.data.local.VaultDatabase
import com.twinlore.app.data.scraping.GameNameSanitizer
import com.twinlore.app.domain.LibraryIntegrityState
import com.twinlore.app.domain.MediaSearchPath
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
        if (mode != "r") mutations.add("open $mode $uri")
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

    @Test fun repeatedSdPicksAndInternalCocoonScansLeaveGameTreeAlone() = runTest {
        val games = tree("Games")
        val cocoon = DocumentsContract.buildTreeDocumentUri("test.card", "primary:Cocoon")
        val logId = "primary:Cocoon/assets/launch_debug.log"
        val log = DocumentsContract.buildDocumentUriUsingTree(cocoon, logId)
        provider.entries.keys.removeAll { it.startsWith("card:Cocoon") }
        provider.entries.remove("card:Games/GameTwin")
        provider.entries["primary:Cocoon"] = Document.MIME_TYPE_DIR
        provider.entries["primary:Cocoon/assets"] = Document.MIME_TYPE_DIR
        provider.entries[logId] = "text/plain"
        provider.entries["primary:Cocoon/assets/Last.png"] = "image/png"
        provider.entries["card:Games/PSP"] = Document.MIME_TYPE_DIR
        provider.entries["card:Games/PSP/Last.iso"] = "application/octet-stream"
        provider.entries["card:Games/PSP/Last.sav"] = "application/octet-stream"
        provider.entries["card:Games/PSP/Last.png"] = "image/png"
        val before = provider.entries.toMap()
        provider.writeDir = context.cacheDir
        val home = setup.customHome(games)
        repeat(2) { assertEquals(home, setup.customHome(games)) }
        assertEquals("card:Games/GameTwin", documentId(home))
        val parser = CocoonLogParser(context)
        val launches = listOf("NES/First.nes", "PSP/Last.iso").joinToString("\n") { rel ->
            val file = rel.substringAfter('/')
            val name = file.substringBefore('.')
            """
                [2026-05-16 07:03:22.117] [----] ══════ Launch: $name ══════
                [2026-05-16 07:03:22.118] [INFO] Game: $name | File: $file
                [2026-05-16 07:03:22.124] [INFO] Resolved file: /storage/card/Games/$rel (exists=true, hasRealPath=true)
                [2026-05-16 07:03:22.162] [INFO] Launch SUCCESS — taskId=null
            """.trimIndent()
        }
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val paths = db.mediaSearchPathDao()
            val index = db.mediaSearchIndexDao()
            val scanner = MediaIndexer(context, paths, index, db.mediaSearchDirDao(),
                GameNameSanitizer(), backgroundScope)
            val settings = mock<SettingsRepository>()
            whenever(settings.homeFolderUri).thenReturn(MutableStateFlow<String?>(home.toString()))
            val manager = LibraryFolderManager(context, settings)
            val checker = LibraryIntegrityChecker(db.resourceFileDao(), db.vaultDao(), db.savedTabDao(),
                db.savedMapDao(), ResourceResolver(context, db.resourceFileDao(), db.vaultDao(), manager),
                manager, index, mock(), mock(), mock())
            for ((origin, uri) in listOf(MediaSearchPath.Origin.AUTO_COCOON to cocoon,
                MediaSearchPath.Origin.AUTO_HOME to home, MediaSearchPath.Origin.MANUAL to games)) {
                paths.upsert(MediaSearchPathEntity(origin.raw, uri.toString(), origin.raw, origin.raw, null, 0))
            }
            repeat(2) {
                assertEquals(CocoonLogParser.CocoonFolderState.Valid, parser.checkLogFolder(cocoon))
                scanner.scanDelta(MediaSearchPath.Origin.AUTO_COCOON.raw)
                repeat(3) {
                    shadowOf(context.contentResolver).registerInputStream(log, launches.byteInputStream())
                    val last = requireNotNull(parser.findLastLaunchedGame(cocoon))
                    assertEquals("Last", last.gameName)
                    assertEquals("/storage/card/Games/PSP/Last.iso", last.romPath)
                    scanner.scanDelta(MediaSearchPath.Origin.AUTO_HOME.raw)
                    scanner.scanDelta(MediaSearchPath.Origin.MANUAL.raw)
                    checker.runCheck()
                    // Healthy describes tracked resources only, even when there are no rows.
                    assertEquals(LibraryIntegrityState.Healthy, checker.state.value)
                }
            }
            assertTrue(index.getForPath(MediaSearchPath.Origin.AUTO_HOME.raw).isEmpty())
            assertEquals(listOf("PSP/Last.png"), index.getForPath(MediaSearchPath.Origin.MANUAL.raw).map { it.relativePath })
            assertEquals(listOf("assets/Last.png"), index.getForPath(MediaSearchPath.Origin.AUTO_COCOON.raw).map { it.relativePath })
            assertEquals(before + ("card:Games/GameTwin" to Document.MIME_TYPE_DIR), provider.entries)
            assertEquals(listOf("android:createDocument"), provider.mutations)
        } finally {
            db.close()
        }
    }
}
