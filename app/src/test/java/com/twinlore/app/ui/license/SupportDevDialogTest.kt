package com.twinlore.app.ui.license

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.twinlore.app.data.AppIcon
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SupportDevDialogTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `explains the one-time purchase and opens the store on request`() {
        var purchases = 0
        compose.setContent {
            SupportDevDialog(onSupport = { purchases++ }, onDismiss = {})
        }
        compose.onNodeWithText("one-time Special Edition purchase", substring = true).assertExists()
        compose.onNodeWithText("Thank you for your support! - Mert").assertExists()
        compose.onNodeWithText("✦ Get SE").performClick()
        assertEquals(1, purchases)
    }

    @Test
    @Config(qualifiers = "w600dp-h320dp-land-xhdpi")
    fun `short landscape with large text keeps the message reachable and actions visible`() {
        var dismissed = false
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale = 1.5f)
            CompositionLocalProvider(LocalDensity provides density) {
                SupportDevDialog(onSupport = {}, onDismiss = { dismissed = true }, isFinal = true, onIconTap = {})
            }
        }
        compose.onNodeWithText("✦ Get SE").assertIsDisplayed()
        compose.onNodeWithText("Thank you for your support! - Mert").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("support_dialog_final_line").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Later").assertIsDisplayed().performClick()
        assertEquals(true, dismissed)
    }

    @Test
    fun `shows one tile per supporter icon and taps report the icon`() {
        var tapped: AppIcon? = null
        compose.setContent {
            SupportDevDialog(onSupport = {}, onDismiss = {}, onIconTap = { tapped = it })
        }
        compose.onNodeWithTag("support_dialog_icon_gold", useUnmergedTree = true).performClick()
        assertEquals(AppIcon.GOLD, tapped)
        compose.onNodeWithTag("support_dialog_icon_noire", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `final line only appears on the final prompt`() {
        compose.setContent {
            SupportDevDialog(onSupport = {}, onDismiss = {}, isFinal = false)
        }
        compose.onNodeWithTag("support_dialog_final_line", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `final prompt carries the farewell line`() {
        compose.setContent {
            SupportDevDialog(onSupport = {}, onDismiss = {}, isFinal = true)
        }
        compose.onNodeWithTag("support_dialog_final_line", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }
}
