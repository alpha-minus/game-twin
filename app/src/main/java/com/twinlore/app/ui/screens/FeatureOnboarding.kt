package com.twinlore.app.ui.screens

import com.twinlore.app.domain.SettingsPage
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.twinlore.app.R
import com.twinlore.app.data.SettingsRepository
import com.twinlore.app.domain.AppFeature
import com.twinlore.app.ui.navigation.NavigableMenuItem

@Composable
internal fun SettingsSubpage(
    page: SettingsPage,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    Column(modifier.fillMaxSize().imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.feature_back))
            }
            Text(page.title, style = MaterialTheme.typography.titleLarge)
        }
        Divider()
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when (page) {
                SettingsPage.FEATURES -> FeaturesSettings(viewModel)
                SettingsPage.RETRO_ACHIEVEMENTS -> {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FeatureBody(stringResource(R.string.feature_ra_benefits))
                        JourneyPreview()
                    }
                    RetroAchievementsSettings(viewModel)
                }
                SettingsPage.STEAM -> {
                    FeatureBody(stringResource(R.string.feature_steam_benefits), Modifier.padding(horizontal = 16.dp))
                    SteamSettings(viewModel)
                }
                SettingsPage.AI_ASSISTANT -> {
                    FeatureBody(stringResource(R.string.feature_ai_key_notice), Modifier.padding(horizontal = 16.dp))
                    AiSettings(viewModel)
                }
            }
        }
    }
}

@Composable
private fun FeaturesSettings(viewModel: SettingsViewModel) {
    val visible by viewModel.visibleFeatures.collectAsState()
    val features = visible ?: return
    NavigableMenuItem(
        content = {
            SettingsToggleRow(
                label = stringResource(R.string.feature_essentials),
                subtitle = stringResource(R.string.feature_essentials_desc),
                checked = features == AppFeature.essentials,
            )
        },
        onClick = { viewModel.setVisibleFeatures(AppFeature.essentials) },
        focusId = "features_essentials",
    )
    NavigableMenuItem(
        content = {
            SettingsToggleRow(
                label = stringResource(R.string.feature_full_experience),
                subtitle = stringResource(R.string.feature_full_experience_desc),
                checked = features == AppFeature.fullExperience,
            )
        },
        onClick = { viewModel.setVisibleFeatures(AppFeature.fullExperience) },
        focusId = "features_full",
    )
    Divider(Modifier.padding(vertical = 6.dp))
    AppFeature.entries.forEach { feature ->
        val (label, description) = when (feature) {
            AppFeature.GUIDES -> R.string.feature_guides to R.string.feature_guides_desc
            AppFeature.IMAGES -> R.string.feature_images to R.string.feature_images_desc
            AppFeature.ACHIEVEMENTS -> R.string.feature_achievements to R.string.feature_achievements_desc
            AppFeature.CHECKLISTS -> R.string.feature_checklists to R.string.feature_checklists_desc
            AppFeature.BROWSER -> R.string.feature_browser to R.string.feature_browser_desc
            AppFeature.AI_ASSISTANT -> R.string.feature_ai to R.string.feature_ai_desc
            AppFeature.JOURNEY -> R.string.feature_journey to R.string.feature_journey_desc
        }
        val checked = feature in features
        NavigableMenuItem(
            content = { SettingsToggleRow(stringResource(label), stringResource(description), checked) },
            onClick = { viewModel.setFeatureVisible(feature, !checked) },
            focusId = "feature_${feature.name.lowercase()}",
        )
    }
}

@Composable
internal fun AchievementsIntro(
    onRetroAchievementsSetup: () -> Unit,
    onSteamSetup: (() -> Unit)?,
    modifier: Modifier = Modifier,
    firstActionFocus: FocusRequester? = null,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.feature_achievements), style = MaterialTheme.typography.titleLarge)
        if (onSteamSetup != null) FeatureBody(stringResource(R.string.feature_achievements_desc))
        Text("RetroAchievements", style = MaterialTheme.typography.titleSmall)
        FeatureBody(stringResource(R.string.feature_ra_benefits))
        Button(
            onClick = onRetroAchievementsSetup,
            modifier = if (firstActionFocus != null) Modifier.focusRequester(firstActionFocus) else Modifier,
        ) {
            Text(stringResource(R.string.feature_ra_setup))
        }
        JourneyPreview()
        if (onSteamSetup != null) {
            Text("Steam", style = MaterialTheme.typography.titleSmall)
            FeatureBody(stringResource(R.string.feature_steam_benefits))
            Button(onClick = onSteamSetup) { Text(stringResource(R.string.feature_steam_setup)) }
        }
    }
}

@Composable
internal fun AiAssistantIntro(
    onSetup: () -> Unit,
    modifier: Modifier = Modifier,
    firstActionFocus: FocusRequester? = null,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.feature_ai), style = MaterialTheme.typography.titleLarge)
        FeatureBody(stringResource(R.string.feature_ai_desc))
        Text(stringResource(R.string.feature_ai_examples), style = MaterialTheme.typography.titleSmall)
        listOf(SettingsRepository.DEFAULT_AI_TEMPLATES[0], SettingsRepository.DEFAULT_AI_TEMPLATES[2]).forEach {
            FeatureBody(it)
        }
        FeatureBody(stringResource(R.string.feature_ai_key_notice))
        Button(
            onClick = onSetup,
            modifier = if (firstActionFocus != null) Modifier.focusRequester(firstActionFocus) else Modifier,
        ) {
            Text(stringResource(R.string.feature_ai_setup))
        }
    }
}

@Composable
internal fun FeatureBody(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun JourneyPreview() {
    var play by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(play) {
        if (play > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1800))
        }
    }
    val description = stringResource(R.string.feature_journey_preview_description)
    val color = MaterialTheme.colorScheme.primary
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.feature_journey_preview), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { play++ }) { Text(stringResource(R.string.feature_play_preview)) }
            }
            Canvas(Modifier.fillMaxWidth().height(40.dp).semantics { contentDescription = description }) {
                val steps = listOf(0f, 0.19f, 0.44f, 0.65f, 0.83f, 1f)
                val padding = 4.dp.toPx()
                val width = size.width - padding * 2
                val height = size.height - padding * 2
                steps.zipWithNext().forEachIndexed { index, (start, end) ->
                    val fraction = progress.value
                    if (fraction < start) return@forEachIndexed
                    val from = Offset(padding + start * width, size.height - padding - height * index / steps.lastIndex)
                    val x = padding + minOf(end, fraction) * width
                    drawLine(color, from, Offset(x, from.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    if (fraction >= end) {
                        val point = Offset(x, from.y - height / steps.lastIndex)
                        drawLine(color, Offset(x, from.y), point, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(color, radius = 3.dp.toPx(), center = point)
                    }
                }
            }
            FeatureBody(stringResource(R.string.feature_journey_desc))
        }
    }
}
