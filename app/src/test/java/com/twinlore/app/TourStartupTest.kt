package com.twinlore.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w600dp-h480dp-land-night-xhdpi")
class TourStartupTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `cold start shows tour and skipping restores the library without crashing`() {
        // Exercise the real prompt collectors as DataStore changes the initial pending state.
        val title = compose.activity.getString(R.string.tour_welcome)
        val skip = compose.activity.getString(R.string.tour_skip)
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(title).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.tour_intro)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.tour_advanced_soon))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(skip).performScrollTo().performClick()
        compose.onNodeWithText(title).assertDoesNotExist()
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithText("Detect last played game").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
