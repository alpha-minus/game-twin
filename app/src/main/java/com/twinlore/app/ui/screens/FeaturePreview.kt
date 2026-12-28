package com.twinlore.app.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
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

private sealed interface PreviewMedia {
    class Clip(@RawRes val resource: Int) : PreviewMedia
    class Captures(@DrawableRes vararg val images: Int) : PreviewMedia
}

@Composable
internal fun FeaturePreviewButton(feature: AppFeature) {
    if (feature == AppFeature.BROWSER) return
    val title = stringResource(R.string.feature_preview_title, stringResource(feature.label))
    var open by rememberSaveable { mutableStateOf(false) }
    NavigableButton(
        text = stringResource(R.string.feature_preview),
        onClick = { open = true },
        modifier = Modifier.semantics { contentDescription = title },
        compact = true,
    )
    if (open) {
        // Original Game Twin release captures from 0.4.0, 0.6.0, 0.7.0, 0.12.0, and 1.0.0.
        val media = when (feature) {
            AppFeature.GUIDES -> PreviewMedia.Clip(R.raw.preview_code_wheel)
            AppFeature.IMAGES -> PreviewMedia.Captures(R.drawable.preview_images)
            AppFeature.ACHIEVEMENTS -> PreviewMedia.Clip(R.raw.preview_retroachievements)
            AppFeature.CHECKLISTS -> PreviewMedia.Captures(R.drawable.preview_checklist)
            AppFeature.AI_ASSISTANT -> PreviewMedia.Captures(R.drawable.preview_ai)
            AppFeature.JOURNEY -> PreviewMedia.Captures(R.drawable.preview_journey, R.drawable.preview_journey_rival)
            AppFeature.BROWSER -> return
        }
        FeaturePreviewDialog(title, media, onDismiss = { open = false })
    }
}

@Composable
private fun FeaturePreviewDialog(title: String, media: PreviewMedia, onDismiss: () -> Unit) {
    var playing by rememberSaveable { mutableStateOf(true) }
    var currentImage by rememberSaveable { mutableIntStateOf(0) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.90f),
            shape = MaterialTheme.shapes.large,
            color = LocalThemePalette.current.background,
        ) {
            Column(
                Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                FeatureBody(stringResource(if (media is PreviewMedia.Clip) {
                    R.string.feature_preview_recording
                } else {
                    R.string.feature_preview_capture
                }))
                val frame = Modifier.weight(1f).fillMaxWidth()
                when (media) {
                    is PreviewMedia.Clip -> PreviewVideo(media.resource, playing, frame)
                    is PreviewMedia.Captures -> Image(
                        painter = painterResource(media.images[currentImage]),
                        contentDescription = title,
                        modifier = frame,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (media) {
                        is PreviewMedia.Clip -> NavigableButton(
                            text = stringResource(if (playing) R.string.feature_preview_pause else R.string.feature_preview_play),
                            onClick = { playing = !playing },
                            compact = true,
                        )
                        is PreviewMedia.Captures -> if (media.images.size > 1) {
                            Text(
                                stringResource(R.string.feature_preview_position, currentImage + 1, media.images.size),
                                modifier = Modifier.weight(1f),
                            )
                            NavigableButton(
                                text = stringResource(R.string.feature_preview_next),
                                onClick = { currentImage = (currentImage + 1) % media.images.size },
                                compact = true,
                            )
                        }
                    }
                    NavigableButton(
                        text = stringResource(R.string.feature_preview_close),
                        onClick = onDismiss,
                        compact = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewVideo(@RawRes resource: Int, playing: Boolean, modifier: Modifier) {
    var failed by rememberSaveable { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (failed) {
            Text(stringResource(R.string.feature_preview_error))
        } else {
            AndroidView(
                factory = { context ->
                    VideoView(context).apply {
                        setOnPreparedListener { it.isLooping = true }
                        setOnErrorListener { _, _, _ -> failed = true; true }
                        setVideoURI(Uri.parse("android.resource://${context.packageName}/$resource"))
                    }
                },
                update = { video -> if (playing) video.start() else video.pause() },
                onRelease = VideoView::stopPlayback,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
