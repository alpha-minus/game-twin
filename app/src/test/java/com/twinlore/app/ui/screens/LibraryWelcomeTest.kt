package com.twinlore.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.twinlore.app.data.AppIcon
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.twinlore.app.data.FocusColor
import com.twinlore.app.ui.components.LibraryPreloadSplash
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w640dp-h320dp-land")
class LibraryWelcomeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun detectActionCanCancelWithoutOpeningADialog() {
        val busy = mutableStateOf(false)
        compose.setContent {
            LibraryEmptyState(
                onAddVault = {},
                onDetectLastPlayed = { busy.value = !busy.value },
                detecting = busy.value,
            )
        }
        compose.onNodeWithText("Detect last played game").performClick()
        compose.onNodeWithText("Cancel detection").assertIsDisplayed().performClick()
        compose.onNodeWithText("Detect last played game").assertIsDisplayed()
    }

    @Test fun everySplashNamesTheAppAndLibrary() {
        val selected = mutableStateOf(AppIcon.DEFAULT)
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LibraryPreloadSplash(preloadOverlayAlpha = 1f, backdropIcon = selected.value)
            }
        }
        AppIcon.entries.forEach { icon ->
            compose.runOnIdle { selected.value = icon }
            compose.onNodeWithText("Game Twin").assertIsDisplayed()
            compose.onNodeWithText("Loading library…").assertIsDisplayed()
        }
    }

    @Test fun bothActionsRemainAvailableInCompactLandscape() {
        val actions = mutableListOf<String>()
        compose.setContent {
            Box(Modifier.size(480.dp, 240.dp)) {
                LibraryEmptyState(
                    onAddVault = { actions.add("manual") },
                    onDetectLastPlayed = { actions.add("detect") },
                    focusColor = FocusColor.SOFT_LAVENDER.color,
                )
            }
        }
        compose.onNodeWithText("Add your first game").assertIsDisplayed()
        compose.onNodeWithText("Access guides, maps and more.").assertIsDisplayed()
        compose.onNodeWithText("Detect last played game").assertIsDisplayed().performClick()
        compose.onNodeWithText("Add a game manually").assertIsDisplayed().performClick()
        assertEquals(listOf("detect", "manual"), actions)
    }
}
