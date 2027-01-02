package com.twinlore.app.ui.screens

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.twinlore.app.ui.navigation.NavigableMenuItem
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun PlayHistoryLogSetting(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        exporting = true
        scope.launch {
            val message = try {
                viewModel.exportPlayHistoryDiagnostics(uri)
                "Auto Detect log saved."
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                "Could not save the Auto Detect log."
            } finally {
                exporting = false
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
    NavigableMenuItem(
        text = "Export Auto Detect log",
        focusId = "settings_export_play_history_log",
        enabled = !exporting,
        onClick = {
            try {
                picker.launch("Game-Twin-Auto-Detect-${LocalDate.now()}.txt")
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "A document picker is unavailable.", Toast.LENGTH_SHORT).show()
            }
        },
    )
}
