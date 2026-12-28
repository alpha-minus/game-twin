package com.twinlore.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.twinlore.app.R
import com.twinlore.app.domain.AppFeature
import com.twinlore.app.ui.LocalThemePalette
import com.twinlore.app.ui.navigation.NavigableButton
import com.twinlore.app.ui.navigation.NavigableMenuItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun VaultTabDrawer(
    features: Set<AppFeature>,
    journeyAvailable: Boolean,
    onApplyPreset: (Set<AppFeature>) -> Unit,
    onSetVisible: (AppFeature, Boolean) -> Unit,
    onSetUpJourney: () -> Unit,
    onSleep: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LocalThemePalette.current.background,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.feature_vault_tabs), style = MaterialTheme.typography.titleLarge)
                NavigableButton(
                    text = stringResource(R.string.feature_vault_sleep),
                    icon = Icons.Default.Bedtime,
                    onClick = onSleep,
                    compact = true,
                )
            }
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavigableButton(
                        text = stringResource(R.string.feature_essentials),
                        onClick = { onApplyPreset(AppFeature.essentials) },
                        enabled = features != AppFeature.essentials,
                        compact = true,
                    )
                    NavigableButton(
                        text = stringResource(R.string.feature_full_experience),
                        onClick = { onApplyPreset(AppFeature.fullExperience) },
                        enabled = features != AppFeature.fullExperience,
                        compact = true,
                    )
                }
                FeatureBody(stringResource(R.string.feature_shared_preferences))
                Divider(Modifier.padding(vertical = 4.dp))

                for (feature in AppFeature.entries) {
                    val enabled = feature in features
                    val label = stringResource(feature.label)
                    val description = stringResource(feature.description)
                    if (feature == AppFeature.BROWSER) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                            FeatureBody(description)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            NavigableMenuItem(
                                content = { SettingsToggleRow(label, description, enabled) },
                                onClick = { onSetVisible(feature, !enabled) },
                                focusId = "vault_feature_${feature.name.lowercase()}",
                                modifier = Modifier.weight(1f).semantics {
                                    role = Role.Switch
                                    toggleableState = ToggleableState(enabled)
                                },
                            )
                            FeaturePreviewButton(feature)
                        }
                        if (feature == AppFeature.JOURNEY && enabled && !journeyAvailable) {
                            NavigableButton(
                                text = stringResource(R.string.feature_journey_finish_setup),
                                onClick = onSetUpJourney,
                                compact = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

@get:StringRes
internal val AppFeature.label: Int
    get() = when (this) {
        AppFeature.GUIDES -> R.string.feature_guides
        AppFeature.IMAGES -> R.string.feature_images
        AppFeature.ACHIEVEMENTS -> R.string.feature_achievements
        AppFeature.CHECKLISTS -> R.string.feature_checklists
        AppFeature.BROWSER -> R.string.feature_browser
        AppFeature.AI_ASSISTANT -> R.string.feature_ai
        AppFeature.JOURNEY -> R.string.feature_journey
    }

@get:StringRes
private val AppFeature.description: Int
    get() = when (this) {
        AppFeature.GUIDES -> R.string.feature_guides_desc
        AppFeature.IMAGES -> R.string.feature_images_desc
        AppFeature.ACHIEVEMENTS -> R.string.feature_achievements_desc
        AppFeature.CHECKLISTS -> R.string.feature_checklists_desc
        AppFeature.BROWSER -> R.string.feature_browser_desc
        AppFeature.AI_ASSISTANT -> R.string.feature_ai_desc
        AppFeature.JOURNEY -> R.string.feature_journey_desc
    }
