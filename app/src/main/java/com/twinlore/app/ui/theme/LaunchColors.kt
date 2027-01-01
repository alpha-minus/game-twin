package com.twinlore.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.twinlore.app.data.FocusColor
import com.twinlore.app.data.ThemePalette

/** Preserve the configured hue where possible, including on user-selected light palettes. */
internal fun launchColor(preferred: Color, background: Color, minimum: Float = 4.5f): Color {
    val base = background.luminance() + 0.05f
    fun sufficient(candidate: Color): Boolean {
        val value = candidate.luminance() + 0.05f
        return maxOf(value, base) / minOf(value, base) >= minimum
    }
    val start = preferred.compositeOver(background)
    if (sufficient(start)) return start
    val target = contrastingInk(background)
    for (step in 1..16) {
        val adjusted = lerp(start, target, step / 16f)
        if (sufficient(adjusted)) return adjusted
    }
    return target
}

/** Use the brand ink on lavender and the higher-contrast neutral on other fills. */
internal fun launchButtonInk(fill: Color): Color =
    if (fill == FocusColor.SOFT_LAVENDER.color) Color(0xFF151020) else contrastingInk(fill)

internal fun launchSecondary(ink: Color, background: Color): Color =
    if (background == ThemePalette.MIDNIGHT_CHARCOAL.background) Color(0xFFAAA8B5)
    else launchColor(ink.copy(alpha = 0.72f), background)

private fun contrastingInk(fill: Color): Color {
    val base = fill.luminance() + 0.05f
    return if (base / 0.05f >= 1.05f / base) Color.Black else Color.White
}
