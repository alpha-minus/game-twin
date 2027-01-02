package com.twinlore.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.twinlore.app.data.FocusColor
import com.twinlore.app.data.ThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchColorsTest {
    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance() + 0.05f
        val y = b.luminance() + 0.05f
        return maxOf(x, y) / minOf(x, y)
    }

    @Test fun welcomeContentIsReadableAcrossPalettes() {
        for (palette in ThemePalette.values()) {
            val bg = palette.background
            val ink = launchColor(palette.foreground, bg)
            assertTrue(palette.name, contrast(ink, bg) >= 4.5f)
            assertTrue(palette.name, contrast(launchSecondary(ink, bg), bg) >= 4.5f)
            for (focus in FocusColor.values()) {
                val fill = launchColor(focus.color, bg, 3f)
                assertTrue("$palette / $focus", contrast(fill, bg) >= 3f)
                assertTrue("$palette / $focus", contrast(launchButtonInk(fill), fill) >= 4.5f)
            }
        }
    }

    @Test fun lavenderAndCharcoalKeepTheirOriginalColors() {
        val bg = ThemePalette.MIDNIGHT_CHARCOAL.background
        val fill = launchColor(FocusColor.SOFT_LAVENDER.color, bg, 3f)
        assertEquals(Color(0xFFB8A1FF), fill)
        assertEquals(Color(0xFF151020), launchButtonInk(fill))
    }

    @Test fun crimsonStaysUnchangedOnObsidian() {
        assertEquals(FocusColor.CRIMSON.color, launchColor(FocusColor.CRIMSON.color, Color.Black, 3f))
    }
}
