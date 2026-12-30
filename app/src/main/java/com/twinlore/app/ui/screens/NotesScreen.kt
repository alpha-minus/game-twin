package com.twinlore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.twinlore.app.ui.navigation.FocusableTabContainer
import com.twinlore.app.ui.LocalCachedFocusColor
import com.twinlore.app.data.AppFont
import com.twinlore.app.data.SettingsRepository
import com.twinlore.app.ui.fold.guide.FontRow
import kotlinx.coroutines.launch
import com.twinlore.app.data.NotesRepository
import com.twinlore.app.data.local.VaultNote
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface NotesEntryPoint {
    fun settings(): SettingsRepository
    fun notes(): NotesRepository
}

@Composable
internal fun NotesScreen(
    vaultId: String,
    modifier: Modifier = Modifier,
    onWantsKeyboard: (Boolean) -> Unit = {},
    contentFocusRequester: FocusRequester? = null,
) {
    key(vaultId) {
        VaultNotesEditor(vaultId, modifier, onWantsKeyboard, contentFocusRequester)
    }
}

@Composable
private fun VaultNotesEditor(
    vaultId: String,
    modifier: Modifier,
    onWantsKeyboard: (Boolean) -> Unit,
    contentFocusRequester: FocusRequester?,
) {
    val context = LocalContext.current.applicationContext
    val deps = remember {
        EntryPointAccessors.fromApplication(context, NotesEntryPoint::class.java)
    }
    val repository = remember { deps.notes() }
    val settings = remember { deps.settings() }
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf(repository.current(vaultId)) }
    LaunchedEffect(repository) {
        repository.observe(vaultId).collect { draft = repository.current(vaultId) ?: it }
    }
    val note = draft?.note ?: return
    fun edit(value: VaultNote) {
        draft = NotesRepository.Draft(value)
        repository.save(value)
    }

    NotesContent(note, draft?.failed == true, ::edit, modifier, onWantsKeyboard, contentFocusRequester) {
        val size by settings.appTextSize.collectAsState(initial = 100)
        val font by settings.appFont.collectAsState(initial = AppFont.DEFAULT)
        AppTextSizeRow(size) { scope.launch { settings.setAppTextSize(it) } }
        FontRow(font) { scope.launch { settings.setAppFont(it) } }
    }
}

@Composable
internal fun NotesContent(
    note: VaultNote,
    failed: Boolean,
    edit: (VaultNote) -> Unit,
    modifier: Modifier,
    onWantsKeyboard: (Boolean) -> Unit,
    contentFocusRequester: FocusRequester?,
    textOptions: @Composable () -> Unit,
) {
    val focus = LocalFocusManager.current
    DisposableEffect(Unit) { onDispose { onWantsKeyboard(false) } }
    val colors = MaterialTheme.colorScheme
    val accent = LocalCachedFocusColor.current?.value ?: colors.primary
    var showTextOptions by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    // Notes only exists while selected. Give it the same hit-test priority as other active tabs.
    FocusableTabContainer(isActive = true) {
        Column(modifier.fillMaxSize().background(colors.background).padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            BasicTextField(
                value = note.body,
                onValueChange = { edit(note.copy(body = it)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .background(colors.surfaceVariant, MaterialTheme.shapes.large)
                    .semantics { contentDescription = "Vault notes" }
                    .then(if (contentFocusRequester != null) Modifier.focusRequester(contentFocusRequester) else Modifier)
                    .onFocusChanged {
                        focused = it.isFocused
                        if (focused) showTextOptions = false
                        onWantsKeyboard(it.isFocused)
                    },
                decorationBox = { field ->
                    Box(Modifier.fillMaxSize().padding(16.dp)) {
                        if (note.body.isEmpty()) Text("Write a note for this game…", color = colors.onSurfaceVariant)
                        field()
                    }
                },
            )
            if (showTextOptions) textOptions()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (failed) {
                    TextButton(onClick = { edit(note) }) { Text("Retry save", color = colors.error) }
                }
                Spacer(Modifier.weight(1f))
                if (focused) {
                    TextButton(onClick = { focus.clearFocus() }) { Text("Done") }
                }
                TextButton(onClick = {
                    focus.clearFocus()
                    showTextOptions = !showTextOptions
                }) { Text(if (showTextOptions) "Close" else "Text settings") }
            }
        }
    }
}
