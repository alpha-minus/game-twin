package com.twinlore.app.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.twinlore.app.domain.AppFeature
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w360dp-h720dp-port")
class VaultToolsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun selectingToolsUpdatesPresetAndKeepsRequiredBrowserLocked() {
        var tools by mutableStateOf(AppFeature.essentials)
        compose.setContent {
            MaterialTheme {
                ToolsContent(tools, { tools = it }, {}, { feature, enabled ->
                    tools = if (enabled) tools + feature else tools - feature
                }) { Text("Preview ${it.name}") }
            }
        }
        compose.onNodeWithText("Essentials").assertIsSelected()
        compose.onNodeWithText("Full").performClick()
        compose.onNodeWithText("8 of 8 on").assertIsDisplayed()
        compose.onNodeWithText("Achievements").performClick()
        compose.onNodeWithText("Custom").assertIsSelected()
        compose.onNodeWithText("Browser").performScrollTo().assertIsNotEnabled().assertIsOn()
        compose.onNodeWithText("Preview BROWSER").assertExists()
        compose.onNodeWithText("Mark up maps and screenshots.").assertExists()
        assertEquals(AppFeature.fullExperience - AppFeature.ACHIEVEMENTS, tools)
    }

    @Test
    @Config(qualifiers = "w640dp-h320dp-land")
    fun customCanStartFromEssentialsAndScrollToSleep() {
        var restored = false
        compose.setContent {
            MaterialTheme {
                ToolsContent(AppFeature.essentials, {}, { restored = true }, { _, _ -> }) {}
            }
        }
        compose.onNodeWithText("Custom").assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithText("Sleep").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(true, restored) }
    }
}
