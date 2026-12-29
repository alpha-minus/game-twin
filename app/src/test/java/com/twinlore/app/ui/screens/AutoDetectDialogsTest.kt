package com.twinlore.app.ui.screens

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.twinlore.app.data.PlayHistoryScan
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
}
