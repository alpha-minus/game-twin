package com.twinlore.app.ui.fold.guide

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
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
    fun sectionDeletionRequiresExplicitConfirmation() {
        show()
        compose.onNodeWithContentDescription("Edit section Forest").performClick()
        compose.onNodeWithContentDescription("Delete").performClick()
        verify(model, never()).deleteSection(any())
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithContentDescription("Delete").performClick()
        compose.onNodeWithText("Delete").performClick()
        verify(model).deleteSection("s")
    }
}
