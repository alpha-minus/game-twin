package com.twinlore.app.ui.screens

import android.content.Intent
import android.view.KeyEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.Role
import com.twinlore.app.data.LastPlayedSource
import com.twinlore.app.data.PlayHistoryFolder
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.twinlore.app.data.PlayHistoryConnection
import com.twinlore.app.data.PlayHistoryScan
import com.twinlore.app.data.PlayHistorySourceStatus
import com.twinlore.app.data.historyLabel
import com.twinlore.app.data.localHistorySources
import com.twinlore.app.ui.navigation.NavigableMenuItem
import com.twinlore.app.ui.utils.openAllFilesAccessSettings

@Composable
private fun rememberHistoryFolderPicker(onPicked: (PlayHistoryFolder) -> Unit): (LastPlayedSource) -> Unit {
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<LastPlayedSource?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val source = pending
        pending = null
        if (uri != null && source != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                onPicked(PlayHistoryFolder(source, uri.toString()))
            } catch (_: SecurityException) {
                Toast.makeText(context, "Could not keep read access to this folder.", Toast.LENGTH_LONG).show()
            }
        }
    }
    return { source ->
        pending = source
        picker.launch(null)
    }
}

@Composable
internal fun AutoDetectSettings(viewModel: SettingsViewModel, enabled: Boolean) {
    val statuses by viewModel.playHistoryStatus.collectAsState()
    LaunchedEffect(enabled) { if (enabled) viewModel.updatePlayHistoryStatus() }
    val actions = rememberAutoDetectActions(viewModel, refreshStatusOnResume = enabled)

    NavigableMenuItem(
        text = if (enabled) "Scan again" else "Auto Detect",
        onClick = actions.scan,
        focusId = "settings_scan_play_history",
    )
    if (enabled) {
        PlayHistoryStatuses(statuses, actions.chooseFolder, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@Composable
internal fun rememberAutoDetectAction(
    viewModel: SettingsViewModel,
    onReady: () -> Unit = {},
): () -> Unit = rememberAutoDetectActions(viewModel, onReady).scan

private class AutoDetectActions(
    val chooseFolder: (LastPlayedSource) -> Unit,
    val scan: () -> Unit,
)

@Composable
private fun rememberAutoDetectActions(
    viewModel: SettingsViewModel,
    onReady: () -> Unit = {},
    refreshStatusOnResume: Boolean = false,
): AutoDetectActions {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val result by viewModel.historyScan.collectAsState()
    val scanning by viewModel.historyScanning.collectAsState()
    val failed by viewModel.historyScanFailed.collectAsState()
    var presenting by rememberSaveable { mutableStateOf(false) }
    var askForAccess by rememberSaveable { mutableStateOf(false) }
    var awaitingAndroid by rememberSaveable { mutableStateOf(false) }

    val chooseFolder = rememberHistoryFolderPicker {
        presenting = true
        viewModel.scanPlayHistory(it)
    }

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
                } else if (refreshStatusOnResume && !presenting && !scanning) {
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
                Button(onClick = {
                    askForAccess = false
                    awaitingAndroid = true
                    if (!openAllFilesAccessSettings(context)) {
                        awaitingAndroid = false
                        viewModel.scanPlayHistory()
                    }
                }) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Open Android settings")
                }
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
        result != null || failed -> AutoDetectResultDialog(
            report = result,
            failed = failed,
            onDismiss = ::dismiss,
            onDone = {
                dismiss()
                onReady()
            },
            onRetry = { viewModel.scanPlayHistory() },
            onChooseFolder = chooseFolder,
        )
    }
    return AutoDetectActions(chooseFolder) {
        if (!presenting) {
            presenting = true
            if (viewModel.hasPlayHistoryStorageAccess()) viewModel.scanPlayHistory()
            else askForAccess = true
        }
    }
}

@Composable
private fun AutoDetectResultDialog(
    report: PlayHistoryScan?,
    failed: Boolean,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
    onRetry: () -> Unit,
    onChooseFolder: (LastPlayedSource) -> Unit,
) {
    val ready = report?.ready == true
    val needsLaunch = report?.conflictingHistory == true
    val title = when {
        ready -> "Auto Detect is ready"
        failed -> "Couldn’t check play history"
        else -> "No play history found"
    }
    val status = when {
        !ready -> DetectionStatus.Error
        needsLaunch -> DetectionStatus.Info
        else -> DetectionStatus.Success
    }
    val bodyHeight = (LocalConfiguration.current.screenHeightDp * 0.53f).dp

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetectionStatusIcon(status, size = 40.dp)
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = bodyHeight).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = when {
                        failed -> "Check storage access and try again."
                        needsLaunch -> "Launch a game to confirm which title to use."
                        ready -> "Launch a game from a connected source."
                        else -> "Launch a game from ES-DE, Cocoon, NeoStation, or RetroArch, then scan again."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                report?.lastPlayed?.let { LastPlayedSummary(it) }
                if (report?.limitedStorage == true) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DetectionStatusIcon(DetectionStatus.Info)
                        Text("Checked folders Game Twin can already access.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                val sources = report?.sources.orEmpty().ifEmpty {
                    localHistorySources.map { PlayHistorySourceStatus(it, PlayHistoryConnection.Unavailable) }
                }
                if (sources.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Sources", style = MaterialTheme.typography.titleSmall)
                        PlayHistoryStatuses(sources, onChooseFolder)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = if (ready) onDone else onRetry) {
                Text(if (ready) "Done" else "Scan again")
            }
        },
        dismissButton = { if (!ready) TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun LastPlayedSummary(title: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.primary.copy(alpha = 0.09f),
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.History, contentDescription = null, tint = colors.primary)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Last played", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
internal fun PlayHistoryStatuses(
    sources: List<PlayHistorySourceStatus>,
    onChooseFolder: (LastPlayedSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (sources.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.onSurface.copy(alpha = 0.06f),
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column {
            sources.forEachIndexed { index, source ->
                if (index > 0) {
                    Divider(Modifier.padding(horizontal = 12.dp), color = colors.onSurface.copy(alpha = 0.14f))
                }
                val status = when (source.state) {
                    PlayHistoryConnection.Connected -> DetectionStatus.Success
                    PlayHistoryConnection.Waiting -> DetectionStatus.Info
                    PlayHistoryConnection.Attention -> DetectionStatus.Warning
                    PlayHistoryConnection.Unavailable -> DetectionStatus.Unavailable
                }
                val canChoose = source.source != LastPlayedSource.ACHIEVEMENTS &&
                    source.source != LastPlayedSource.NOT_CONFIGURED
                val label = when (source.state) {
                    PlayHistoryConnection.Connected, PlayHistoryConnection.Waiting -> "Change folder"
                    else -> "Choose folder"
                }
                val action = if (canChoose) {
                    var focused by remember(source.source) { mutableStateOf(false) }
                    val outline = if (focused) Modifier.border(2.dp, colors.primary, MaterialTheme.shapes.small)
                        else Modifier
                    outline.onFocusChanged { focused = it.isFocused }.onPreviewKeyEvent { event ->
                        val key = event.nativeKeyEvent
                        if (key.keyCode != KeyEvent.KEYCODE_BUTTON_A) return@onPreviewKeyEvent false
                        if (key.action == KeyEvent.ACTION_UP && !key.isCanceled) onChooseFolder(source.source)
                        true
                    }.clickable(role = Role.Button, onClickLabel = label) {
                        onChooseFolder(source.source)
                    }
                } else Modifier
                Row(
                    Modifier.fillMaxWidth().then(action).padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    DetectionStatusIcon(status)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(source.source.historyLabel(), style = MaterialTheme.typography.titleSmall)
                        Text(source.state.label, style = MaterialTheme.typography.labelMedium, color = status.tint())
                        if (canChoose) {
                            Text("$label ›", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                        }
                        source.detail?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private enum class DetectionStatus(val icon: ImageVector) {
    Success(Icons.Filled.CheckCircle),
    Info(Icons.Filled.Info),
    Warning(Icons.Filled.Warning),
    Error(Icons.Filled.ErrorOutline),
    Unavailable(Icons.Filled.RemoveCircleOutline);

    @Composable
    fun tint(): Color {
        val colors = MaterialTheme.colorScheme
        val darkSurface = colors.surface.luminance() < 0.5f
        return when (this) {
            Success -> if (darkSurface) Color(0xFF86DBA6) else Color(0xFF19643C)
            Info -> if (darkSurface) Color(0xFFA0CDFA) else Color(0xFF205D90)
            Warning -> if (darkSurface) Color(0xFFF6C76B) else Color(0xFF845600)
            Error -> colors.error
            Unavailable -> colors.onSurfaceVariant
        }
    }
}

@Composable
private fun DetectionStatusIcon(status: DetectionStatus, size: Dp = 32.dp) {
    val tint = status.tint()
    Box(
        modifier = Modifier.size(size).background(tint.copy(alpha = 0.13f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(status.icon, contentDescription = null, tint = tint, modifier = Modifier.size(size - 14.dp))
    }
}
