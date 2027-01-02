package com.twinlore.app.ui.screens

import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.twinlore.app.R
import com.twinlore.app.domain.AppFeature
import com.twinlore.app.ui.navigation.NavigableIconButton
import com.twinlore.app.ui.theme.launchButtonInk
import com.twinlore.app.ui.theme.launchColor
import com.twinlore.app.ui.theme.launchSecondary
import com.twinlore.app.ui.utils.FeedbackEvent
import com.twinlore.app.ui.utils.FeedbackManager
import com.twinlore.app.ui.utils.gamepadFocusable

internal enum class ToolPreset(@StringRes val title: Int, val icon: ImageVector) {
    Essentials(R.string.feature_essentials, Icons.Default.Layers),
    Full(R.string.feature_full, Icons.Default.GridView),
    Custom(R.string.feature_custom, Icons.Default.Tune),
}

internal fun toolPreset(features: Set<AppFeature>) = when (features) {
    AppFeature.essentials -> ToolPreset.Essentials
    AppFeature.fullExperience -> ToolPreset.Full
    else -> ToolPreset.Custom
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultTabDrawer(
    features: Set<AppFeature>,
    onApplyPreset: (Set<AppFeature>) -> Unit,
    onRestoreCustom: () -> Unit,
    onSetVisible: (AppFeature, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
        contentColor = colors.onBackground,
        dragHandle = { Box(Modifier.padding(top = 10.dp).size(34.dp, 4.dp).background(colors.onBackground.copy(alpha = 0.4f), CircleShape)) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.feature_vault_menu), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
                NavigableIconButton(Icons.Default.Close, stringResource(R.string.feature_preview_close), onDismiss)
            }
            ToolsContent(features, onApplyPreset, onRestoreCustom, onSetVisible) {
                FeaturePreviewButton(it, iconOnly = true)
            }
        }
    }
}

@Composable
internal fun ToolsContent(
    features: Set<AppFeature>,
    onApplyPreset: (Set<AppFeature>) -> Unit,
    onRestoreCustom: () -> Unit,
    onSetVisible: (AppFeature, Boolean) -> Unit,
    preview: @Composable (AppFeature) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val accent = launchColor(setupAccent(), colors.background)
    val muted = launchSecondary(colors.onBackground, colors.background)
    // On the first visit there may be no custom set yet. Let the user start
    // editing the current selection without changing any tools.
    var editing by rememberSaveable { mutableStateOf(false) }
    val selected = if (editing) ToolPreset.Custom else toolPreset(features)
    val initial = remember { selected }
    val first = remember { FocusRequester() }
    val view = LocalView.current
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
        Text(stringResource(R.string.feature_shared_preferences), style = MaterialTheme.typography.bodySmall, color = muted)
        Row(Modifier.padding(top = 14.dp, bottom = 8.dp)) {
            Text(stringResource(R.string.feature_presets), Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.feature_count, features.size, AppFeature.fullExperience.size),
                style = MaterialTheme.typography.labelMedium, color = muted)
        }
        Row(Modifier.fillMaxWidth().selectableGroup().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (preset in ToolPreset.entries) {
                val active = selected == preset
                val source = remember { MutableInteractionSource() }
                val focused by source.collectIsFocusedAsState()
                val shape = RoundedCornerShape(14.dp)
                val ink = if (active) launchButtonInk(accent) else colors.onBackground
                val select = {
                    FeedbackManager.play(view, FeedbackEvent.CONFIRM)
                    editing = preset == ToolPreset.Custom
                    when (preset) {
                        ToolPreset.Essentials -> onApplyPreset(AppFeature.essentials)
                        ToolPreset.Full -> onApplyPreset(AppFeature.fullExperience)
                        ToolPreset.Custom -> onRestoreCustom()
                    }
                }
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .then(if (preset == initial) Modifier.focusRequester(first) else Modifier)
                        .toolFocus(focused, select)
                        .selectable(active, source, null, role = Role.RadioButton, onClick = select)
                        .padding(3.dp)
                        .background(if (active) accent else colors.onBackground.copy(alpha = 0.045f), shape)
                        .border(1.dp, if (active) accent else muted.copy(alpha = 0.42f), shape)
                        .padding(vertical = 10.dp, horizontal = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(preset.icon, null, Modifier.size(21.dp), tint = ink)
                        Spacer(Modifier.height(5.dp))
                        Text(stringResource(preset.title), color = ink, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium)
                    }
                    if (active) Icon(Icons.Default.Check, null, Modifier.align(Alignment.TopEnd).size(14.dp), tint = ink)
                }
            }
        }
        LaunchedEffect(first) {
            withFrameNanos { }
            first.requestFocus()
        }
        Row(Modifier.padding(top = 12.dp, bottom = 6.dp)) {
            Text(stringResource(R.string.feature_bottom_bar), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.feature_preview), style = MaterialTheme.typography.labelMedium, color = muted)
        }
        for (feature in AppFeature.fullExperience) {
            val checked = feature in features
            val required = feature == AppFeature.BROWSER && AppFeature.requiresBrowser(features)
            val source = remember { MutableInteractionSource() }
            val focused by source.collectIsFocusedAsState()
            val toggle = {
                editing = false
                FeedbackManager.play(view, FeedbackEvent.CONFIRM)
                onSetVisible(feature, !checked)
            }
            Divider(color = colors.onBackground.copy(alpha = 0.1f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 60.dp)
                        .then(if (required) Modifier else Modifier.toolFocus(focused, toggle))
                        .toggleable(checked, source, null, enabled = !required, role = Role.Switch) { toggle() }
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(feature.toolIcon, null, Modifier.size(21.dp), tint = if (checked) accent else muted)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(feature.label), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(if (required) R.string.feature_browser_required else feature.description),
                            style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    Box(Modifier.size(40.dp, 24.dp).background(when {
                        required -> accent.copy(alpha = 0.2f)
                        checked -> accent
                        else -> colors.onBackground.copy(alpha = 0.28f)
                    }, CircleShape).padding(3.dp),
                        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
                        if (required) Icon(Icons.Default.Lock, null, Modifier.align(Alignment.Center).size(15.dp), tint = accent)
                        else Box(Modifier.size(18.dp).background(if (checked) launchButtonInk(accent) else colors.onBackground, CircleShape))
                    }
                }
                preview(feature)
            }
        }
    }
}

@Composable
private fun Modifier.toolFocus(focused: Boolean, activate: () -> Unit): Modifier {
    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(focused) { if (!focused) pressed = false }
    return gamepadFocusable()
        .then(if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.onBackground, RoundedCornerShape(16.dp)) else Modifier)
        .onPreviewKeyEvent {
            val event = it.nativeKeyEvent
            if (event.keyCode != KeyEvent.KEYCODE_BUTTON_A) return@onPreviewKeyEvent false
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) pressed = true
            if (event.action == KeyEvent.ACTION_UP && pressed) {
                pressed = false
                if (!event.isCanceled) activate()
            }
            true
        }
}

private val AppFeature.toolIcon: ImageVector
    get() = when (this) {
        AppFeature.GUIDES -> Icons.Default.MenuBook
        AppFeature.IMAGES -> Icons.Default.Map
        AppFeature.ACHIEVEMENTS -> Icons.Default.EmojiEvents
        AppFeature.CHECKLISTS -> Icons.Default.Checklist
        AppFeature.NOTES -> Icons.Default.Edit
        AppFeature.BROWSER -> Icons.Default.Language
        AppFeature.AI_ASSISTANT -> Icons.Default.AutoAwesome
        AppFeature.SLEEP -> Icons.Default.Bedtime
        AppFeature.JOURNEY -> Icons.Default.Timeline
    }

@get:StringRes
internal val AppFeature.label: Int
    get() = when (this) {
        AppFeature.GUIDES -> R.string.feature_guides
        AppFeature.IMAGES -> R.string.feature_images
        AppFeature.ACHIEVEMENTS -> R.string.feature_achievements
        AppFeature.CHECKLISTS -> R.string.feature_checklists
        AppFeature.NOTES -> R.string.feature_notes
        AppFeature.BROWSER -> R.string.feature_browser
        AppFeature.AI_ASSISTANT -> R.string.feature_ai
        AppFeature.SLEEP -> R.string.feature_vault_sleep
        AppFeature.JOURNEY -> R.string.feature_journey
    }

@get:StringRes
internal val AppFeature.description: Int
    get() = when (this) {
        AppFeature.GUIDES -> R.string.feature_guides_desc
        AppFeature.IMAGES -> R.string.feature_images_desc
        AppFeature.ACHIEVEMENTS -> R.string.feature_achievements_desc
        AppFeature.CHECKLISTS -> R.string.feature_checklists_desc
        AppFeature.NOTES -> R.string.feature_notes_desc
        AppFeature.BROWSER -> R.string.feature_browser_desc
        AppFeature.AI_ASSISTANT -> R.string.feature_ai_desc
        AppFeature.SLEEP -> R.string.feature_sleep_desc
        AppFeature.JOURNEY -> R.string.feature_journey_desc
    }
