package com.twinlore.app.ui.screens.guide

import org.junit.Assert.*
import org.junit.Test

class CbzReaderStateTest {
    @Test fun previewDoesNotLoadPagesUntilRelease() {
        val reader = CbzReaderState(200, 15)
        reader.seek(89.6f)
        assertFalse(reader.canAutoHide)
        assertEquals(90, reader.preview)
        assertEquals(15, reader.page)
        reader.finishSeek()
        assertTrue(reader.canAutoHide)
        assertEquals(90, reader.page)
    }

    @Test fun onlyValidPageNumbersCanBeSubmitted() {
        val reader = CbzReaderState(23, 1)
        reader.showPanel(CbzPanel.Jump)
        assertFalse(reader.canAutoHide)
        listOf("", "0", "-1", "24", "123456789012345").forEach {
            assertNull(reader.jumpTarget(it))
        }
        reader.navigate(requireNotNull(reader.jumpTarget("23")))
        assertEquals(23, reader.page)
        assertNull(reader.panel)
        assertTrue(reader.canAutoHide)
    }

    @Test fun selectingBookmarkDismissesPanelAndRestartsTimerEvenOnSamePage() {
        val reader = CbzReaderState(80, 10)
        reader.showPanel(CbzPanel.Bookmarks)
        assertFalse(reader.canAutoHide)
        val before = reader.interaction
        reader.navigate(10)
        assertTrue(reader.canAutoHide)
        assertTrue(reader.interaction > before)
    }

    @Test fun horizontalSwipesTurnOnePageAndStopAtEachEnd() {
        val reader = CbzReaderState(2, 1)
        assertFalse(reader.swipe(90f, 0f, 48f))
        assertTrue(reader.swipe(-180f, 10f, 48f))
        assertEquals(2, reader.page)
        assertFalse(reader.swipe(-70f, 0f, 48f))
        assertTrue(reader.swipe(60f, -10f, 48f))
        assertEquals(1, reader.page)
    }

    @Test fun shortDragsDiagonalGesturesAndOpenControlsDoNotTurnPages() {
        val reader = CbzReaderState(4, 2)
        assertFalse(reader.swipe(40f, 0f, 48f))
        assertFalse(reader.swipe(-60f, 50f, 48f))
        reader.seek(3f)
        assertFalse(reader.swipe(-60f, 0f, 48f))
        reader.showPanel(CbzPanel.Bookmarks)
        assertFalse(reader.swipe(-60f, 0f, 48f))
        assertEquals(2, reader.page)
    }

    @Test fun restoreAndArrowsRespectArchiveBounds() {
        val reader = CbzReaderState(3, 40)
        assertEquals(3, reader.page)
        reader.navigate(4)
        assertEquals(3, reader.page)
        reader.navigate(1)
        reader.navigate(0)
        assertEquals(1, reader.page)
        val single = CbzReaderState(1, 0)
        single.seek(2f)
        assertNull(single.seeking)
        assertEquals(1, single.page)
    }
}
