package com.twinlore.app.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.twinlore.app.data.PlayHistorySourceStatus
import com.twinlore.app.data.esde.EsdeFsAccess
import com.twinlore.app.data.historyLabel
import com.twinlore.app.ui.navigation.NavigableMenuItem
import com.twinlore.app.ui.utils.openAllFilesAccessSettings

@Composable
internal fun AutoDetectSettings(viewModel: SettingsViewModel, enabled: Boolean) {
    val statuses by viewModel.playHistoryStatus.collectAsState()
    LaunchedEffect(enabled) { if (enabled) viewModel.updatePlayHistoryStatus() }
    val startScan = rememberAutoDetectAction(viewModel, refreshStatusOnResume = enabled)

    NavigableMenuItem(
        text = if (enabled) "Scan again" else "Auto Detect",
        onClick = startScan,
        focusId = "settings_scan_play_history",
    )
    if (enabled) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PlayHistoryStatuses(statuses)
        }
        NavigableMenuItem(
            text = "Set up manually",
            onClick = viewModel::useManualPlayHistory,
            focusId = "settings_manual_play_history",
        )
    }

}

@Composable
internal fun rememberAutoDetectAction(
    viewModel: SettingsViewModel,
    onReady: () -> Unit = {},
    onManualSetup: () -> Unit = {},
    refreshStatusOnResume: Boolean = false,
): () -> Unit {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val result by viewModel.historyScan.collectAsState()
    val scanning by viewModel.historyScanning.collectAsState()
    val failed by viewModel.historyScanFailed.collectAsState()
    var presenting by rememberSaveable { mutableStateOf(false) }
    var askForAccess by rememberSaveable { mutableStateOf(false) }
    var awaitingAndroid by rememberSaveable { mutableStateOf(false) }

    fun dismiss() {
        presenting = false
        askForAccess = false
        viewModel.dismissPlayHistoryScan()
    }

    DisposableEffect(owner, viewModel, refreshStatusOnResume) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (awaitingAndroid) {
                    awaitingAndroid = false
                    viewModel.scanPlayHistory()
                } else if (refreshStatusOnResume) {
                    viewModel.updatePlayHistoryStatus()
                }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    if (presenting) when {
        askForAccess -> AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text("Find play history on this device") },
            text = { Text("Allow All files access in Android settings so Game Twin can find launcher logs and RetroArch history on internal storage and SD cards. Game Twin reads these files to identify games.") },
            confirmButton = {
                TextButton(onClick = {
                    askForAccess = false
                    awaitingAndroid = true
                    if (!openAllFilesAccessSettings(context)) {
                        awaitingAndroid = false
                        viewModel.scanPlayHistory()
                    }
                }) { Text("Open Android settings") }
            },
            dismissButton = {
                TextButton(onClick = {
                    askForAccess = false
                    viewModel.scanPlayHistory()
                }) { Text("Continue without access") }
            },
        )
        scanning -> AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text("Checking for play history…") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    Text("Checking saved folders and readable storage.")
                }
            },
            confirmButton = { TextButton(onClick = ::dismiss) { Text("Cancel") } },
        )
        result != null || failed -> {
            val report = result
            val ready = report?.ready == true
            AlertDialog(
                onDismissRequest = ::dismiss,
                title = { Text(if (ready) "Auto Detect is ready" else if (failed) "Couldn’t check play history" else "No play history found") },
                text = {
                    Column(
                        Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            when {
                                failed -> "Check storage access and try again."
                                report?.conflictingHistory == true -> "Launch a game to confirm which title to use."
                                ready -> "Launch a game from a connected source."
                                else -> "Launch a game from ES-DE, Cocoon, or RetroArch, then scan again."
                            }
                        )
                        report?.lastPlayed?.let { Text("Last played · $it") }
                        if (report?.limitedStorage == true) Text("Checked folders Game Twin can already access.")
                        PlayHistoryStatuses(report?.sources.orEmpty())
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (ready) {
                            dismiss()
                            onReady()
                        } else viewModel.scanPlayHistory()
                    }) { Text(if (ready) "Done" else "Scan again") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        presenting = false
                        viewModel.useManualPlayHistory()
                        onManualSetup()
                    }) { Text("Set up manually") }
                },
            )
        }
    }
    return {
        if (!presenting) {
            presenting = true
            if (EsdeFsAccess.isGranted()) viewModel.scanPlayHistory()
            else askForAccess = true
        }
    }
}

@Composable
private fun PlayHistoryStatuses(sources: List<PlayHistorySourceStatus>) {
    sources.forEach { status ->
        Column {
            Text("${status.source.historyLabel()} · ${status.state.label}", style = MaterialTheme.typography.bodyMedium)
            status.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
