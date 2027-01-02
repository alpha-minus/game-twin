package com.twinlore.app.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.twinlore.app.R
import com.twinlore.app.thor.led.ThorLedManager
import com.twinlore.app.ui.rememberAppUiSettings
import com.twinlore.app.ui.utils.FeedbackEvent
import com.twinlore.app.ui.utils.FeedbackManager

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

    val assets = LocalContext.current.assets
    val chapters = remember(assets, tour) {
        assets.open("${tour.video}.tsv").bufferedReader().useLines { lines ->
            lines.map { line ->
                val (seconds, title) = line.split('\t')
                seconds.toInt() * 1000 to title
            }.toList()
        }
    }
    TutorialPlayerDialog(
        clip = tour.video,
        title = stringResource(tour.title),
        onBack = onBack,
        chapters = chapters,
        autoplay = tour == Tour.ESSENTIALS,
        onSkip = onDismiss,
        onComplete = {
            if (tour == Tour.ESSENTIALS) selected = Tour.FULL_FEATURES else onDismiss()
        },
    )
}
