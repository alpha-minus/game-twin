package com.twinlore.app.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.twinlore.app.R
import com.twinlore.app.data.AppFont
import com.twinlore.app.ui.ThemedContent
import com.twinlore.app.ui.screens.checklist.ChecklistEmptyStateCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FeatureOnboardingTest {
    @get:Rule val compose = createComposeRule()

    @Test
    @Config(qualifiers = "w600dp-h480dp-land-xhdpi")
    fun `landscape tour puts controls below the video and reveals Back on tap`() {
        var dismissed = false
        val resources = RuntimeEnvironment.getApplication().resources
        val essentials = resources.getString(R.string.tour_essentials)
        val fullFeatures = resources.getString(R.string.tour_full_features)
        compose.setContent {
            ThemedContent(paletteSelection = null, appFont = AppFont.DEFAULT) {
                TourDialog { dismissed = true }
            }
        }
        compose.onNodeWithText(essentials).assertExists()
        compose.onNodeWithText(fullFeatures).performScrollTo().performClick()
        val stage = compose.onNodeWithTag("tutorial_video_surface")
        val stageBounds = stage.getUnclippedBoundsInRoot()
        val timeline = compose.onNodeWithTag("tutorial_video_timeline")
        assertTrue(timeline.getUnclippedBoundsInRoot().top >= stageBounds.bottom)
        val skip = compose.onNodeWithText(resources.getString(R.string.tour_skip))
        assertTrue(skip.getUnclippedBoundsInRoot().top >= stageBounds.bottom)
        val back = compose.onNodeWithContentDescription(resources.getString(R.string.feature_back))
        back.assertDoesNotExist()
        stage.performTouchInput { click(Offset(width * 0.1f, height * 0.5f)) }
        val backBounds = back.getUnclippedBoundsInRoot()
        assertTrue(backBounds.top in stageBounds.top..stageBounds.top + 8.dp)
        assertTrue(backBounds.left in stageBounds.left..stageBounds.left + 8.dp)
        back.performClick()
        compose.onNodeWithText(essentials).assertExists()
        compose.onNodeWithText("Skip tour").performClick()
        compose.runOnIdle { assertEquals(true, dismissed) }
    }

    @Test
    fun `empty Achievements offers a preview and separate provider actions`() {
        var provider = ""
        compose.setContent {
            ThemedContent(paletteSelection = null, appFont = AppFont.DEFAULT) {
                AchievementsIntro(
                    onRetroAchievementsSetup = { provider = "RA" },
                    onSteamSetup = { provider = "Steam" },
                )
            }
        }

        compose.onNodeWithContentDescription("Achievements preview").assertExists()
        compose.onNodeWithText("Set up RetroAchievements").performClick()
        compose.runOnIdle { assertEquals("RA", provider) }
        compose.onNodeWithText("Set up Steam").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("Steam", provider) }
    }

    @Test
    @Config(qualifiers = "w600dp-h480dp-land-xhdpi")
    fun `empty AI offers a preview and keeps the key notice visible`() {
        var setupOpened = false
        compose.setContent {
            ThemedContent(paletteSelection = null, appFont = AppFont.DEFAULT) {
                AiAssistantIntro(onSetup = { setupOpened = true })
            }
        }

        compose.onNodeWithText("A Google Gemini API key is required. Google usage charges may apply.").assertExists()
        compose.onNodeWithContentDescription("AI Assistant preview").performClick()
        closePreviewFromVideo()
        compose.runOnIdle { assertEquals(false, setupOpened) }
        compose.onNodeWithText("Set up AI Assistant").performClick()
        compose.runOnIdle { assertEquals(true, setupOpened) }
    }

    @Test
    fun `empty Checklists offers the preview alongside Add section`() {
        var addingSection = false
        compose.setContent {
            ThemedContent(paletteSelection = null, appFont = AppFont.DEFAULT) {
                ChecklistEmptyStateCard(
                    onAddSection = { addingSection = true },
                    onPaste = {},
                    onBrowse = {},
                    onAiPrompt = {},
                )
            }
        }

        compose.onNodeWithContentDescription("Checklists preview").performClick()
        closePreviewFromVideo()
        compose.runOnIdle { assertEquals(false, addingSection) }
        compose.onNodeWithText("Add section").performClick()
        compose.runOnIdle { assertEquals(true, addingSection) }
    }

    private fun closePreviewFromVideo() {
        val stage = compose.onNodeWithTag("tutorial_video_surface")
        val stageBounds = stage.getUnclippedBoundsInRoot()
        val timeline = compose.onNodeWithTag("tutorial_video_timeline")
        assertTrue(timeline.getUnclippedBoundsInRoot().top >= stageBounds.bottom)
        compose.onNodeWithText("Pause").assertDoesNotExist()
        val back = compose.onNodeWithContentDescription("Back")
        back.assertDoesNotExist()
        stage.performTouchInput { click(Offset(width * 0.1f, height * 0.5f)) }
        val backBounds = back.getUnclippedBoundsInRoot()
        assertTrue(backBounds.top in stageBounds.top..stageBounds.top + 8.dp)
        assertTrue(backBounds.left in stageBounds.left..stageBounds.left + 8.dp)
        back.performClick()
        stage.assertDoesNotExist()
    }
}
