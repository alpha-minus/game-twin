package com.twinlore.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.twinlore.app.data.AppIcon
import com.twinlore.app.data.FocusColor
import com.twinlore.app.ui.LocalCachedFocusColor
import com.twinlore.app.ui.theme.launchColor
import com.twinlore.app.ui.theme.launchSecondary

/** Shared by the startup gate, library preload and icon previews. The caller owns timing. */
@Composable
fun LibraryPreloadSplash(
    preloadOverlayAlpha: Float,
    backdropIcon: AppIcon = AppIcon.DEFAULT,
) {
    val standard = backdropIcon == AppIcon.DEFAULT
    val palette = MaterialTheme.colorScheme
    val background = if (standard) palette.background else Color(backdropIcon.splashBgColor)
    val ink = if (standard) launchColor(palette.onBackground, background) else Color.White
    val secondary = when (backdropIcon) {
        AppIcon.DEFAULT -> launchSecondary(ink, background)
        AppIcon.GOLD -> Color(0xFFF7CE5B)
        AppIcon.CYBER -> Color(0xFF56E6F7)
        AppIcon.DEMONIC -> Color(0xFFF15A5A)
        AppIcon.ADVENTURE -> Color(0xFFEBC964)
        AppIcon.NOIR -> Color(0xFFCBD0D8)
        AppIcon.PIXEL -> Color(0xFFB2ECC6)
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().alpha(preloadOverlayAlpha).background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (!standard) SplashBackdrop(backdropIcon, Modifier.fillMaxSize())
        val compact = maxHeight < 280.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val iconSize = if (compact) 72.dp else 108.dp
            val iconModifier = Modifier.size(iconSize).clip(RoundedCornerShape(percent = 24))
            if (standard) {
                // Use the full laurel silhouette, tinted to match the library even on light palettes.
                val accent = LocalCachedFocusColor.current?.value ?: FocusColor.SOFT_LAVENDER.color
                Icon(
                    painterResource(backdropIcon.splashLogoRes),
                    contentDescription = null,
                    modifier = iconModifier,
                    tint = launchColor(accent, background, 3f),
                )
            } else {
                Image(
                    painterResource(backdropIcon.splashLogoRes),
                    contentDescription = null,
                    modifier = iconModifier,
                )
            }
            Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
            Text("Game Twin", style = MaterialTheme.typography.headlineSmall, color = ink)
            Spacer(Modifier.height(6.dp))
            Text("Loading library…", style = MaterialTheme.typography.bodyMedium, color = secondary)
        }
    }
}
