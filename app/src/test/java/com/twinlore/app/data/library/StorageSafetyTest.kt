package com.twinlore.app.data.library

import android.net.Uri
import com.twinlore.app.data.SettingsRepository
import com.twinlore.app.data.local.ResourceFileDao
import com.twinlore.app.data.local.ResourceFileEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class StorageSafetyTest {
    @get:Rule val temp = TemporaryFolder()
    private val dao: ResourceFileDao = mock()
    private val settings: SettingsRepository = mock()
    private lateinit var manager: LibraryFolderManager
    private lateinit var games: File

    @Before fun setup() {
        games = temp.newFolder("Games")
        whenever(settings.homeFolderUri).thenReturn(MutableStateFlow(Uri.fromFile(games).toString()))
        manager = LibraryFolderManager(RuntimeEnvironment.getApplication(), settings)
    }

    private fun row(id: String, path: String) = ResourceFileEntity(
        id, "vault", "guide", path.substringAfterLast('/'), 4, path, null,
        "text/plain", "browser_save", 1, 1
    )

    private fun game(path: String) = File(games, path).apply {
        parentFile!!.mkdirs()
        writeText("GAME")
    }

    @Test fun cleanupOfMisconfiguredRomRootOnlyRemovesVerifiedUnsharedDownloads() = runTest {
        val rom = game("NES/Mario.nes")
        val save = game("Switch/save.dat")
        val linked = game("NES/manual.txt")
        val shared = game("NES/shared.pdf")
        val guide = game("NES/guide.txt")
        manager.recordCreated(Uri.fromFile(guide), "guide")
        manager.recordCreated(Uri.fromFile(shared), "shared")
        whenever(dao.isReferenced(any())).thenReturn(false)
        whenever(dao.getAllOnce()).thenReturn(listOf(row("second", "NES/shared.pdf")))
        val rows = listOf(
            row("rom", "NES/Mario.nes"), row("linked", "NES/manual.txt").copy(source = "local_link"),
            row("dir", "Switch"), row("guide", "NES/guide.txt"), row("shared", "NES/shared.pdf")
        )
        assertEquals(1, manager.removeOwned(rows, dao))
        assertFalse(guide.exists())
        listOf(rom, save, linked, shared).forEach { assertEquals("GAME", it.readText()) }
    }

    @Test fun interruptedCopyKeepsOriginalAndRetryPreservesNestedPaths() = runTest {
        val guide = game("NES/group/page.mht")
        val destination = temp.newFolder("New")
        val old = Uri.fromFile(games)
        val newHome = Uri.fromFile(destination)
        val coordinator = StorageFolderMigrationCoordinator(dao, mock(), manager, settings, mock())
        whenever(dao.getAllOnce()).thenReturn(listOf(row("one", "NES/group/page.mht"), row("two", "NES/other.pdf")))
        assertTrue(runCatching { coordinator.migrate(old, newHome) {} }.isFailure)
        verify(settings, never()).setHomeFolderUri(any())
        assertEquals("GAME", guide.readText())
        val other = game("NES/other.pdf")
        assertEquals(2, coordinator.migrate(old, newHome) {})
        verify(settings).setHomeFolderUri(newHome.toString())
        assertTrue(guide.exists() && other.exists())
        assertEquals("GAME", File(destination, "NES/group/page.mht").readText())
        assertEquals("GAME", File(destination, "NES/other.pdf").readText())
    }

    @Test fun nestedHomeUsesChildDocumentIdAndNeverTheParentGrant() {
        val home = Uri.parse("content://provider/tree/card%3AGames/document/card%3AGames%2FGameTwin")
        assertEquals("card:Games/GameTwin", documentId(home))
        assertFalse(safeRelative("NES/../Switch"))
        assertFalse(safeRelative("/outside"))
    }
}
