package com.twinlore.app.data

import com.twinlore.app.data.library.LibraryAutoSaveObserver
import com.twinlore.app.data.local.VaultDao
import com.twinlore.app.data.local.VaultNote
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class NotesRepositoryTest {
    @Test
    fun `rapid edits survive leaving both editors and trigger one library save`() = runTest {
        val dao = mock<VaultDao>()
        val snapshots = mock<LibraryAutoSaveObserver>()
        val notes = NotesRepository(dao, snapshots, backgroundScope)
        val a = VaultNote("a", "1234\\n", 2)
        val b = VaultNote("b", "  ", 1)
        notes.save(a.copy(body = "1"))
        notes.save(b)
        notes.save(a)
        assertEquals(a, notes.current("a")?.note)
        runCurrent()
        verify(dao).saveNote(a)
        verify(dao).saveNote(b)
        assertNull(notes.current("a"))
        advanceTimeBy(1500)
        verify(snapshots).saveAsync()
    }

    @Test
    fun `failed writes retain the draft until a retry succeeds`() = runTest {
        val dao = mock<VaultDao>()
        val notes = NotesRepository(dao, mock(), backgroundScope)
        val note = VaultNote("a", "Remember me")
        whenever(dao.saveNote(note)).thenThrow(IllegalStateException()).thenReturn(Unit)
        notes.save(note)
        runCurrent()
        assertEquals(NotesRepository.Draft(note, failed = true), notes.current("a"))
        notes.save(note)
        runCurrent()
        assertNull(notes.current("a"))
    }
}
