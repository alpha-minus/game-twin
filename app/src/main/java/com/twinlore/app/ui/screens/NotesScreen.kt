package com.twinlore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.twinlore.app.ui.LocalCachedFocusColor
import com.twinlore.app.data.NotesRepository
import com.twinlore.app.data.local.VaultNote
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface NotesEntryPoint {
    fun notes(): NotesRepository
}

@Composable
internal fun NotesScreen(
    vaultId: String,
    modifier: Modifier = Modifier,
    onWantsKeyboard: (Boolean) -> Unit = {},
    contentFocusRequester: FocusRequester? = null,
) = key(vaultId) {
    val context = LocalContext.current.applicationContext
    val repository = remember {
        EntryPointAccessors.fromApplication(context, NotesEntryPoint::class.java).notes()
    }
    var draft by remember { mutableStateOf(repository.current(vaultId)) }
    LaunchedEffect(repository) {
        repository.observe(vaultId).collect { draft = repository.current(vaultId) ?: it }
    }
    val focus = LocalFocusManager.current
    DisposableEffect(Unit) { onDispose { onWantsKeyboard(false) } }
    val note = draft?.note ?: return@key
    fun edit(value: VaultNote) {
        draft = NotesRepository.Draft(value)
        repository.save(value)
    }

    val colors = MaterialTheme.colorScheme
    val accent = LocalCachedFocusColor.current?.value ?: colors.primary
    val tints = listOf(accent, Color(0xFF40B99B), Color(0xFFE9A13B), Color(0xFF9981EE))
    val names = listOf("Theme", "Mint", "Amber", "Violet")
    val selected = note.tint.takeIf { it in tints.indices } ?: 0
    var focused by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(colors.background).padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Notes", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            if (draft?.failed == true) {
                TextButton(onClick = { edit(note) }) { Text("Retry save", color = colors.error) }
            } else if (focused) {
                TextButton(onClick = { focus.clearFocus() }) { Text("Done") }
            }
            tints.forEachIndexed { index, color ->
                Box(
                    Modifier.size(40.dp).selectable(selected == index, role = Role.RadioButton) {
                        edit(note.copy(tint = index))
                    }.semantics { contentDescription = names[index] },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(28.dp)
                        .border(2.dp, if (selected == index) colors.onBackground else Color.Transparent, CircleShape)
                        .padding(5.dp).background(color, CircleShape))
                }
            }
        }
        BasicTextField(
            value = note.body,
            onValueChange = { edit(note.copy(body = it)) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(accent),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 12.dp)
                .background(tints[selected].copy(alpha = 0.12f), MaterialTheme.shapes.large)
                .padding(16.dp)
                .semantics { contentDescription = "Vault notes" }
                .then(if (contentFocusRequester != null) Modifier.focusRequester(contentFocusRequester) else Modifier)
                .onFocusChanged {
                    focused = it.isFocused
                    onWantsKeyboard(it.isFocused)
                },
            decorationBox = { field ->
                Box {
                    if (note.body.isEmpty()) Text("Write a note for this game…", color = colors.onSurfaceVariant)
                    field()
                }
            },
        )
    }
}
