package com.twinlore.app.data.library

import android.net.Uri
import com.twinlore.app.data.SettingsRepository
import com.twinlore.app.data.local.ResourceFileDao
import com.twinlore.app.data.local.VaultDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class StorageFolderMigrationCoordinatorTest {
    @get:Rule val destination = TemporaryFolder()

    @Test
    fun `a failed copy keeps the original library and an identical staged file can be reused`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val settings = SettingsRepository(context)
        settings.ensureInternalLibraryDirectory()
        settings.setHomeFolderUri(settings.internalLibraryUri.toString())
        val source = settings.internalLibraryDirectory
        val root = destination.root
        val guide = "Game/Guide group/page-1.mht"
        val image = "Game/map.png"
        write(source, guide, "local guide")
        write(source, image, "local image")
        write(root, guide, "local guide")
        write(root, image, "a different file")
        val migrator = StorageFolderMigrationCoordinator(
            mock<ResourceFileDao> { onBlocking { getAllOnce() } doReturn emptyList() },
            mock<VaultDao> { onBlocking { getAllVaults() } doReturn emptyList() },
            LibraryFolderManager(context, settings),
            settings,
            mock(),
        )

        val error = runCatching { migrator.migrate(settings.internalLibraryUri, Uri.fromFile(root)) {} }.exceptionOrNull()

        assertTrue(error is IOException)
        assertEquals(settings.internalLibraryUri.toString(), settings.homeFolderUri.first())
        assertEquals("local image", File(source, image).readText())
        assertEquals("a different file", File(root, image).readText())

        assertTrue(File(root, image).delete())
        assertEquals(2, migrator.migrate(settings.internalLibraryUri, Uri.fromFile(root)) {})

        assertEquals(Uri.fromFile(root).toString(), settings.homeFolderUri.first())
        assertEquals("local guide", File(root, guide).readText())
        assertEquals("local image", File(root, image).readText())
        assertTrue(File(source, guide).isFile)
    }

    private fun write(root: File, path: String, data: String) {
        File(root, path).apply {
            parentFile?.mkdirs()
            writeText(data)
        }
    }
}
