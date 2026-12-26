package com.twinlore.app.ui.fold.guide

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.twinlore.app.domain.ChecklistItem
import com.twinlore.app.ui.screens.ChecklistViewModel.SectionWithItems

// The repository assigns consecutive sort positions. Send the entire section,
// filling only the visible slots so a filter never moves the hidden items.
internal fun reorderedChecklistIds(all: List<ChecklistItem>, visible: List<ChecklistItem>): List<String> {
    val slots = visible.mapTo(mutableSetOf()) { it.id }
    val ordered = visible.iterator()
    return all.map { if (it.id in slots) ordered.next().id else it.id }
}

internal class ChecklistDrag(
    private val list: LazyListState,
    val sectionId: String,
    val itemId: String,
    initial: List<ChecklistItem>,
) {
    var order by mutableStateOf(initial)
        private set
    private fun row() = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "item:$itemId" }
    private var top by mutableFloatStateOf(row()?.offset?.toFloat() ?: 0f)
    val translation: Float
        get() {
            val dy = top - (row()?.offset ?: 0)
            return when {
                order.first().id == itemId && dy < 0 -> 0f
                order.last().id == itemId && dy > 0 -> 0f
                else -> dy
            }
        }

    fun move(delta: Float) {
        top += delta
        val current = row() ?: return
        val from = order.indexOfFirst { it.id == itemId }
        // Wait for LazyColumn to place the last swap before measuring again.
        val visible = list.layoutInfo.visibleItemsInfo
        // Use the leading edge and the neighbor's actual midpoint. Titles
        // can wrap, so a fixed distance per row would drift on long lists.
        val leadingEdge = if (top > current.offset) top + current.size else top
        var to = from
        val direction = if (top > current.offset) 1 else -1
        while (to + direction in order.indices) {
            val next = to + direction
            val neighbor = visible.firstOrNull { it.index == current.index + next - from } ?: break
            if (neighbor.key != "item:${order[next].id}") break
            if ((leadingEdge - (neighbor.offset + neighbor.size / 2f)) * direction <= 0) break
            to = next
        }
        if (to != from) order = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    suspend fun scrollAtEdge(edge: Float) {
        while (true) {
            withFrameNanos { }
            val item = row() ?: return
            val layout = list.layoutInfo
            val center = top + item.size / 2f
            val distance = when {
                center > layout.viewportEndOffset - edge && order.last().id != itemId ->
                    center + edge - layout.viewportEndOffset
                center < layout.viewportStartOffset + edge && order.first().id != itemId ->
                    center - edge - layout.viewportStartOffset
                else -> 0f
            }
            if (distance != 0f && list.scrollBy(distance.coerceIn(-edge, edge) / 3) != 0f) move(0f)
        }
    }
}

@Composable
internal fun ChecklistReorderHandle(
    entry: ChecklistItem,
    group: SectionWithItems,
    list: LazyListState,
    onDrag: (ChecklistDrag?) -> Unit,
    onCommit: (List<ChecklistItem>) -> Unit,
) {
    val index = group.items.indexOfFirst { it.id == entry.id }
    fun moveBy(delta: Int): Boolean {
        onCommit(group.items.toMutableList().apply { add(index + delta, removeAt(index)) })
        return true
    }
    val commit by rememberUpdatedState(onCommit)
    val updateDrag by rememberUpdatedState(onDrag)
    Icon(
        Icons.Default.DragIndicator,
        contentDescription = "Reorder ${entry.title}",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(48.dp)
            .semantics {
                customActions = buildList {
                    if (index > 0) add(CustomAccessibilityAction("Move up") { moveBy(-1) })
                    if (index < group.items.lastIndex) add(CustomAccessibilityAction("Move down") { moveBy(1) })
                }
            }
            .pointerInput(list, group, entry.id) {
                var drag: ChecklistDrag? = null
                fun finish() {
                    drag = null
                    updateDrag(null)
                }
                try {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            drag = ChecklistDrag(list, group.section.id, entry.id, group.items)
                            updateDrag(drag)
                        },
                        onDrag = { change, delta ->
                            change.consume()
                            drag?.move(delta.y)
                        },
                        onDragCancel = ::finish,
                        onDragEnd = {
                            drag?.let { if (it.order != group.items) commit(it.order) }
                            finish()
                        },
                    )
                } finally {
                    if (drag != null) finish()
                }
            }
            .padding(12.dp),
    )
}
