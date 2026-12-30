package com.twinlore.app.ui.screens

import android.widget.VideoView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.twinlore.app.R
import com.twinlore.app.ui.LocalThemePalette
import com.twinlore.app.ui.navigation.NavigableButton
import kotlinx.coroutines.delay

private enum class TourPart(val title: Int, val video: String) {
    ESSENTIALS(R.string.tour_essentials, "tour_essentials"),
    ADVANCED(R.string.tour_advanced, "tour_advanced"),
}

@Composable
internal fun TourDialog(onDismiss: () -> Unit) {
    var part by rememberSaveable { mutableStateOf<TourPart?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = if (part == null) 440.dp else 1100.dp).fillMaxWidth(0.96f),
            shape = MaterialTheme.shapes.large,
            color = LocalThemePalette.current.background,
        ) {
            val video = part
            if (video == null) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.tour_welcome), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.tour_intro))
                    TourPart.entries.forEach { choice ->
                        NavigableButton(
                            text = stringResource(choice.title),
                            onClick = { part = choice },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            icon = Icons.Filled.PlayArrow,
                        )
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(stringResource(R.string.tour_skip))
                    }
                }
            } else {
                key(video) {
                    TourPlayer(video, onNext = { part = TourPart.ADVANCED }, onDismiss = onDismiss)
                }
            }
        }
    }
}

private fun timestamp(ms: Int) = "${ms / 60000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"

@Composable
private fun TourPlayer(part: TourPart, onNext: () -> Unit, onDismiss: () -> Unit) {
    val assets = LocalContext.current.assets
    val chapters = remember(part) {
        assets.open("${part.video}.tsv").bufferedReader().useLines { lines ->
            lines.map { line ->
                val (seconds, title) = line.split('\t')
                seconds.toInt() * 1000 to title
            }.toList()
        }
    }
    var expanded by remember { mutableStateOf(false) }
    var position by rememberSaveable { mutableIntStateOf(0) }
    var playing by rememberSaveable { mutableStateOf(true) }
    var player by remember { mutableStateOf<VideoView?>(null) }
    var lengthMs by remember { mutableIntStateOf(0) }
    var seeking by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) playing = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(player, playing, seeking) {
        val view = player ?: return@LaunchedEffect
        if (!playing || seeking) {
            view.pause()
            return@LaunchedEffect
        }
        view.start()
        while (true) {
            delay(250)
            if (view.isPlaying) position = view.currentPosition
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
        val screen: @Composable (Modifier) -> Unit = { modifier ->
            Box(modifier, contentAlignment = Alignment.Center) {
                if (failed) {
                    Text(stringResource(R.string.feature_preview_error))
                } else {
                    TutorialVideo(part.video) { file ->
                        AndroidView(
                            modifier = Modifier.aspectRatio(10f / 9f),
                            factory = { context ->
                                VideoView(context).apply {
                                    setOnPreparedListener {
                                        lengthMs = it.duration
                                        // Starting a fresh clip with a pending seek can stall VideoView.
                                        if (position > 0) seekTo(position)
                                        player = this
                                    }
                                    setOnCompletionListener {
                                        if (part == TourPart.ESSENTIALS) onNext() else onDismiss()
                                    }
                                    setOnErrorListener { _, _, _ -> failed = true; true }
                                    setVideoPath(file.absolutePath)
                                }
                            },
                            onRelease = {
                                if (player === it) player = null
                                it.setOnCompletionListener(null)
                                it.setOnPreparedListener(null)
                                it.stopPlayback()
                            },
                        )
                    }
                }
            }
        }
        val controls: @Composable () -> Unit = {
            Text(stringResource(part.title), style = MaterialTheme.typography.titleMedium)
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
                                    player?.seekTo(start)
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
                    onValueChangeFinished = { player?.seekTo(position); seeking = false },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!failed) {
                    NavigableButton(
                        text = stringResource(if (playing) R.string.feature_preview_pause else R.string.feature_preview_play),
                        onClick = { playing = !playing },
                        compact = true,
                    )
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.tour_skip)) }
            }
            if (part == TourPart.ESSENTIALS) {
                TextButton(onClick = onNext) { Text(stringResource(R.string.tour_advanced)) }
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
