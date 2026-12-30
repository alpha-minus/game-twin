package com.twinlore.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
    fun tapsReachEditorAndSettingsAboveInactiveBrowser() {
        val note = mutableStateOf(VaultNote("game"))
        var wantsKeyboard = false
        var browserClicks = 0
        compose.setContent {
            MaterialTheme {
                Box {
                    NotesContent(note.value, false, { note.value = it }, Modifier, { wantsKeyboard = it }, null) {
                        Text("Text options")
                    }
                    // Browser stays composed after Notes in the vault session.
                    FocusableTabContainer(isActive = false) {
                        Box(Modifier.fillMaxSize().clickable { browserClicks++ })
                    }
                }
            }
        }
        val editor = compose.onNodeWithContentDescription("Vault notes")
        editor.performTouchInput { click(Offset(3f, 3f)) }
        editor.assertIsFocused()
        compose.runOnIdle { assertTrue(wantsKeyboard) }
        editor.performTextInput("Gate 7319")
        compose.onNodeWithText("Text settings").performTouchInput { click() }
        compose.onNodeWithText("Text options").assertIsDisplayed()
        compose.runOnIdle {
            assertFalse(wantsKeyboard)
            assertEquals("Gate 7319", note.value.body)
            assertEquals(0, browserClicks)
        }
        editor.performTouchInput { click(center) }
        editor.assertIsFocused()
        compose.onNodeWithText("Text options").assertDoesNotExist()
    }
}
