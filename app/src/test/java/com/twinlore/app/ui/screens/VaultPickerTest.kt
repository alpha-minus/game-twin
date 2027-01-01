package com.twinlore.app.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.twinlore.app.domain.MarkerStyle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w640dp-h320dp-land")
class VaultPickerTest {
    @get:Rule val compose = createComposeRule()

    @Test
    @Config(qualifiers = "w360dp-h640dp-port")
    fun emptyPhoneImagesCanCaptureScreenshots() {
        var screenshots = 0
        compose.setContent {
            MaterialTheme {
                VaultPickerHeader(true, true, FocusRequester(), null, {}, {}, { screenshots++ })
            }
        }
        compose.onNodeWithText("Browse images").assertIsDisplayed()
        compose.onNodeWithText("Add file").assertIsDisplayed()
        compose.onNodeWithText("Take a screenshot").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, screenshots) }
    }

    @Test
    fun compactImagePickerKeepsScreenshotAndFocusesBrowse() {
        val first = FocusRequester()
        var screenshots = 0
        compose.setContent {
            MaterialTheme {
                VaultPickerHeader(true, true, first, null, {}, {}, { screenshots++ })
            }
        }
        compose.runOnIdle { first.requestFocus() }
        compose.onNodeWithText("Browse images").assertIsDisplayed().assertIsFocused()
        compose.onNodeWithText("Add file").assertIsDisplayed()
        compose.onNodeWithText("Screenshot").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, screenshots) }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port")
    fun phoneOffersBothGuideActions() {
        var action = ""
        compose.setContent {
            MaterialTheme {
                VaultPickerHeader(false, true, FocusRequester(), null, { action = "browse" }, { action = "file" })
            }
        }
        compose.onNodeWithText("Browse guides").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("browse", action) }
        compose.onNodeWithText("Add file").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("file", action) }
        compose.onNodeWithText("Screenshot").assertDoesNotExist()
    }

    @Test
    fun firstMatchGetsFocusAndSourcesScroll() {
        val first = FocusRequester()
        compose.setContent {
            MaterialTheme {
                SourcePanel("Browse guides", {}) {
                    repeat(10) { index ->
                        VaultSourceRow(
                            label = AnnotatedString("Source $index"),
                            subtitle = AnnotatedString("Search"),
                            onClick = {},
                            focusColor = MaterialTheme.colorScheme.primary,
                            externalFocusRequester = if (index == 0) first else null,
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Source 0").assertIsFocused()
        compose.onNodeWithText("Source 9").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Close").assertIsDisplayed()
    }

    @Test
    fun markerStyleCommitsOnlyOnSelection() {
        var picked: MarkerStyle? = null
        compose.setContent {
            MaterialTheme {
                MarkerStyleSelectionDialog({ picked = it }, {}, Offset(120f, 130f), 640f, 320f, MarkerStyle.FLAG)
            }
        }
        compose.onNodeWithText("Flag").assertIsFocused()
        compose.runOnIdle { assertEquals(null, picked) }
        compose.onNodeWithText("Checkmark").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(MarkerStyle.CHECKMARK, picked) }
    }
}
