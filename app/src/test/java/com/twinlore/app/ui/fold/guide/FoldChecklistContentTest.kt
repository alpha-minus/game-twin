package com.twinlore.app.ui.fold.guide

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.twinlore.app.domain.ChecklistItem
import com.twinlore.app.domain.ChecklistSection
import com.twinlore.app.domain.ChecklistTab
import com.twinlore.app.ui.screens.ChecklistViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FoldChecklistContentTest {
    @get:Rule val compose = createComposeRule()

    private val tab = ChecklistTab("t", "v", "Journey", 2, 0, 0, 0)
    private val section = ChecklistSection("s", "v", "t", "Forest", true, 0, 0, 0)
    private val item = ChecklistItem("i", "v", "", "s", "Find key", false, 0, 0, 0)
    private val groups = MutableStateFlow(listOf(ChecklistViewModel.SectionWithItems(section, listOf(item))))
    private val progress = MutableStateFlow(mapOf("t" to (0 to 1)))
    private val hidden = MutableStateFlow(false)
    private val active = mutableStateOf(true)
    private var keyboard = false
    private val model = mock<ChecklistViewModel> {
        on { tabs } doReturn MutableStateFlow(listOf(tab))
        on { activeTabId } doReturn MutableStateFlow(tab.id)
        on { sectionsWithItems } doReturn groups
        on { completionByTabId } doReturn progress
        on { hideCompleted } doReturn hidden
    }

    private fun show() {
        compose.setContent {
            MaterialTheme { ChecklistPanel(model, active.value, { keyboard = it }) }
        }
    }

    @Test
    fun mixedSectionsCollapseThenExpandTogether() {
        val closed = section.copy(id = "s2", name = "Cave", expanded = false)
        groups.value += ChecklistViewModel.SectionWithItems(closed, emptyList())
        doAnswer {
            val expand = groups.value.none { it.section.expanded }
            groups.value = groups.value.map { it.copy(section = it.section.copy(expanded = expand)) }
        }.whenever(model).toggleAllSectionsExpanded()
        show()
        compose.onNodeWithContentDescription("Collapse all").performClick()
        verify(model).toggleAllSectionsExpanded()
        // LazyColumn can retain the collapsed row for reuse off screen.
        compose.onAllNodesWithContentDescription("Expand section").assertCountEquals(2)
        compose.onNodeWithText("Find key").assertIsNotDisplayed()
        compose.onNodeWithContentDescription("Expand all").performClick()
        compose.onAllNodesWithContentDescription("Collapse section").assertCountEquals(2)
        compose.onNodeWithText("Find key").assertIsDisplayed()
        verify(model, times(2)).toggleAllSectionsExpanded()
    }

    @Test
    fun draggingGripReordersVisibleItemsWithoutMovingHiddenOnes() {
        val done = item.copy(id = "done", title = "Collect map", completed = true)
        val second = item.copy(id = "j", title = "Open gate")
        groups.value = listOf(ChecklistViewModel.SectionWithItems(section, listOf(item, done, second)))
        hidden.value = true
        show()
        val grip = compose.onNodeWithContentDescription("Reorder Find key")
        val distance = compose.onNodeWithContentDescription("Reorder Open gate")
            .fetchSemanticsNode().boundsInRoot.center.y - grip.fetchSemanticsNode().boundsInRoot.center.y
        grip.performTouchInput {
            down(center)
            advanceEventTime(700)
            moveBy(Offset(0f, distance + 2f))
            up()
        }
        verify(model).reorderItems("s", listOf("j", "done", "i"))
        verify(model, never()).toggleItem(any())
        val firstY = compose.onNodeWithText("Open gate").fetchSemanticsNode().boundsInRoot.top
        assertTrue(firstY < compose.onNodeWithText("Find key").fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun cancellingDragDoesNotWriteOrToggle() {
        val second = item.copy(id = "j", title = "Open gate")
        groups.value = listOf(ChecklistViewModel.SectionWithItems(section, listOf(item, second)))
        show()
        compose.onNodeWithContentDescription("Reorder Open gate").performTouchInput {
            down(center)
            advanceEventTime(700)
            moveBy(Offset(0f, -height.toFloat()))
            cancel()
        }
        compose.waitForIdle()
        verify(model, never()).reorderItems(any(), any())
        verify(model, never()).toggleItem(any())
    }

    @Test
    fun tappingTitleTogglesItemAndFilteringPreservesProgress() {
        show()
        compose.onNodeWithText("Find key").performClick()
        verify(model).toggleItem("i")
        groups.value = listOf(ChecklistViewModel.SectionWithItems(section, listOf(item.copy(completed = true))))
        progress.value = mapOf("t" to (1 to 1))
        hidden.value = true
        compose.onNodeWithText("No unfinished items").assertExists()
        compose.onNodeWithText("1/1").assertExists()
        compose.onNodeWithText("Show all").performClick()
        verify(model).toggleHideCompleted()
    }

    @Test
    fun newSectionOpensItsFirstItemAndReleasesKeyboardWhenLeaving() {
        groups.value = emptyList()
        doAnswer { invocation ->
            groups.value = listOf(ChecklistViewModel.SectionWithItems(section, emptyList()))
            invocation.getArgument<(String) -> Unit>(1)("s")
        }.whenever(model).createSection(eq("Forest"), any())
        show()
        compose.onNodeWithText("Add section").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Forest")
        compose.onNodeWithContentDescription("Done").performClick()
        compose.onNodeWithText("New item").assertExists()
        compose.runOnIdle { assertTrue(keyboard); active.value = false }
        compose.runOnIdle { assertFalse(keyboard); active.value = true }
        compose.onNode(hasSetTextAction()).performTextInput(" Find key ")
        compose.onNodeWithContentDescription("Done").performClick()
        verify(model).addItem(eq("s"), eq("Find key"), any())
    }

    @Test
    fun dragMovesWholeSectionsWithoutChangingExpansionOrHiddenPositions() {
        val cave = section.copy(id = "c", name = "Cave", expanded = false)
        val done = section.copy(id = "h", name = "Hidden")
        groups.value += listOf(
            ChecklistViewModel.SectionWithItems(done, listOf(item.copy(id = "x", sectionId = "h", completed = true))),
            ChecklistViewModel.SectionWithItems(cave, listOf(item.copy(id = "j", sectionId = "c", title = "Open gate"))),
        )
        hidden.value = true
        show()
        val forestGrip = compose.onNodeWithContentDescription("Reorder section Forest")
        val caveGrip = compose.onNodeWithContentDescription("Reorder section Cave")
        val distance = caveGrip.fetchSemanticsNode().boundsInRoot.center.y -
            forestGrip.fetchSemanticsNode().boundsInRoot.center.y
        forestGrip.performTouchInput {
            down(center)
            advanceEventTime(700)
            moveBy(Offset(0f, distance))
            up()
        }
        verify(model).reorderSections(listOf("c", "h", "s"))
        verify(model, never()).reorderItems(any(), any())
        verify(model, never()).toggleSectionExpanded(any())
        verify(model, never()).toggleAllSectionsExpanded()
        assertTrue(caveGrip.fetchSemanticsNode().boundsInRoot.top < forestGrip.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("Find key").assertIsDisplayed()
        compose.onNodeWithText("Open gate").assertDoesNotExist()
    }

    @Test
    fun sectionMenuMovesToTopAndOmitsBrowserAndEmptyConversion() {
        val cave = section.copy(id = "c", name = "Cave")
        groups.value += ChecklistViewModel.SectionWithItems(cave, emptyList())
        show()
        compose.onNodeWithContentDescription("Section actions for Cave").performClick()
        compose.onNodeWithText("Search the web").assertDoesNotExist()
        compose.onNodeWithText("Convert items to sections").assertDoesNotExist()
        compose.onNodeWithText("Move to top").performClick()
        verify(model).reorderSections(listOf("c", "s"))
    }

    @Test
    fun renameFromSectionMenuUsesInlineEditor() {
        show()
        compose.onNodeWithContentDescription("Section actions for Forest").performClick()
        compose.onNodeWithText("Rename section").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Woods")
        compose.onNodeWithContentDescription("Done").performClick()
        verify(model).renameSection("s", "Woods")
    }

    @Test
    fun conversionRequiresConfirmation() {
        show()
        compose.onNodeWithContentDescription("Section actions for Forest").performClick()
        compose.onNodeWithText("Convert items to sections").performClick()
        verify(model, never()).promoteItemsToSections(any())
        compose.onNodeWithText("Convert").performClick()
        verify(model).promoteItemsToSections("s")
    }

    @Test
    fun sectionDeletionRequiresExplicitConfirmation() {
        show()
        compose.onNodeWithContentDescription("Section actions for Forest").performClick()
        compose.onNodeWithText("Delete section").performClick()
        verify(model, never()).deleteSection(any())
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Delete section").performClick()
        compose.onNodeWithText("Delete").performClick()
        verify(model).deleteSection("s")
    }
}
