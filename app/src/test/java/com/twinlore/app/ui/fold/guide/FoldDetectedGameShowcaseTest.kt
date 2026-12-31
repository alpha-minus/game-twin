package com.twinlore.app.ui.fold.guide

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import com.twinlore.app.data.AppIcon
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The offer to follow a game started behind the panel: three buttons, the third only for the unlicensed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FoldDetectedGameShowcaseTest {

    @get:Rule
    val compose = createComposeRule()


    @Test
    fun `switch and stay each report once`() {
        var switched = 0
        var stayed = 0
        compose.setContent {
            FoldDetectedActions(onSwitch = { switched++ }, onDismiss = { stayed++ })
        }
        compose.onNodeWithTag("fold_detected_switch", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("fold_detected_stay", useUnmergedTree = true).performClick()
        assertEquals(1, switched)
        assertEquals(1, stayed)
    }

    @Test
    fun `free emblem opens support`() {
        var supported = 0
        compose.setContent {
            FoldDetectedEmblem(AppIcon.DEFAULT, androidx.compose.ui.graphics.Color.White, true) { supported++ }
        }
        compose.onNodeWithText("✦ Get SE", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("showcase_emblem_button", useUnmergedTree = true).performClick()
        assertEquals(1, supported)
    }

    @Test
    fun `licensed emblem has no support button`() {
        compose.setContent {
            FoldDetectedEmblem(AppIcon.DEFAULT, androidx.compose.ui.graphics.Color.White, false) {}
        }
        compose.onNodeWithText("✦ Get SE", useUnmergedTree = true).assertDoesNotExist()
    }
}
