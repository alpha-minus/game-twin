package com.twinlore.app.data

import android.content.Context
import android.net.Uri
import android.os.Build
import com.twinlore.app.BuildConfig
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Retains recent detection decisions across restarts. Callers pass only diagnostic facts. */
internal class PlayHistoryDiagnostics(private val context: Context) {
    private val preferences by lazy { context.getSharedPreferences("play_history_diagnostics", Context.MODE_PRIVATE) }

    @Synchronized
    fun record(stage: String, detail: String) {
        val entries = events().lines().filter { it.isNotEmpty() }
        val message = "$stage · $detail"
        val previous = entries.lastOrNull { it.substringAfter(' ').startsWith("$stage · ") }
        val now = Instant.now()
        if (previous != null && previous.substringAfter(' ') == message) {
            val age = Duration.between(Instant.parse(previous.substringBefore(' ')), now).seconds
            if (age in 0..59) return
        }
        val updated = (entries.takeLast(MAX_EVENTS - 1) + "$now $message").joinToString("\n")
        preferences.edit().putString("events", updated).apply()
    }

    suspend fun export(destination: Uri, configuration: String) = withContext(Dispatchers.IO) {
        val report = buildString {
            appendLine("Game Twin Auto Detect diagnostics")
            appendLine("Exported ${Instant.now()}")
            appendLine("Game Twin ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Time zone ${ZoneId.systemDefault().id}")
            appendLine(configuration)
            appendLine()
            appendLine(events().ifEmpty { "No detection events recorded yet." })
        }
        checkNotNull(context.contentResolver.openOutputStream(destination, "wt")).bufferedWriter(Charsets.UTF_8)
            .use { it.write(report) }
    }

    private fun events(): String = preferences.getString("events", "").orEmpty()

    private companion object {
        const val MAX_EVENTS = 120
    }
}
