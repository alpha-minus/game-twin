package com.twinlore.app.ui.screens

import android.net.Uri
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.twinlore.app.R
import com.twinlore.app.ui.LocalThemePalette
import com.twinlore.app.ui.navigation.NavigableButton
import kotlinx.coroutines.delay

@Composable
internal fun TutorialPlayerDialog(
    clip: String,
    title: String,
    onBack: () -> Unit,
    chapters: List<Pair<Int, String>> = emptyList(),
    autoplay: Boolean = true,
    onSkip: (() -> Unit)? = null,
    onComplete: (() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 1100.dp).fillMaxWidth(0.96f),
            shape = MaterialTheme.shapes.large,
            color = LocalThemePalette.current.background,
        ) {
            key(clip) {
                TutorialPlayer(clip, title, chapters, autoplay, onBack, onSkip, onComplete)
            }
        }
    }
}

private fun timestamp(ms: Int) = "${ms / 60000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"

@Composable
private fun TutorialPlayer(
    clip: String,
    title: String,
    chapters: List<Pair<Int, String>>,
    autoplay: Boolean,
    onBack: () -> Unit,
    onSkip: (() -> Unit)?,
    onComplete: (() -> Unit)?,
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var backVisible by remember { mutableStateOf(false) }
    var position by rememberSaveable { mutableIntStateOf(0) }
    var playing by rememberSaveable { mutableStateOf(autoplay) }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var lengthMs by remember { mutableIntStateOf(0) }
    var seeking by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val complete by rememberUpdatedState(onComplete)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) playing = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(player, playing, seeking) {
        val activePlayer = player ?: return@LaunchedEffect
        activePlayer.playWhenReady = playing && !seeking
        if (!activePlayer.playWhenReady) return@LaunchedEffect
        while (true) {
            delay(250)
            if (activePlayer.isPlaying) position = activePlayer.currentPosition.toInt()
        }
    }

    val backAction = stringResource(if (backVisible) R.string.tour_hide_back else R.string.tour_show_back)
    BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp).semantics { paneTitle = title }) {
        val inlineTimeline = maxWidth > maxHeight || chapters.isEmpty()
        Column {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("tutorial_video_surface").clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = backAction,
                    onClick = { backVisible = !backVisible },
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (failed) {
                    Text(stringResource(R.string.feature_preview_error))
                } else {
                    TutorialVideo(clip) { file ->
                        val videoPlayer = remember(context, file) {
                            ExoPlayer.Builder(context).build().apply {
                                repeatMode = if (onComplete == null) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                            }
                        }
                        DisposableEffect(videoPlayer) {
                            val listener = object : Player.Listener {
                                override fun onEvents(player: Player, events: Player.Events) {
                                    if (player.playbackState == Player.STATE_READY && player.duration > 0) {
                                        lengthMs = player.duration.toInt()
                                    }
                                    if (player.playbackState == Player.STATE_ENDED && player.playWhenReady) {
                                        complete?.invoke()
                                    }
                                }

                                override fun onPlayerError(error: PlaybackException) {
                                    failed = true
                                }
                            }
                            videoPlayer.addListener(listener)
                            videoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)), position.toLong())
                            videoPlayer.prepare()
                            player = videoPlayer
                            onDispose {
                                player = null
                                videoPlayer.removeListener(listener)
                                videoPlayer.release()
                            }
                        }
                        AndroidView(
                            modifier = Modifier.aspectRatio(10f / 9f),
                            factory = { viewContext ->
                                SurfaceView(viewContext).also(videoPlayer::setVideoSurfaceView)
                            },
                        )
                        if (lengthMs == 0) {
                            CircularProgressIndicator()
                        } else if (!playing) {
                            NavigableButton(
                                text = stringResource(R.string.tour_tap_to_play),
                                onClick = { playing = true },
                                icon = Icons.Filled.PlayArrow,
                            )
                        }
                    }
                }
                if (backVisible) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.TopStart).background(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            CircleShape,
                        ),
                    ) {
                        Icon(Icons.Filled.Close, stringResource(R.string.feature_back))
                    }
                }
            }
            val timeline: @Composable (Modifier) -> Unit = { modifier ->
                Slider(
                    value = position.toFloat(),
                    valueRange = 0f..lengthMs.coerceAtLeast(1).toFloat(),
                    modifier = modifier.testTag("tutorial_video_timeline"),
                    enabled = lengthMs > 0,
                    onValueChange = { value ->
                        seeking = true
                        position = value.toInt()
                    },
                    onValueChangeFinished = {
                        player?.seekTo(position.toLong())
                        seeking = false
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!failed) {
                    if (chapters.isEmpty()) {
                        Text(
                            stringResource(R.string.tutorial_video_progress, timestamp(position), timestamp(lengthMs)),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    } else {
                        val current = chapters.indexOfLast { it.first <= position }.coerceAtLeast(0)
                        Box(Modifier.weight(1f)) {
                            TextButton(onClick = { expanded = true }, enabled = lengthMs > 0) {
                                Text(
                                    "${timestamp(position)}  ·  ${chapters[current].second}  ▾",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                chapters.forEach { (start, chapterTitle) ->
                                    DropdownMenuItem(
                                        text = { Text("${timestamp(start)}   $chapterTitle") },
                                        onClick = {
                                            expanded = false
                                            position = start
                                            player?.seekTo(start.toLong())
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (inlineTimeline) timeline(Modifier.weight(1f))
                }
                if (onSkip != null) {
                    TextButton(onClick = onSkip) { Text(stringResource(R.string.tour_skip)) }
                }
            }
            if (!inlineTimeline && !failed) timeline(Modifier.fillMaxWidth())
        }
    }
}
