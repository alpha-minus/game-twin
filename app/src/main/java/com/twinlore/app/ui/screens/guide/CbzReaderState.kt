package com.twinlore.app.ui.screens.guide

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

internal enum class CbzPanel { Jump, Bookmarks }

/** The reader, bookmarks and persisted position all use one-based page numbers. */
internal class CbzReaderState(val count: Int, lastPage: Int) {
    var page by mutableStateOf(lastPage.coerceIn(1, count.coerceAtLeast(1)))
        private set
    var seeking by mutableStateOf<Float?>(null)
        private set
    var panel by mutableStateOf<CbzPanel?>(null)
        private set
    var interaction by mutableStateOf(0)
        private set

    val preview get() = seeking?.roundToInt() ?: page
    val canAutoHide get() = panel == null && seeking == null

    fun seek(value: Float) {
        if (count > 1) seeking = value.coerceIn(1f, count.toFloat())
    }

    fun finishSeek() {
        if (seeking != null) navigate(preview)
    }

    fun navigate(number: Int) {
        if (number !in 1..count) return
        page = number
        showPanel(null)
    }

    fun showPanel(value: CbzPanel?) {
        seeking = null
        panel = value
        interaction++
    }

    fun jumpTarget(input: String) = input.toIntOrNull()?.takeIf { it in 1..count }
}
