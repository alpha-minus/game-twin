package com.twinlore.app.ui.fold.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.twinlore.app.ui.LocalCachedFocusColor
import com.twinlore.app.ui.screens.ChecklistViewModel
import com.twinlore.app.ui.screens.checklist.ChecklistProgressRing
import com.twinlore.app.ui.screens.checklist.ChecklistTabBar
import com.twinlore.app.ui.screens.computeShownSections
import com.twinlore.app.ui.theme.ChecklistColorPalette

@Composable
internal fun FoldChecklistContent(
    vaultId: String?,
    active: Boolean,
    onWantsKeyboard: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (vaultId == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Choose a game in Library to use checklists.")
        }
        return
    }
    val deps = rememberPanelViewerDependencies()
    val accent = LocalCachedFocusColor.current?.value ?: MaterialTheme.colorScheme.primary
    val model = rememberOverlayViewModel("checklist:$vaultId") {
        ChecklistViewModel(
            deps.checklistRepository(), deps.vaultRepository(), deps.settingsRepository(),
            deps.savedTabRepository(), deps.checklistViewStateManager(),
        ).apply { load(vaultId, ChecklistColorPalette.closestTo(accent)) }
    }
    ChecklistPanel(model, active, onWantsKeyboard, modifier)
}

private enum class Kind(val label: String) { TAB("tab"), SECTION("section"), ITEM("item") }

private data class Edit(
    val kind: Kind,
    val id: String? = null,
    val name: String = "",
    val sectionId: String? = null,
    val color: Int = 0,
)

@Composable
internal fun ChecklistPanel(
    model: ChecklistViewModel,
    active: Boolean,
    onWantsKeyboard: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs by model.tabs.collectAsState()
    val tabId by model.activeTabId.collectAsState()
    val stats by model.completionByTabId.collectAsState()
    val groups by model.sectionsWithItems.collectAsState()
    val hideDone by model.hideCompleted.collectAsState()
    val tab = tabs.firstOrNull { it.id == tabId }
    if (tab == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val tint = ChecklistColorPalette.color(tab.color)
    var edit by remember(tab.id) { mutableStateOf<Edit?>(null) }
    var searching by remember(tab.id) { mutableStateOf(false) }
    var query by remember(tab.id) { mutableStateOf("") }
    val tabStrip = rememberLazyListState()
    LaunchedEffect(tab.id) {
        val layout = tabStrip.layoutInfo
        val visible = layout.visibleItemsInfo.any {
            it.key == tab.id && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
        }
        if (!visible) tabStrip.scrollToItem(tabs.indexOf(tab))
    }
    val list = key(tab.id, query.isNotBlank(), hideDone) { rememberLazyListState() }
    // Room emits the selected tab and its sections independently.
    val sections = remember(tab.id, groups) { groups.filter { it.section.tabId == tab.id } }
    val shown = remember(sections, hideDone, query) {
        computeShownSections(sections, hideDone, query.trim())
    }
    // Keep the drop visible until Room emits the persisted order.
    var pending by remember(shown) { mutableStateOf<ChecklistViewModel.SectionWithItems?>(null) }
    var drag by remember(list, active) { mutableStateOf<ChecklistDrag?>(null) }
    val edge = with(LocalDensity.current) { 24.dp.toPx() }
    LaunchedEffect(drag) { drag?.scrollAtEdge(edge) }
    val totals = remember(sections) { sections.associateBy { it.section.id } }
    var scrollTo by remember(tab.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(shown, scrollTo) {
        val id = scrollTo ?: return@LaunchedEffect
        var index = 0
        for (group in shown) {
            val itemIndex = group.items.indexOfFirst { it.id == id }
            if (group.section.id == id || itemIndex >= 0) {
                list.scrollToItem(index + itemIndex + 1)
                scrollTo = null
                break
            }
            index += 1 + if (group.section.expanded) group.items.size else 0
        }
    }
    fun clearFilters() {
        query = ""
        searching = false
        if (hideDone) model.toggleHideCompleted()
    }

    Column(modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        val target = edit
        if (target != null) {
            key(target) {
                ChecklistEditor(
                    target, active, onWantsKeyboard,
                    canDelete = target.id != null && (target.kind != Kind.TAB || tabs.size > 1),
                    onCancel = { edit = null },
                    onDelete = {
                        val id = requireNotNull(target.id)
                        when (target.kind) {
                            Kind.TAB -> model.deleteTab(id)
                            Kind.SECTION -> model.deleteSection(id)
                            Kind.ITEM -> model.deleteItem(id)
                        }
                        edit = null
                    },
                    onSave = { name, color ->
                        val id = target.id
                        edit = null
                        if (id == null) clearFilters()
                        when (target.kind) {
                            Kind.TAB -> if (id == null) model.createTab(name, color) else {
                                model.editTab(id, name, color)
                            }
                            Kind.SECTION -> if (id == null) {
                                model.createSection(name) { created ->
                                    scrollTo = created
                                    if (edit == null) edit = Edit(Kind.ITEM, sectionId = created)
                                }
                            } else model.renameSection(id, name)
                            Kind.ITEM -> if (id == null) {
                                model.addItem(requireNotNull(target.sectionId), name) { scrollTo = it }
                            } else model.renameItem(id, name)
                        }
                    },
                )
            }
        } else if (searching) {
            ChecklistInput("Search this tab", query, { query = it }, active, onWantsKeyboard,
                onClose = { searching = false; query = "" },
                onDone = { searching = false })
        } else {
            val strip: @Composable (Modifier) -> Unit = { width ->
                ChecklistTabBar(
                    tabs, tab.id, stats, model::selectTab, model::reorderTabs,
                    onAddTab = { edit = Edit(Kind.TAB, color = tabs.size % ChecklistColorPalette.SIZE) },
                    modifier = width,
                    state = tabStrip,
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // In landscape the panel can be under 300dp tall.
                val singleRow = maxWidth >= 460.dp
                val compactAdd = maxWidth < 350.dp || (singleRow && maxWidth < 490.dp)
                Column {
                    if (!singleRow) strip(Modifier)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (singleRow) strip(Modifier.weight(1f))
                        ChecklistProgressRing(
                            tabs, stats, tab.id, ringSize = 44.dp, strokeWidth = 3.dp,
                            showCaption = false, showHint = false,
                        )
                        IconButton(onClick = { edit = Edit(Kind.TAB, tab.id, tab.name, color = tab.color) }) {
                            Icon(Icons.Default.Edit, "Edit tab")
                        }
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Default.Search, "Search checklist")
                        }
                        val anyExpanded = sections.any { it.section.expanded }
                        IconButton(
                            onClick = model::toggleAllSectionsExpanded,
                            enabled = sections.isNotEmpty() && query.isBlank(),
                        ) {
                            Icon(
                                if (anyExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                                if (anyExpanded) "Collapse all" else "Expand all",
                            )
                        }
                        IconToggleButton(checked = hideDone, onCheckedChange = { model.toggleHideCompleted() }) {
                            if (hideDone) Icon(Icons.Default.VisibilityOff, "Show completed")
                            else Icon(Icons.Default.Visibility, "Hide completed")
                        }
                        if (!singleRow) Spacer(Modifier.weight(1f))
                        if (compactAdd) {
                            IconButton(onClick = { edit = Edit(Kind.SECTION) }) {
                                Icon(Icons.Default.Add, "Add section")
                            }
                        } else TextButton(onClick = { edit = Edit(Kind.SECTION) }) {
                            Icon(Icons.Default.Add, null)
                            Text("Section")
                        }
                    }
                }
            }
            if (query.isNotBlank()) {
                TextButton(onClick = { query = "" }) {
                    Text(query, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Default.Close, "Clear search")
                }
            }
        }

        val dragging = drag
        val dropped = pending
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 12.dp)) {
            if (shown.isEmpty() && target == null) {
                item {
                    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (sections.isEmpty()) {
                            Text("Add a section to start tracking items.")
                            FilledTonalButton(onClick = { edit = Edit(Kind.SECTION) }) { Text("Add section") }
                        } else {
                            Text(if (query.isNotBlank()) "No matches in this tab" else "No unfinished items")
                            TextButton(onClick = ::clearFilters) { Text("Show all") }
                        }
                    }
                }
            }
            shown.forEach { group ->
                val section = group.section
                val expanded = section.expanded || query.isNotBlank()
                val original = totals.getValue(section.id)
                item("section:${section.id}") {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().background(tint.copy(alpha = 0.13f), RoundedCornerShape(12.dp)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            Modifier.weight(1f).heightIn(min = 48.dp)
                                .clickable(enabled = query.isBlank()) { model.toggleSectionExpanded(section.id) }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                if (expanded) "Collapse section" else "Expand section", tint = tint)
                            Text(section.name, Modifier.weight(1f).padding(horizontal = 6.dp),
                                style = MaterialTheme.typography.titleSmall)
                            Text("${original.completedCount}/${original.totalCount}", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton({ edit = Edit(Kind.SECTION, section.id, section.name) }, enabled = target == null) {
                            Icon(Icons.Default.Edit, "Edit section ${section.name}")
                        }
                        IconButton({
                            if (!section.expanded) model.toggleSectionExpanded(section.id)
                            edit = Edit(Kind.ITEM, sectionId = section.id)
                        }, enabled = target == null) { Icon(Icons.Default.Add, "Add item to ${section.name}") }
                    }
                }
                if (expanded) {
                    val rows = dragging?.takeIf { it.sectionId == section.id }?.order
                        ?: dropped?.takeIf { it.section.id == section.id }?.items
                        ?: group.items
                    items(rows, key = { "item:${it.id}" }) { entry ->
                        val moving = dragging?.takeIf { it.itemId == entry.id }
                        Row(
                            Modifier.fillMaxWidth()
                                .zIndex(if (moving == null) 0f else 1f)
                                .graphicsLayer { translationY = moving?.translation ?: 0f }
                                .background(if (moving != null) MaterialTheme.colorScheme.surfaceVariant else tint.copy(alpha = 0.06f)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (group.items.size > 1 && target == null && !searching && active) {
                                ChecklistReorderHandle(entry, group, list, onDrag = { drag = it }) { ordered ->
                                    pending = group.copy(items = ordered)
                                    model.reorderItems(section.id, reorderedChecklistIds(original.items, ordered))
                                }
                            }
                            Row(
                                Modifier.weight(1f).heightIn(min = 48.dp)
                                    .toggleable(entry.completed, role = Role.Checkbox, onValueChange = { model.toggleItem(entry.id) })
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(entry.completed, null, colors = CheckboxDefaults.colors(checkedColor = tint))
                                Text(entry.title, Modifier.padding(start = 12.dp),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (entry.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    textDecoration = if (entry.completed) TextDecoration.LineThrough else TextDecoration.None)
                            }
                            IconButton({ edit = Edit(Kind.ITEM, entry.id, entry.title) }, enabled = target == null) {
                                Icon(Icons.Default.Edit, "Edit item ${entry.title}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistEditor(
    target: Edit,
    active: Boolean,
    onWantsKeyboard: (Boolean) -> Unit,
    canDelete: Boolean,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onSave: (String, Int) -> Unit,
) {
    var name by remember { mutableStateOf(target.name) }
    var color by remember { mutableStateOf(target.color) }
    var confirming by remember { mutableStateOf(false) }
    if (confirming) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val suffix = if (target.kind == Kind.ITEM) "" else " and its contents"
            Text("Delete “${target.name}”$suffix?", Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
            TextButton(onClick = { confirming = false }) { Text("Cancel") }
            TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        }
        return
    }
    val verb = if (target.id == null) "New" else "Edit"
    val limit = if (target.kind == Kind.ITEM) 200 else 50
    ChecklistInput(
        "$verb ${target.kind.label}", name, { name = it.take(limit) }, active, onWantsKeyboard,
        onClose = onCancel,
        onDone = { if (name.isNotBlank()) onSave(name.trim(), color) },
        onDelete = if (canDelete) ({ confirming = true }) else null,
    )
    if (target.kind == Kind.TAB) {
        LazyRow {
            items(ChecklistColorPalette.SIZE) { index ->
                Box(
                    Modifier.size(44.dp)
                        .selectable(color == index, role = Role.RadioButton) { color = index }
                        .semantics { contentDescription = ChecklistColorPalette.name(index) }
                        .padding(6.dp).background(ChecklistColorPalette.color(index), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (index == color) Icon(Icons.Default.Check, null, tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ChecklistInput(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    active: Boolean,
    onWantsKeyboard: (Boolean) -> Unit,
    onClose: () -> Unit,
    onDone: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val requester = remember { FocusRequester() }
    val keyboard by rememberUpdatedState(onWantsKeyboard)
    if (active) {
        DisposableEffect(Unit) { onDispose { keyboard(false) } }
        LaunchedEffect(Unit) { requester.requestFocus() }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Cancel") }
        OutlinedTextField(
            value, onChange,
            modifier = Modifier.weight(1f).focusRequester(requester)
                .onFocusChanged { if (active) keyboard(it.isFocused) },
            label = { Text(label, maxLines = 1) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
        )
        IconButton(onClick = onDone, enabled = value.isNotBlank()) { Icon(Icons.Default.Check, "Done") }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
