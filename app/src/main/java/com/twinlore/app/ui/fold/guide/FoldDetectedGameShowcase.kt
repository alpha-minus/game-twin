package com.twinlore.app.ui.fold.guide

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.twinlore.app.data.AppIcon
import com.twinlore.app.ui.screens.ShowcaseEmblemButtonContent
import com.twinlore.app.ui.screens.VaultShowcaseOverlay

const val FOLD_DETECTED_PROMPT = "Now playing. Switch to it?"
const val FOLD_DETECTED_SWITCH = "Switch"
const val FOLD_DETECTED_STAY = "Stay"

@Composable
internal fun FoldDetectedGameShowcase(
    game: FoldDetectedGame,
    icon: AppIcon,
    showGetSe: Boolean,
    onSwitch: () -> Unit,
    onDismiss: () -> Unit,
    onSupport: () -> Unit,
) {
    val deps = rememberPanelViewerDependencies()
    val accent = MaterialTheme.colorScheme.primary
    val vault by remember(deps, game.vaultId) {
        deps.vaultRepository().getVaultByIdFlow(game.vaultId)
    }.collectAsState(initial = game.vault)
    VaultShowcaseOverlay(
        vault = vault,
        accentColor = accent,
        resourceResolver = deps.resourceResolver(),
        raGameCacheRepository = deps.raGameCacheRepository(),
        steamGameCacheRepository = deps.steamGameCacheRepository(),
        raProfileRepository = deps.raProfileRepository(),
        onOpen = onSwitch,
        onDismiss = onDismiss,
        emblem = { FoldDetectedEmblem(icon, accent, showGetSe, onSupport) },
        panelActions = { FoldDetectedActions(onSwitch, onDismiss) },
    )
}

@Composable
internal fun FoldDetectedEmblem(icon: AppIcon, accent: Color, showGetSe: Boolean, onSupport: () -> Unit) {
    if (showGetSe) {
        ShowcaseEmblemButtonContent(
            icon = icon,
            accentColor = accent,
            onClick = onSupport,
            showGetSe = true,
        )
    } else {
        Image(
            painter = painterResource(icon.emblemRes),
            contentDescription = "Game Twin",
            colorFilter = if (icon.emblemTinted) ColorFilter.tint(accent) else null,
            modifier = Modifier.height(com.twinlore.app.ui.screens.SHOWCASE_EMBLEM_HEIGHT),
        )
    }
}

@Composable
internal fun FoldDetectedActions(onSwitch: () -> Unit, onDismiss: () -> Unit) {
    val stay = remember { FocusRequester() }
    LaunchedEffect(Unit) { stay.requestFocus() }
    Row(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(FOLD_DETECTED_PROMPT, color = Color.White, modifier = Modifier.weight(1f))
        TextButton(onClick = onDismiss, modifier = Modifier.focusRequester(stay).testTag("fold_detected_stay")) {
            Text(FOLD_DETECTED_STAY, color = Color.White)
        }
        Button(onClick = onSwitch, modifier = Modifier.testTag("fold_detected_switch")) {
            Text(FOLD_DETECTED_SWITCH)
        }
    }
}
