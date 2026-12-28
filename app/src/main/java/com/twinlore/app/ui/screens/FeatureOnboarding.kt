package com.twinlore.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.twinlore.app.R
import com.twinlore.app.domain.AppFeature
import com.twinlore.app.domain.SettingsPage

@Composable
internal fun SettingsSubpage(
    page: SettingsPage,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    Column(modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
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
                SettingsPage.RETRO_ACHIEVEMENTS -> {
                    RetroAchievementsSettings(viewModel)
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.feature_journey), style = MaterialTheme.typography.bodyMedium)
                        FeaturePreviewButton(AppFeature.JOURNEY)
                    }
                }
                SettingsPage.STEAM -> SteamSettings(viewModel)
                SettingsPage.AI_ASSISTANT -> {
                    FeatureBody(stringResource(R.string.feature_ai_key_notice), Modifier.padding(horizontal = 16.dp))
                    AiSettings(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AchievementsIntro(
    onRetroAchievementsSetup: () -> Unit,
    onSteamSetup: (() -> Unit)?,
    modifier: Modifier = Modifier,
    firstActionFocus: FocusRequester? = null,
    showPreview: Boolean = true,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.feature_achievements), style = MaterialTheme.typography.titleLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Button(
                onClick = onRetroAchievementsSetup,
                modifier = if (firstActionFocus != null) Modifier.focusRequester(firstActionFocus) else Modifier,
            ) {
                Text(stringResource(R.string.feature_ra_setup))
            }
            if (onSteamSetup != null) {
                Button(onClick = onSteamSetup) { Text(stringResource(R.string.feature_steam_setup)) }
            }
            if (showPreview) FeaturePreviewButton(AppFeature.ACHIEVEMENTS)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
        FeatureBody(stringResource(R.string.feature_ai_key_notice))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Button(
                onClick = onSetup,
                modifier = if (firstActionFocus != null) Modifier.focusRequester(firstActionFocus) else Modifier,
            ) {
                Text(stringResource(R.string.feature_ai_setup))
            }
            FeaturePreviewButton(AppFeature.AI_ASSISTANT)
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
