package com.twinlore.app.ui.screens

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.twinlore.app.data.LastPlayedSource
import com.twinlore.app.data.PlayHistoryConnection
import com.twinlore.app.data.PlayHistoryScan
import com.twinlore.app.data.PlayHistorySourceStatus
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AutoDetectDialogsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `detecting from the library offers the scan before manual setup`() {
        val scan = MutableStateFlow<PlayHistoryScan?>(null)
        val viewModel = mock<SettingsViewModel> {
            on { hasPlayHistoryStorageAccess() } doReturn false
            on { historyScanning } doReturn MutableStateFlow(false)
            on { historyScan } doReturn scan
            on { historyScanFailed } doReturn MutableStateFlow(false)
        }
        var manualSetup = false
        compose.setContent {
            MaterialTheme {
                val detect = rememberAutoDetectAction(
                    viewModel = viewModel,
                    onManualSetup = { manualSetup = true },
                )
                Button(onClick = detect) { Text("Detect last played game") }
            }
        }

        compose.onNodeWithText("Detect last played game").performClick()
        compose.onNodeWithText("Find play history on this device").assertExists()
        compose.onNodeWithText("Continue without access").performClick()
        compose.runOnIdle {
            verify(viewModel).scanPlayHistory()
            scan.value = PlayHistoryScan(sources = emptyList(), limitedStorage = true)
        }

        compose.onNodeWithText("No play history found").assertExists()
        compose.runOnIdle { assertFalse(manualSetup) }
        compose.onNodeWithText("Set up manually").performClick()
        compose.runOnIdle {
            assertTrue(manualSetup)
            verify(viewModel).useManualPlayHistory()
        }
    }
    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun `mixed results keep text labels and actions available on a narrow screen`() {
        val scan = MutableStateFlow<PlayHistoryScan?>(null)
        val viewModel = mock<SettingsViewModel> {
            on { hasPlayHistoryStorageAccess() } doReturn true
            on { historyScanning } doReturn MutableStateFlow(false)
            on { historyScan } doReturn scan
            on { historyScanFailed } doReturn MutableStateFlow(false)
        }
        compose.setContent {
            MaterialTheme {
                val detect = rememberAutoDetectAction(viewModel)
                Button(onClick = detect) { Text("Auto Detect") }
            }
        }

        compose.onNodeWithText("Auto Detect").performClick()
        compose.runOnIdle {
            scan.value = PlayHistoryScan(
                sources = listOf(
                    PlayHistorySourceStatus(LastPlayedSource.ES_DE, PlayHistoryConnection.Waiting, "Launch a game in ES-DE."),
                    PlayHistorySourceStatus(LastPlayedSource.COCOON, PlayHistoryConnection.Connected),
                    PlayHistorySourceStatus(LastPlayedSource.RETROARCH, PlayHistoryConnection.Attention, "Check RetroArch history."),
                ),
                lastPlayed = "Metroid - Zero Mission",
            )
        }

        compose.onNodeWithText("Auto Detect is ready").assertIsDisplayed()
        compose.onNodeWithText("Last played").assertIsDisplayed()
        compose.onNodeWithText("Metroid - Zero Mission").assertIsDisplayed()
        compose.onNodeWithText("Waiting for first launch").assertExists()
        compose.onNodeWithText("Connected").assertExists()
        compose.onNodeWithText("Needs attention").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Done").assertIsDisplayed().performClick()
    }

}
