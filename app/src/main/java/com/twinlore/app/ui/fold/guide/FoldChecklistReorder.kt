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

// The repository assigns consecutive sort positions. Send the entire list,
// filling only the visible slots so a filter never moves the hidden items.
internal fun <T> reorderedChecklistIds(all: List<T>, visible: List<T>, id: (T) -> String): List<String> {
    val slots = visible.mapTo(mutableSetOf(), id)
    val ordered = visible.iterator()
    return all.map { if (id(it) in slots) id(ordered.next()) else id(it) }
}

internal class ChecklistDrag<T>(
    private val list: LazyListState,
    val rowKey: String,
    initial: List<T>,
    private val key: (T) -> String,
) {
    var order by mutableStateOf(initial)
        private set
    private fun row() = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == rowKey }
    private var top by mutableFloatStateOf(row()?.offset?.toFloat() ?: 0f)
    val translation: Float
        get() {
            val dy = top - (row()?.offset ?: 0)
            return when {
                key(order.first()) == rowKey && dy < 0 -> 0f
                key(order.last()) == rowKey && dy > 0 -> 0f
                else -> dy
            }
        }

    fun move(delta: Float) {
        top += delta
        val current = row() ?: return
        val from = order.indexOfFirst { key(it) == rowKey }
        // Find headers by key even if a move arrives before the expanded
        // children disappear. Ignore neighbors still on the previous side.
        val visible = list.layoutInfo.visibleItemsInfo
        // Use the leading edge and the neighbor's actual midpoint. Titles
        // can wrap, so a fixed distance per row would drift on long lists.
        val leadingEdge = if (top > current.offset) top + current.size else top
        var to = from
        val direction = if (top > current.offset) 1 else -1
        while (to + direction in order.indices) {
            val next = to + direction
            val neighbor = visible.firstOrNull { it.key == key(order[next]) } ?: break
            if ((neighbor.index - current.index) * direction <= 0) break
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
                center > layout.viewportEndOffset - edge && key(order.last()) != rowKey ->
                    center + edge - layout.viewportEndOffset
                center < layout.viewportStartOffset + edge && key(order.first()) != rowKey ->
                    center - edge - layout.viewportStartOffset
                else -> 0f
            }
            if (distance != 0f && list.scrollBy(distance.coerceIn(-edge, edge) / 3) != 0f) move(0f)
        }
    }
}

@Composable
internal fun <T> ChecklistReorderHandle(
    label: String,
    entry: T,
    rows: List<T>,
    key: (T) -> String,
    list: LazyListState,
    onDrag: (ChecklistDrag<T>?) -> Unit,
    onCommit: (List<T>) -> Unit,
) {
    val index = rows.indexOf(entry)
    fun moveBy(delta: Int): Boolean {
        onCommit(rows.toMutableList().apply { add(index + delta, removeAt(index)) })
        return true
    }
    val commit by rememberUpdatedState(onCommit)
    val updateDrag by rememberUpdatedState(onDrag)
    Icon(
        Icons.Default.DragIndicator,
        contentDescription = "Reorder $label",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(48.dp)
            .semantics {
                customActions = buildList {
                    if (index > 0) add(CustomAccessibilityAction("Move up") { moveBy(-1) })
                    if (index < rows.lastIndex) add(CustomAccessibilityAction("Move down") { moveBy(1) })
                }
            }
            .pointerInput(list, rows, key(entry)) {
                var drag: ChecklistDrag<T>? = null
                fun finish() {
                    drag = null
                    updateDrag(null)
                }
                try {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            drag = ChecklistDrag(list, key(entry), rows, key)
                            updateDrag(drag)
                        },
                        onDrag = { change, delta ->
                            change.consume()
                            drag?.move(delta.y)
                        },
                        onDragCancel = ::finish,
                        onDragEnd = {
                            drag?.let { if (it.order != rows) commit(it.order) }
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
