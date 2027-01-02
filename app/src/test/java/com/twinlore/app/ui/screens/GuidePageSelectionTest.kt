package com.twinlore.app.ui.screens

import com.twinlore.app.data.library.TocEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class GuidePageSelectionTest {
    private val entries = listOf(
        TocEntry("Start", "a", "#start"),
        TocEntry("Town", "b", null),
        TocEntry("Boss", "a", "#boss"),
        TocEntry("Page 3", "c", null, synthetic = true)
    )

    @Test fun onePageKeepsAllItsAnchors() {
        assertEquals(listOf(entries[0], entries[2]), entries.forGuidePages(setOf("a")))
    }

    @Test fun selectingInReversePreservesGuideOrderAndSyntheticPages() {
        assertEquals(entries, entries.forGuidePages(setOf("c", "b", "a")))
    }

    @Test fun deselectingAllLeavesNoSaveTargets() {
        assertEquals(emptyList<TocEntry>(), entries.forGuidePages(emptySet()))
    }
}
