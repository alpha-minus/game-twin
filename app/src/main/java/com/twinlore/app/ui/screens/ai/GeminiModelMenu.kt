package com.twinlore.app.ui.screens.ai

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.twinlore.app.data.SettingsRepository
import com.twinlore.app.data.ai.GeminiModelCatalog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@HiltViewModel
class GeminiModelMenuViewModel @Inject constructor(
    settings: SettingsRepository,
    catalog: GeminiModelCatalog,
) : ViewModel() {
    val models = settings.geminiApiKey.distinctUntilChanged().map { catalog.models(it) }
}

@Composable
internal fun GeminiModelMenu(
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    viewModel: GeminiModelMenuViewModel = hiltViewModel(),
) {
    val models by viewModel.models.collectAsState(initial = null)
    DropdownMenu(expanded = true, onDismissRequest = onDismiss) {
        if (models == null) {
            DropdownMenuItem(text = { Text("Refreshing models…") }, enabled = false, onClick = {})
        }
        val options = models.orEmpty()
        if (options.isNotEmpty() && selected.isNotBlank() && selected !in options) {
            DropdownMenuItem(
                text = { Text("Current model not listed: $selected") },
                enabled = false,
                onClick = {},
            )
        }
        options.forEach { model ->
            DropdownMenuItem(
                text = { Text(model) },
                trailingIcon = if (model == selected) {
                    { Icon(Icons.Filled.Check, contentDescription = "Selected") }
                } else null,
                onClick = {
                    onSelect(model)
                    onDismiss()
                },
            )
        }
    }
}
