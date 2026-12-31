package com.twinlore.app.ui.screens

import android.widget.VideoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.twinlore.app.R
import com.twinlore.app.domain.AppFeature
import com.twinlore.app.ui.LocalThemePalette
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
        FeaturePreviewDialog(title, feature, onDismiss = { open = false })
    }
}

@Composable
private fun FeaturePreviewDialog(title: String, feature: AppFeature, onDismiss: () -> Unit) {
    var playing by rememberSaveable { mutableStateOf(true) }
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
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.90f),
            shape = MaterialTheme.shapes.large,
            color = LocalThemePalette.current.background,
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
                val controls: @Composable () -> Unit = {
                    NavigableButton(
                        text = stringResource(if (playing) R.string.feature_preview_pause else R.string.feature_preview_play),
                        onClick = { playing = !playing },
                        compact = true,
                    )
                    NavigableButton(
                        text = stringResource(R.string.feature_preview_close),
                        onClick = onDismiss,
                        compact = true,
                    )
                }
                // Keep the entire vault visible, including the bottom navigation on short handheld screens.
                if (maxWidth > maxHeight) {
                    val panelWidth = minOf(220.dp, maxWidth * 0.35f)
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        PreviewVideo(clip, playing, Modifier.weight(1f).fillMaxHeight())
                        Column(
                            Modifier.width(panelWidth).verticalScroll(rememberScrollState()).padding(start = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            FeatureBody(stringResource(feature.description))
                            controls()
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        FeatureBody(stringResource(feature.description))
                        PreviewVideo(clip, playing, Modifier.weight(1f).fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
                            controls()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewVideo(resource: String, playing: Boolean, modifier: Modifier) {
    var failed by rememberSaveable { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (failed) {
            Text(stringResource(R.string.feature_preview_error))
        } else {
            TutorialVideo(resource) { file ->
                AndroidView(
                    factory = { context ->
                        VideoView(context).apply {
                            setOnPreparedListener { it.isLooping = true }
                            setOnErrorListener { _, _, _ -> failed = true; true }
                            setVideoPath(file.absolutePath)
                        }
                    },
                    update = { video -> if (playing) video.start() else video.pause() },
                    onRelease = VideoView::stopPlayback,
                    modifier = Modifier.aspectRatio(10f / 9f),
                )
            }
        }
    }
}
