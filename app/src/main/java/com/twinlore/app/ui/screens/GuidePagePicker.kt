package com.twinlore.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.twinlore.app.data.library.TocEntry

@Composable
internal fun GuidePagePicker(
    pages: Map<String, List<TocEntry>>,
    textColor: Color,
    focusColor: Color,
    onBack: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    var selected by remember(pages) { mutableStateOf(pages.keys.toSet()) }
    val allSelected = selected.size == pages.size
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Choose chapters", style = MaterialTheme.typography.titleMedium, color = textColor)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${selected.size} of ${pages.size} pages", Modifier.weight(1f), color = textColor)
            TextButton(onClick = { selected = if (allSelected) emptySet() else pages.keys.toSet() }) {
                Text(if (allSelected) "Deselect all" else "Select all", color = focusColor)
            }
        }
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(pages.keys.toList(), key = { it }) { url ->
                val checked = url in selected
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(checked, role = Role.Checkbox) {
                            selected = if (it) selected + url else selected - url
                        }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = focusColor,
                            uncheckedColor = textColor.copy(alpha = 0.7f)
                        )
                    )
                    Text(
                        pages.getValue(url).joinToString("\n") { it.label.ifBlank { url } },
                        modifier = Modifier.padding(start = 12.dp),
                        color = textColor
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text("Back", color = textColor) }
            Button(onClick = { onSave(selected) }, enabled = selected.isNotEmpty()) {
                Text("Save selected")
            }
        }
    }
}
