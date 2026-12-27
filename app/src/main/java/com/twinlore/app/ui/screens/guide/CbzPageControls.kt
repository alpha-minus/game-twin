package com.twinlore.app.ui.screens.guide

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.twinlore.app.domain.PdfPageBookmark

// All controls use printed (one-based) page numbers. Only the reader indexes the ZIP.
@Composable
internal fun CbzPageControls(
    reader: CbzReaderState,
    bookmarks: List<PdfPageBookmark>,
    error: String?,
    canDeleteBookmark: Boolean,
    onDeleteBookmark: (PdfPageBookmark) -> Unit,
    modifier: Modifier = Modifier,
) {
    val page = reader.page
    val count = reader.count
    val seeking = reader.seeking
    val preview = reader.preview
    Surface(modifier.fillMaxWidth().imePadding(), tonalElevation = 4.dp) {
        Column(Modifier.padding(horizontal = 12.dp)) {
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { reader.showPanel(if (reader.panel == CbzPanel.Jump) null else CbzPanel.Jump) },
                    enabled = count > 1 && seeking == null,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("$preview / $count", maxLines = 1)
                    if (count > 1) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Default.Edit, "Jump to page", Modifier.size(16.dp))
                    }
                }
                if (count > 1) {
                    Slider(
                        value = seeking ?: page.toFloat(),
                        onValueChange = reader::seek,
                        onValueChangeFinished = reader::finishSeek,
                        valueRange = 1f..count.toFloat(),
                        modifier = Modifier.weight(1f).semantics {
                            contentDescription = "Page"
                            stateDescription = "$preview of $count"
                        },
                    )
                }
            }
            when (reader.panel) {
                CbzPanel.Jump -> JumpToPage(reader)
                CbzPanel.Bookmarks -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Bookmarks", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { reader.showPanel(null) }) {
                            Icon(Icons.Default.Close, "Close bookmarks")
                        }
                    }
                    val pages = remember(bookmarks, count) {
                        bookmarks.filter { it.pageNumber in 1..count }.sortedBy { it.pageNumber }
                    }
                    if (pages.isEmpty()) {
                        Text("No bookmarked pages yet", Modifier.padding(bottom = 16.dp))
                    } else {
                        LazyColumn(Modifier.heightIn(max = 224.dp)) {
                            items(pages, key = { it.id }) { item ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = { reader.navigate(item.pageNumber) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(item.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (item.pageNumber == page) Icon(Icons.Default.Check, "Current page")
                                    }
                                    IconButton(
                                        onClick = { onDeleteBookmark(item) },
                                        enabled = canDeleteBookmark,
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, "Delete bookmark ${item.name}")
                                    }
                                }
                            }
                        }
                    }
                }
                null -> Unit
            }
        }
    }
}

@Composable
private fun JumpToPage(reader: CbzReaderState) {
    var input by remember { mutableStateOf("") }
    val target = reader.jumpTarget(input)
    val focus = remember { FocusRequester() }
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = input,
            onValueChange = { if (it.all(Char::isDigit)) input = it },
            label = { Text("Page 1–${reader.count}") },
            singleLine = true,
            isError = input.isNotEmpty() && target == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { target?.let(reader::navigate) }),
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        TextButton(onClick = { target?.let(reader::navigate) }, enabled = target != null) { Text("Go") }
        IconButton(onClick = { reader.showPanel(null) }) { Icon(Icons.Default.Close, "Cancel jump") }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
