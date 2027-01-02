package com.twinlore.app.ui.screens

import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertHasNoClickAction
import org.junit.Assert.assertEquals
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
import androidx.compose.ui.test.assertHasClickAction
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
    fun `empty library scan offers source rows and cancel`() {
        val scan = MutableStateFlow<PlayHistoryScan?>(null)
        val viewModel = mock<SettingsViewModel> {
            on { hasPlayHistoryStorageAccess() } doReturn false
            on { historyScanning } doReturn MutableStateFlow(false)
            on { historyScan } doReturn scan
            on { historyScanFailed } doReturn MutableStateFlow(false)
        }
        compose.setContent {
            MaterialTheme {
                val detect = rememberAutoDetectAction(
                    viewModel = viewModel,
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
        compose.onNodeWithText("Set up manually").assertDoesNotExist()
        compose.onNodeWithText("NeoStation").performScrollTo().assertHasClickAction()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("No play history found").assertDoesNotExist()
        compose.runOnIdle { verify(viewModel).dismissPlayHistoryScan() }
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
                    PlayHistorySourceStatus(
                        LastPlayedSource.COCOON, PlayHistoryConnection.Connected,
                        folderLabel = "Internal storage/Emulation/Cocoon",
                    ),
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
        compose.onNodeWithText("Cocoon").assertHasClickAction()
        compose.onNodeWithText("Internal storage/Emulation/Cocoon").assertExists()
        compose.onNodeWithText("Set up manually").assertDoesNotExist()
        compose.onNodeWithText("Needs attention").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Done").assertIsDisplayed().performClick()
    }

    @Test
    fun `failed rows route clicks and gamepad A to the selected source`() {
        val choices = mutableListOf<LastPlayedSource>()
        val sources = listOf(
            PlayHistorySourceStatus(LastPlayedSource.NEOSTATION, PlayHistoryConnection.Unavailable),
            PlayHistorySourceStatus(LastPlayedSource.RETROARCH, PlayHistoryConnection.Attention),
            PlayHistorySourceStatus(LastPlayedSource.ACHIEVEMENTS, PlayHistoryConnection.Connected),
        )
        compose.setContent {
            MaterialTheme { PlayHistoryStatuses(sources, { choices.add(it) }) }
        }
        compose.onNodeWithText("NeoStation").performClick()
        val row = compose.onNodeWithText("RetroArch")
        row.performSemanticsAction(SemanticsActions.RequestFocus)
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            row.performKeyPress(androidx.compose.ui.input.key.KeyEvent(KeyEvent(action, KeyEvent.KEYCODE_BUTTON_A)))
        }
        compose.onNodeWithText("Achievements").assertHasNoClickAction()
        compose.runOnIdle {
            assertEquals(listOf(LastPlayedSource.NEOSTATION, LastPlayedSource.RETROARCH), choices)
        }
    }

    @Test
    @Config(qualifiers = "w640dp-h320dp-land-night")
    fun `compact permission dialog keeps limited scan available and ignores a stray release`() {
        val scanning = MutableStateFlow(false)
        val failed = MutableStateFlow(false)
        val viewModel = mock<SettingsViewModel> {
            on { hasPlayHistoryStorageAccess() } doReturn false
            on { historyScanning } doReturn scanning
            on { historyScan } doReturn MutableStateFlow<PlayHistoryScan?>(null)
            on { historyScanFailed } doReturn failed
        }
        compose.setContent {
            MaterialTheme {
                val detect = rememberAutoDetectAction(viewModel)
                Button(onClick = detect) { Text("Detect") }
            }
        }
        compose.onNodeWithText("Detect").performClick()
        compose.onNodeWithText("Open Android settings").assertIsDisplayed().assertHasClickAction()
        val limited = compose.onNodeWithText("Continue without access").assertIsDisplayed()
        limited.performSemanticsAction(SemanticsActions.RequestFocus)
        fun send(action: Int) {
            limited.performKeyPress(androidx.compose.ui.input.key.KeyEvent(KeyEvent(action, KeyEvent.KEYCODE_BUTTON_A)))
        }
        send(KeyEvent.ACTION_UP)
        limited.assertIsDisplayed()
        send(KeyEvent.ACTION_DOWN)
        send(KeyEvent.ACTION_UP)
        compose.runOnIdle {
            verify(viewModel).scanPlayHistory()
            scanning.value = true
        }
        compose.onNodeWithText("Checking for play history…").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.runOnIdle {
            scanning.value = false
            failed.value = true
        }
        compose.onNodeWithText("Couldn’t check play history").assertIsDisplayed()
        compose.onNodeWithText("Scan again").assertIsDisplayed().performClick()
        compose.runOnIdle { verify(viewModel, org.mockito.kotlin.times(2)).scanPlayHistory() }
    }
}
