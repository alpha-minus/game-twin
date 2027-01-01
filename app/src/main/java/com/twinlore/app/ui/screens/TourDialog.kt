package com.twinlore.app.ui.screens

import android.net.Uri
import android.view.SurfaceView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import com.twinlore.app.thor.led.ThorLedManager
import com.twinlore.app.ui.LocalThemePalette
import com.twinlore.app.ui.navigation.NavigableButton
import com.twinlore.app.ui.rememberAppUiSettings
import com.twinlore.app.ui.utils.FeedbackEvent
import com.twinlore.app.ui.utils.FeedbackManager
import kotlinx.coroutines.delay

private enum class Tour(val video: String, val title: Int) {
    ESSENTIALS("tour_essentials", R.string.tour_essentials),
    FULL_FEATURES("tour_full_features", R.string.tour_full_features),
}

@Composable
internal fun TourDialog(onDismiss: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf<Tour?>(null) }
    val tour = selected
    val onBack = { selected = null }
    if (tour == null) {
        SetupDialog(
            title = stringResource(R.string.tour_welcome),
            description = stringResource(R.string.tour_intro),
            onDismiss = onDismiss,
            symbol = {
                Icon(painterResource(R.drawable.compass_laurel), null, modifier = Modifier.size(56.dp))
            },
        ) {
            val settings = rememberAppUiSettings()
            val leds by settings.ledEnabled.collectAsState(initial = false)
            val brightness by settings.ledBrightness.collectAsState(initial = 127)
            val boost by settings.ledSaturationBoost.collectAsState(initial = 0.75f)
            val accent = setupAccent()
            val view = LocalView.current
            Tour.entries.forEach { choice ->
                val essentials = choice == Tour.ESSENTIALS
                SetupAction(
                    label = stringResource(choice.title),
                    onClick = { selected = choice },
                    style = if (essentials) SetupStyle.Primary else SetupStyle.Outline,
                    icon = Icons.Filled.PlayArrow,
                    initialFocus = essentials,
                    modifier = Modifier.fillMaxWidth().onFocusChanged {
                        if (it.isFocused) {
                            FeedbackManager.play(view, FeedbackEvent.FOCUS)
                            if (leds) ThorLedManager.setColor(accent, true, brightness, boost, null)
                        }
                    },
                )
            }
            SetupAction(stringResource(R.string.tour_skip), onDismiss, SetupStyle.Quiet)
        }
        return
    }

    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 1100.dp).fillMaxWidth(0.96f),
            shape = MaterialTheme.shapes.large,
            color = LocalThemePalette.current.background,
        ) {
            // Each clip owns its player, playback position and download state.
            key(tour) {
                TourPlayer(tour, onBack, onDismiss) {
                    if (tour == Tour.ESSENTIALS) selected = Tour.FULL_FEATURES else onDismiss()
                }
            }
        }
    }
}

private fun timestamp(ms: Int) = "${ms / 60000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"

@Composable
private fun TourPlayer(tour: Tour, onBack: () -> Unit, onDismiss: () -> Unit, onComplete: () -> Unit) {
    val context = LocalContext.current
    val assets = context.assets
    val chapters = remember(assets, tour) {
        assets.open("${tour.video}.tsv").bufferedReader().useLines { lines ->
            lines.map { line ->
                val (seconds, title) = line.split('\t')
                seconds.toInt() * 1000 to title
            }.toList()
        }
    }
    var expanded by remember { mutableStateOf(false) }
    var position by rememberSaveable { mutableIntStateOf(0) }
    var playing by rememberSaveable { mutableStateOf(tour == Tour.ESSENTIALS) }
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

    BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
        val screen: @Composable (Modifier) -> Unit = { modifier ->
            Box(modifier, contentAlignment = Alignment.Center) {
                if (failed) {
                    Text(stringResource(R.string.feature_preview_error))
                } else {
                    TutorialVideo(tour.video) { file ->
                        val videoPlayer = remember(context, file) { ExoPlayer.Builder(context).build() }
                        DisposableEffect(videoPlayer) {
                            val listener = object : Player.Listener {
                                override fun onEvents(player: Player, events: Player.Events) {
                                    if (player.playbackState == Player.STATE_READY && player.duration > 0) {
                                        lengthMs = player.duration.toInt()
                                    }
                                    if (player.playbackState == Player.STATE_ENDED && player.playWhenReady) {
                                        complete()
                                    }
                                }

                                override fun onPlayerError(error: PlaybackException) {
                                    failed = true
                                }
                            }
                            videoPlayer.addListener(listener)
                            videoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)), position.toLong())
                            videoPlayer.setPlaybackSpeed(1.5f)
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
            }
        }
        val controls: @Composable () -> Unit = {
            Text(stringResource(tour.title), style = MaterialTheme.typography.titleMedium)
            if (!failed) {
                val current = chapters.indexOfLast { it.first <= position }.coerceAtLeast(0)
                Box {
                    TextButton(onClick = { expanded = true }, enabled = lengthMs > 0) {
                        Text("${timestamp(position)}  ·  ${chapters[current].second}  ▾")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        chapters.forEach { (start, title) ->
                            DropdownMenuItem(
                                text = { Text("${timestamp(start)}   $title") },
                                onClick = {
                                    expanded = false
                                    position = start
                                    player?.seekTo(start.toLong())
                                },
                            )
                        }
                    }
                }
                Slider(
                    value = position.toFloat(),
                    valueRange = 0f..lengthMs.coerceAtLeast(1).toFloat(),
                    enabled = lengthMs > 0,
                    onValueChange = { seeking = true; position = it.toInt() },
                    onValueChangeFinished = { player?.seekTo(position.toLong()); seeking = false },
                )
            }
            if (!failed && playing && lengthMs > 0) {
                NavigableButton(
                    text = stringResource(R.string.feature_preview_pause),
                    onClick = { playing = false },
                    compact = true,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.feature_back)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.tour_skip)) }
            }
        }
        if (maxWidth > maxHeight) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                screen(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(200.dp).verticalScroll(rememberScrollState()).padding(start = 8.dp)) {
                    controls()
                }
            }
        } else {
            Column {
                screen(Modifier.weight(1f).fillMaxWidth())
                controls()
            }
        }
    }
}
