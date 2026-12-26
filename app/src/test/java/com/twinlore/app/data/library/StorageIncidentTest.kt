package com.twinlore.app.data.library

import android.net.Uri
import androidx.room.Room
import com.twinlore.app.data.SettingsRepository
import com.twinlore.app.data.local.ResourceFileEntity
import com.twinlore.app.data.local.SavedTabEntity
import com.twinlore.app.data.local.VaultDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.*
import org.junit.Assert.*
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.Date

/** Disposable storage only. Exercise Room cascades and real writer receipts. */
@RunWith(RobolectricTestRunner::class)
class StorageIncidentTest {
    @get:Rule val temp = TemporaryFolder()
    private val context get() = RuntimeEnvironment.getApplication()
    private val settings: SettingsRepository = mock()
    private lateinit var db: VaultDatabase
    private val dao get() = db.resourceFileDao()
    private lateinit var games: File
    private lateinit var manager: LibraryFolderManager
    private val home = MutableStateFlow<String?>(null)

    @Before fun setup() {
        games = temp.newFolder("Games")
        home.value = Uri.fromFile(games).toString()
        whenever(settings.homeFolderUri).thenReturn(home)
        manager = LibraryFolderManager(context, settings)
        db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java).allowMainThreadQueries().build()
        for (id in listOf("one", "two")) db.openHelper.writableDatabase.execSQL(
            "INSERT INTO vaults (id, name, createdAt) VALUES (?, ?, 0)", arrayOf(id, id))
    }
    @After fun close() = db.close()

    private fun seed(path: String) = File(games, path).apply {
        parentFile!!.mkdirs()
        writeText(path)
    }

    private fun inventory() = games.walkTopDown().associate {
        it.relativeTo(games).path to if (it.isFile) it.inputStream().sha256() else "directory"
    }

    private suspend fun download(bytes: ByteArray = "download".toByteArray()): ResourceFileEntity {
        val source = temp.newFile().apply { writeBytes(bytes) }
        val result = LibrarySaveHelpers.moveIntoHomeAndAttach(context, manager, dao, db.savedTabDao(),
            source, "Guide #1.pdf", "one", "NES", "guide", "application/pdf")
        assertTrue(result is SaveResult.Success)
        return dao.getForVaultOnce("one").single()
    }

    private fun file(row: ResourceFileEntity) = File(games, requireNotNull(row.homeRelativePath))

    private suspend fun reset(): Int {
        val rows = dao.getAllOnce()
        db.vaultDao().deleteAllVaults()
        return manager.removeOwned(rows, dao)
    }

    @Test fun legacyRomRootWithNameCollisionsSurvivesReset() = runTest {
        listOf("NES", "Switch", "PS2", "SNES").forEach { platform ->
            repeat(250) { seed("$platform/Set ${it % 5}/Game $it.bin") }
        }
        seed("NES/Guide #1.pdf")
        seed("NES/Guide #1-2.pdf")
        seed("NES/Saves/file.sav")
        seed("Switch/.nomedia")
        seed("Cocoon/logs/launch_debug.log")
        val before = inventory()
        val guide = file(download())
        assertEquals("download", guide.readText())
        assertEquals(1, reset())
        assertFalse(guide.exists())
        assertEquals(before, inventory())
    }

    @Test fun survivingAbsoluteLinkWithDotSegmentKeepsFile() = runTest {
        val row = download()
        dao.insert(row.copy(id = "linked", vaultId = "two", source = "local_link",
            homeRelativePath = null, absolutePath = File(games, "NES/./${row.filename}").path))
        db.vaultDao().deleteVaultById("one")
        assertEquals(0, manager.removeOwned(listOf(row), dao))
        assertTrue(file(row).exists())
    }

    @Test fun replacedDirectoryIsNeverDeletedOrWalkedForCleanup() = runTest {
        val target = file(download())
        assertTrue(target.renameTo(temp.newFolder("backup").resolve("guide")))
        val save = seed("NES/${target.name}/Sub/save.sav")
        val before = inventory()
        assertEquals(0, reset())
        assertTrue(save.isFile)
        assertEquals(before, inventory())
    }

    @Test fun recreatedFileAtOldPathSurvivesDuplicateCleanup() = runTest {
        val row = download()
        val target = file(row)
        val stamp = target.lastModified()
        assertEquals(1, reset())
        target.writeText("download")
        target.setLastModified(stamp)
        assertEquals(0, manager.removeOwned(listOf(row), dao))
        assertTrue(target.exists())
    }

    @Test fun samePathOnAnotherCardIsProtected() = runTest {
        val row = download()
        val other = temp.newFolder("Other card")
        val replacement = file(row).copyTo(File(other, requireNotNull(row.homeRelativePath)))
        replacement.setLastModified(file(row).lastModified())
        home.value = Uri.fromFile(other).toString()
        assertEquals(0, reset())
        assertTrue(replacement.exists() && file(row).exists())
    }

    @Test fun collisionOnDestinationLeavesBothTreesUnchanged() = runTest {
        val row = download()
        val other = temp.newFolder("Other card")
        val collision = File(other, requireNotNull(row.homeRelativePath))
        collision.parentFile!!.mkdirs()
        collision.writeText("original")
        val migration = StorageFolderMigrationCoordinator(dao, db.vaultDao(), manager, settings, mock())
        assertTrue(runCatching { migration.migrate(Uri.fromFile(games), Uri.fromFile(other)) {} }.isFailure)
        verify(settings, never()).setHomeFolderUri(any())
        assertEquals("original", collision.readText())
        assertEquals("download", file(row).readText())
        assertEquals(row, dao.getById(row.id))
    }

    @Test fun identicalDestinationIsReusedWithoutClaimingIt() = runTest {
        val row = download()
        val other = temp.newFolder("Other card")
        val collision = file(row).copyTo(File(other, requireNotNull(row.homeRelativePath)))
        val migration = StorageFolderMigrationCoordinator(dao, db.vaultDao(), manager, settings, mock())
        assertEquals(1, migration.migrate(Uri.fromFile(games), Uri.fromFile(other)) {})
        home.value = Uri.fromFile(other).toString()
        assertEquals(0, reset())
        assertTrue(collision.exists() && file(row).exists())
    }

    @Test fun identicalReplacementWithRestoredTimestampHasDifferentFileIdentity() = runTest {
        val target = file(download())
        val original = temp.newFolder("old").resolve("orig.pdf")
        assertTrue(target.renameTo(original))
        original.copyTo(target)
        assertTrue(target.setLastModified(original.lastModified()))
        assertEquals(0, reset())
        assertTrue(target.exists())
    }

    @Test fun keepFilesAfterResetLeavesEveryByteInPlace() = runTest {
        download()
        seed("NES/other.bin")
        val before = inventory()
        db.vaultDao().deleteAllVaults()
        assertTrue(dao.getAllOnce().isEmpty())
        assertEquals(before, inventory())
    }

    @Test fun secondVaultStillReferencesTheSameResourceId() = runTest {
        val row = download()
        db.savedTabDao().insertTab(SavedTabEntity(id = "shared", vaultId = "two", title = "Guide",
            url = "https://example.org", createdAt = Date(), lastAccessed = Date(), resourceId = row.id))
        db.vaultDao().deleteVaultById("one")
        assertEquals(0, manager.removeOwned(listOf(row), dao))
        assertTrue(file(row).exists())
        assertNotNull("Second vault needs its resource row to open the guide", dao.getById(row.id))
    }

    private suspend fun useAppHome(): Uri {
        val app = HomeFolderSetupCoordinator(context, settings, mock(), mock()).defaultHome()
        games = File(requireNotNull(app.path))
        home.value = app.toString()
        whenever(settings.setHomeFolderUri(any())).thenAnswer { home.value = it.getArgument(0); Unit }
        whenever(settings.getOrCreateDeviceId()).thenReturn("12345678-1234")
        return app
    }

    private fun reader(fast: Boolean = false) =
        ResourceResolver(context, dao, db.vaultDao(), manager, isAllFilesAccessGranted = { fast })

    @Test fun failedSnapshotKeepsActiveHomeAndRetryMovesOnlyOwnedDownloads() = runTest {
        val old = useAppHome()
        val row = download()
        val original = file(row)
        val linked = seed("NES/Other #1.pdf")
        manager.recordCreated(Uri.fromFile(linked), "shared")
        dao.insert(row.copy(id = "shared", homeRelativePath = "NES/Other #1.pdf", filename = linked.name))
        dao.insert(row.copy(id = "link", source = "local_link", homeRelativePath = null,
            absolutePath = File(games, "NES/./Other #1.pdf").path))
        val unknown = seed("NES/owned-by-user.bin")
        val new = Uri.fromFile(temp.newFolder("GameTwin"))
        val resolver = reader(true)
        assertEquals(Uri.fromFile(original), resolver.resolve(row.id))
        val migration = StorageFolderMigrationCoordinator(dao, db.vaultDao(), manager, settings, resolver)
        assertTrue(runCatching { migration.migrate(old, new, { null }) {} }.isFailure)
        assertEquals(old, manager.homeFolderUri())
        assertTrue(original.exists())
        val dbFile = temp.newFile().apply { writeText("snapshot bytes") }
        val store = LibraryFileStore(context, manager)
        val device = settings.getOrCreateDeviceId()
        val previous = requireNotNull(store.save(dbFile, device))
        assertEquals(2, migration.migrate(old, new, { store.saveAt(dbFile, device, new) }) {})
        assertEquals(new, manager.homeFolderUri())
        assertFalse(original.exists())
        assertFalse(File(previous.fileUri.path!!).exists())
        assertTrue(linked.exists())
        assertTrue(unknown.exists())
        for (r in listOf(resolver, reader(), reader(true))) {
            assertEquals("download", File(r.resolve(row.id)!!.path!!).readText())
            assertEquals(linked.canonicalPath, File(r.resolve("link")!!.path!!).canonicalPath)
        }
    }

    @Test fun retryIntoNestedSafReopensGuidesAndNeverTrustsCachedPdf() = runTest {
        val old = useAppHome()
        val pdfBytes = File("src/test/resources/storage-guide.pdf").readBytes()
        val row = download(pdfBytes)
        val provider = org.robolectric.Robolectric.buildContentProvider(IncidentProvider::class.java)
            .create("test.card").get()
        val tree = android.provider.DocumentsContract.buildTreeDocumentUri("test.card", "card:Games")
        val root = "card:Games/GameTwin"
        val new = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, root)
        fun stage(path: String, data: ByteArray) {
            val id = "$root/$path"
            var parent = id.substringBeforeLast('/')
            while (parent != root) {
                provider.entries[parent] = android.provider.DocumentsContract.Document.MIME_TYPE_DIR
                parent = parent.substringBeforeLast('/')
            }
            provider.entries[id] = "application/octet-stream"
            provider.files[id] = temp.newFile().apply { writeBytes(data) }
        }
        val items = mutableListOf(row)
        for (name in listOf("guide.html", "notes.txt", "walkthrough.mht", "book.epub",
            "map #2.png", "boxart.jpg", "groups/pages/1.mht")) {
            val path = "NES/$name"
            val item = row.copy(id = name, filename = name.substringAfterLast('/'), homeRelativePath = path,
                kind = if (name.startsWith("groups")) "group_page" else "guide")
            dao.insert(item)
            val fixture = when (name.substringAfterLast('.')) {
                "html" -> File("src/test/resources/fixtures/reading-mode/ign-wiki.html")
                "epub" -> File("src/test/resources/epub/minimal-epub3.epub")
                "mht" -> File("src/test/resources/gamefaqs/sample-contributions.mht")
                "png" -> File("src/main/res/drawable-hdpi/app_emblem_default.png")
                "jpg" -> File("src/main/res/drawable-nodpi/splash_cyber_city.jpg")
                else -> null
            }
            val source = seed(path)
            fixture?.let { source.writeBytes(it.readBytes()) }
            manager.recordCreated(Uri.fromFile(source), item.id)
            items.add(item)
        }
        val manifest = "NES/groups/pages/manifest.json"
        stage(manifest, seed(manifest).readBytes())
        val resolver = reader()
        val expected = items.associate { it.id to file(it).readBytes() }
        for (item in items) {
            assertEquals(Uri.fromFile(file(item)), resolver.resolve(item.id))
            stage(item.homeRelativePath!!, file(item).readBytes())
        }
        val snapshot = LibraryFileStore.fileName(settings.getOrCreateDeviceId())
        stage(snapshot, "snapshot".toByteArray())
        val migration = StorageFolderMigrationCoordinator(dao, db.vaultDao(), manager, settings, resolver)
        migration.migrate(old, new, {
            LibraryFileSaveOutcome(android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, "$root/$snapshot"), 8)
        }) {}
        for (item in items) {
            assertFalse(file(item).exists())
            for (r in listOf(resolver, reader(), reader(true))) {
                val uri = requireNotNull(r.resolve(item.id))
                assertEquals("$root/${item.homeRelativePath}", documentId(uri))
                val data = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                assertArrayEquals(expected[item.id], data)
                if (r === resolver) {
                    val local = temp.newFile().apply { writeBytes(data) }
                    when (item.filename.substringAfterLast('.')) {
                        "epub" -> assertNotNull(com.twinlore.app.data.EpubParser().parse(local, temp.newFolder()))
                        "mht" -> assertNotNull(com.twinlore.app.data.MhtParser().parse(local, temp.newFolder()))
                        "png", "jpg" -> assertNotNull(android.graphics.BitmapFactory.decodeFile(local.path))
                    }
                }
            }
        }
        val guide = com.twinlore.app.domain.SavedTab("tab", "one", "Guide", "",
            createdAt = Date(), lastAccessed = Date(), resourceId = row.id, lastPdfPage = 2)
        val pdf = com.twinlore.app.ui.screens.pdf.PdfGuideViewModel(mock(), resolver, context)
        val loaded = requireNotNull(pdf.loadPdfFilePath(guide))
        assertEquals(2, loaded.second)
        File(loaded.first).writeText("stale PDF")
        assertArrayEquals(pdfBytes, File(pdf.loadPdfFilePath(guide)!!.first).readBytes())
        provider.disconnected = true
        assertNull(pdf.loadPdfFilePath(guide))
        assertTrue(provider.mutations.isEmpty())
    }

    @Test fun failedSafPublicationThenRetryWritesOnlyBelowGameTwin() = runTest {
        val old = useAppHome()
        val row = download()
        val provider = org.robolectric.Robolectric.buildContentProvider(IncidentProvider::class.java)
            .create("test.card").get()
        provider.writeDir = temp.newFolder("card")
        val tree = android.provider.DocumentsContract.buildTreeDocumentUri("test.card", "card:Games")
        val root = "card:Games/GameTwin"
        val new = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, root)
        val resolver = reader()
        val migration = StorageFolderMigrationCoordinator(dao, db.vaultDao(), manager, settings, resolver)
        val store = LibraryFileStore(context, manager)
        val device = settings.getOrCreateDeviceId()
        val snapshot = temp.newFile().apply { writeText("snapshot bytes") }
        val publish: suspend () -> LibraryFileSaveOutcome? = { store.saveAt(snapshot, device, new) }
        provider.failSnapshotRename = true
        assertTrue(runCatching { migration.migrate(old, new, publish) {} }.isFailure)
        assertEquals(old, manager.homeFolderUri())
        assertEquals("download", file(row).readText())
        assertEquals("download", provider.files["$root/${row.homeRelativePath}"]?.readText())
        provider.failSnapshotRename = false
        assertEquals(1, migration.migrate(old, new, publish) {})
        assertEquals(new, manager.homeFolderUri())
        assertFalse(file(row).exists())
        assertEquals("snapshot bytes", provider.files["$root/${LibraryFileStore.fileName(device)}"]?.readText())
        assertTrue(provider.files.keys.all { it.startsWith("$root/") })
        assertFalse(provider.mutations.any { it.contains("delete", ignoreCase = true) })
    }

    @Test fun bytesChangedAfterPublicationRollBackEvenWithWarmResolver() = runTest {
        val old = useAppHome()
        val row = download()
        val new = Uri.fromFile(temp.newFolder("custom"))
        val resolver = reader(true)
        val before = resolver.resolve(row.id)
        val migration = StorageFolderMigrationCoordinator(dao, db.vaultDao(), manager, settings, resolver)
        val snapshot = temp.newFile().apply { writeText("snapshot") }
        val failure = runCatching {
            migration.migrate(old, new, {
                File(new.path, row.homeRelativePath!!).writeText("corrupted")
                LibraryFileStore(context, manager).saveAt(snapshot, settings.getOrCreateDeviceId(), new)
            }) {}
        }
        assertTrue(failure.isFailure)
        assertEquals(old, manager.homeFolderUri())
        assertEquals(before, resolver.resolve(row.id))
        assertEquals("download", file(row).readText())
    }
}
