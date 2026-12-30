package com.twinlore.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import com.twinlore.app.ui.ThemedContent
import com.twinlore.app.data.AppFont
import com.twinlore.app.data.ThemePalette
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import com.twinlore.app.data.AppIcon
import com.twinlore.app.ui.navigation.navigationGlyph
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.twinlore.app.data.local.VaultNote
import com.twinlore.app.ui.navigation.FocusableTabContainer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class NotesContentTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun doneMovesWithKeyboardAndReleasesEditorFocus() {
        val ime = mutableStateOf(0.dp)
        compose.setContent {
            ThemedContent(ThemePalette.OBSIDIAN, AppFont.DEFAULT) {
                NotesContent(
                    VaultNote("game"), false, {}, Modifier, {}, null, 1f,
                    imeInsets = WindowInsets(bottom = ime.value),
                ) {}
            }
        }
        val editor = compose.onNodeWithContentDescription("Vault notes")
        editor.performTouchInput { click(center) }
        val done = compose.onNodeWithText("Done")
        val initial = done.getUnclippedBoundsInRoot().bottom
        compose.runOnIdle { ime.value = 120.dp }
        done.assertIsDisplayed()
        val raised = done.getUnclippedBoundsInRoot()
        assertEquals(120f, (initial - raised.bottom).value, 1f)
        assertTrue(editor.getUnclippedBoundsInRoot().bottom <= raised.top)
        done.performTouchInput { click() }
        editor.assertIsNotFocused()
        done.assertDoesNotExist()
    }

    @Test
    fun guideHandleScrubsLongNotes() {
        val note = VaultNote("game", (1..200).joinToString("\n") { "Line $it" })
        compose.setContent {
            ThemedContent(ThemePalette.OBSIDIAN, AppFont.DEFAULT) {
                NotesContent(note, false, { fail("Scrolling edited the note") }, Modifier, {}, null, 1f) {}
            }
        }
        val handle = compose.onNodeWithContentDescription("Drag to scrub")
        handle.assertDoesNotExist()
        val scroll = compose.onNode(hasScrollAction())
        scroll.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        compose.mainClock.advanceTimeBy(500)
        val range = scroll.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        val before = range.value()
        handle.assertIsDisplayed().performTouchInput {
            swipe(center, center + Offset(0f, 160f), durationMillis = 300)
        }
        compose.runOnIdle { assertTrue(range.value() > before) }
    }

    @Test
    fun editorClearsStatusIconsWithoutAddingTheirHeightTwice() {
        val bar = mutableStateOf(64.dp)
        compose.setContent {
            ThemedContent(ThemePalette.OBSIDIAN, AppFont.PIXEL) {
                NotesContent(
                    VaultNote("game", "First line"), false, {},
                    Modifier.notesTopInset(bar.value, WindowInsets(top = 24.dp)), {}, null, 1f,
                ) {}
            }
        }
        val editor = compose.onNodeWithContentDescription("Vault notes")
        editor.assertTopPositionInRootIsEqualTo(64.dp)
        compose.runOnIdle { bar.value = 0.dp }
        editor.assertTopPositionInRootIsEqualTo(24.dp)
    }

    @Test
    fun pixelAppIconSwitchesAllVaultAndOverlayButtonsIndependentlyOfFont() {
        val pixel = mutableStateOf(false)
        val icons = Icons.Default.run {
            listOf(ArrowBack, MenuBook, Map, Image, EmojiEvents, Checklist, Edit, Language,
                AutoAwesome, Bedtime, MoreHoriz, Settings, SwapVert, PictureInPictureAlt, PushPin)
        }
        var names = emptyList<String>()
        compose.setContent {
            ThemedContent(
                ThemePalette.OBSIDIAN,
                if (pixel.value) AppFont.DEFAULT else AppFont.PIXEL,
                appIcon = if (pixel.value) AppIcon.PIXEL else AppIcon.DEFAULT,
            ) {
                names = icons.map { navigationGlyph(it).name }
            }
        }
        compose.runOnIdle {
            assertEquals(icons.map { it.name }, names)
            pixel.value = true
        }
        compose.runOnIdle {
            assertTrue(names.all { it.startsWith("Pixel") })
            assertTrue("PixelNotes" in names)
            assertEquals(icons.size, names.distinct().size)
        }
    }

    @Test
    fun tapsReachEditorAboveInactiveBrowser() {
        val note = mutableStateOf(VaultNote("game"))
        var wantsKeyboard = false
        var browserClicks = 0
        var savedZoom = 1f
        compose.setContent {
            ThemedContent(ThemePalette.OBSIDIAN, AppFont.DEFAULT) {
                Box {
                    NotesContent(note.value, false, { note.value = it }, Modifier, { wantsKeyboard = it }, null, 1f) { savedZoom = it }
                    // Browser stays composed after Notes in the vault session.
                    FocusableTabContainer(isActive = false) {
                        Box(Modifier.fillMaxSize().clickable { browserClicks++ })
                    }
                }
            }
        }
        val editor = compose.onNodeWithContentDescription("Vault notes")
        editor.performTouchInput {
            down(0, centerLeft + Offset(width * 0.35f, 0f))
            down(1, centerLeft + Offset(width * 0.65f, 0f))
            updatePointerTo(0, centerLeft + Offset(width * 0.2f, 0f))
            updatePointerTo(1, centerLeft + Offset(width * 0.8f, 0f))
            move()
            up(1)
            up(0)
        }
        compose.runOnIdle {
            assertEquals(2f, savedZoom, 0.01f)
            assertFalse(wantsKeyboard)
        }
        editor.performTouchInput {
            down(0, centerLeft + Offset(width * 0.2f, 0f))
            down(1, centerLeft + Offset(width * 0.8f, 0f))
            updatePointerTo(0, centerLeft + Offset(width * 0.35f, 0f))
            updatePointerTo(1, centerLeft + Offset(width * 0.65f, 0f))
            move()
            up(1)
            up(0)
        }
        compose.runOnIdle { assertEquals(1f, savedZoom, 0.01f) }
        editor.performTouchInput { click(Offset(3f, 3f)) }
        editor.assertIsFocused()
        compose.runOnIdle { assertTrue(wantsKeyboard) }
        editor.performTextInput("Gate 7319")
        compose.onNodeWithText("Text settings").assertDoesNotExist()
        compose.onNodeWithText("Done").performTouchInput { click() }
        compose.runOnIdle {
            assertFalse(wantsKeyboard)
            assertEquals("Gate 7319", note.value.body)
            assertEquals(0, browserClicks)
        }
        editor.performTouchInput { click(center) }
        editor.assertIsFocused()
    }
}
