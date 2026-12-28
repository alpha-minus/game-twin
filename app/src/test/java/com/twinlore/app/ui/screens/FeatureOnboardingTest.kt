package com.twinlore.app.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FeatureOnboardingTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `Achievement education offers separate provider actions`() {
        var provider = ""
        compose.setContent {
            MaterialTheme {
                AchievementsIntro(
                    onRetroAchievementsSetup = { provider = "RA" },
                    onSteamSetup = { provider = "Steam" },
                )
            }
        }

        compose.onNodeWithText("Replay and share animated unlock timelines with a RetroAchievements account and personal API key.")
            .assertExists()
        compose.onNodeWithText("Set up RetroAchievements").performClick()
        compose.runOnIdle { assertEquals("RA", provider) }
        compose.onNodeWithText("Set up Steam").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("Steam", provider) }
    }

    @Test
    fun `AI education shows an example before opening setup`() {
        var setupOpened = false
        compose.setContent {
            MaterialTheme {
                AiAssistantIntro(onSetup = { setupOpened = true })
            }
        }

        compose.onNodeWithText("I'm stuck here. What should I do next?").assertExists()
        compose.runOnIdle { assertEquals(false, setupOpened) }
        compose.onNodeWithText("Set up AI Assistant").performClick()
        compose.runOnIdle { assertEquals(true, setupOpened) }
    }
}
