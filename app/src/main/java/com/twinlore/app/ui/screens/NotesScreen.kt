package com.twinlore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.twinlore.app.ui.screens.offline.ScrollIndicatorChip
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.twinlore.app.data.SettingsRepository
import com.twinlore.app.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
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
    fun settingsRepository(): SettingsRepository
    @ApplicationScope fun notesScope(): CoroutineScope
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
    val settings = remember { deps.settingsRepository() }
    val savedZoom by settings.notesTextZoom.collectAsState(initial = 1f)
    var draft by remember { mutableStateOf(repository.current(vaultId)) }
    LaunchedEffect(repository) {
        repository.observe(vaultId).collect { draft = repository.current(vaultId) ?: it }
    }
    val note = draft?.note ?: return
    fun edit(value: VaultNote) {
        draft = NotesRepository.Draft(value)
        repository.save(value)
    }

    NotesContent(note, draft?.failed == true, ::edit, modifier, onWantsKeyboard, contentFocusRequester, savedZoom) {
        deps.notesScope().launch { settings.setNotesTextZoom(it) }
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
    savedZoom: Float,
    imeInsets: WindowInsets = WindowInsets.ime,
    onZoomFinished: (Float) -> Unit,
) {
    val focus = LocalFocusManager.current
    DisposableEffect(Unit) { onDispose { onWantsKeyboard(false) } }
    val palette = com.twinlore.app.ui.LocalThemePalette.current
    var zoom by remember(savedZoom) { mutableFloatStateOf(savedZoom) }
    val finishZoom by rememberUpdatedState(onZoomFinished)
    val body = MaterialTheme.typography.bodyLarge
    val style = body.copy(color = palette.foreground, fontSize = body.fontSize * zoom, lineHeight = body.lineHeight * zoom)
    val colors = MaterialTheme.colorScheme
    val accent = LocalCachedFocusColor.current?.value ?: colors.primary
    var focused by remember { mutableStateOf(false) }
    // Notes only exists while selected. Give it the same hit-test priority as other active tabs.
    FocusableTabContainer(isActive = true) {
        Column(modifier.fillMaxSize().background(palette.background).windowInsetsPadding(imeInsets)) {
            val scroll = rememberScrollState()
            val scope = rememberCoroutineScope()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                BasicTextField(
                    value = note.body,
                    onValueChange = { edit(note.copy(body = it)) },
                    textStyle = style,
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier.fillMaxSize()
                        .pointerInput(savedZoom) {
                            // Only claim multi-touch. Leave ordinary taps, selection and scrolling to the editor.
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                var pinching = false
                                val start = zoom
                                try {
                                    do {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        if (event.changes.count { it.pressed } >= 2) {
                                            pinching = true
                                            zoom = (zoom * event.calculateZoom()).coerceIn(0.5f, 3f)
                                        }
                                        if (pinching) event.changes.forEach { it.consume() }
                                    } while (event.changes.any { it.pressed })
                                } finally {
                                    if (pinching && zoom != start) finishZoom(zoom)
                                }
                            }
                        }
                        .verticalScroll(scroll)
                        .semantics { contentDescription = "Vault notes" }
                        .then(if (contentFocusRequester != null) Modifier.focusRequester(contentFocusRequester) else Modifier)
                        .onFocusChanged {
                            focused = it.isFocused
                            onWantsKeyboard(it.isFocused)
                        },
                    decorationBox = { field ->
                        Box(Modifier.fillMaxSize().padding(16.dp)) {
                            if (note.body.isEmpty()) Text("Write a note for this game…", style = style, color = palette.foreground.copy(alpha = 0.6f))
                            field()
                        }
                    },
                )
                if (scroll.maxValue in 1 until Int.MAX_VALUE) {
                    ScrollIndicatorChip(
                        scrollY = scroll.value,
                        maxScroll = scroll.maxValue,
                        topInset = 4.dp,
                        bottomInset = 4.dp,
                        onScrollTo = { y -> scope.launch { scroll.scrollTo(y) } },
                    )
                }
            }
            if (failed || focused) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (failed) {
                        TextButton(onClick = { edit(note) }) { Text("Retry save", color = colors.error) }
                    }
                    Spacer(Modifier.weight(1f))
                    if (focused) {
                        TextButton(onClick = { focus.clearFocus() }) { Text("Done") }
                    }
                }
            }
        }
    }
}
