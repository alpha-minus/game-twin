package com.twinlore.app.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.twinlore.app.R
import com.twinlore.app.domain.AppFeature
import com.twinlore.app.ui.navigation.NavigableButton
import com.twinlore.app.ui.navigation.NavigableIconButton

@Composable
internal fun FeaturePreviewButton(feature: AppFeature, iconOnly: Boolean = false) {
    val title = stringResource(R.string.feature_preview_title, stringResource(feature.label))
    var open by rememberSaveable { mutableStateOf(false) }
    if (iconOnly) {
        NavigableIconButton(
            imageVector = Icons.Default.PlayCircle,
            contentDescription = title,
            onClick = { open = true },
        )
    } else {
        NavigableButton(
            text = stringResource(R.string.feature_preview),
            onClick = { open = true },
            modifier = Modifier.semantics { contentDescription = title },
            compact = true,
        )
    }
    if (open) {
        val clip = when (feature) {
            AppFeature.GUIDES -> "preview_guides"
            AppFeature.IMAGES -> "preview_images"
            AppFeature.ACHIEVEMENTS -> "preview_achievements"
            AppFeature.CHECKLISTS -> "preview_checklists"
            AppFeature.NOTES -> "preview_notes"
            AppFeature.BROWSER -> "preview_browser"
            AppFeature.AI_ASSISTANT -> "preview_ai"
            AppFeature.SLEEP -> "preview_sleep"
            AppFeature.JOURNEY -> "preview_journey"
        }
        TutorialPlayerDialog(clip, title, onBack = { open = false })
    }
}
