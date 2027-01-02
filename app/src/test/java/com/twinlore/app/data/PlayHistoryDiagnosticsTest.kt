package com.twinlore.app.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PlayHistoryDiagnosticsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `export retains a bounded history after reopening and collapses repeated events`() = runTest {
        val log = PlayHistoryDiagnostics(context)
        repeat(121) { log.record("read", "Status $it") }
        log.record("watch", "File changed")
        log.record("read", "Status 120")

        val target = File(context.cacheDir, "auto-detect-test.txt")
        PlayHistoryDiagnostics(context).export(Uri.fromFile(target), "Automatic mode true")

        val report = target.readText()
        assertTrue(report.contains("Game Twin Auto Detect diagnostics"))
        assertTrue(report.contains("Automatic mode true"))
        assertTrue(report.contains("read · Status 120"))
        assertFalse(report.contains("read · Status 0"))
        assertEquals(120, report.lineSequence().count { "read · Status" in it || "watch · File changed" in it })
        assertEquals(1, report.lineSequence().count { it.endsWith("read · Status 120") })
    }

    @Test
    fun `shows direct and Android document folders using readable storage names`() {
        assertEquals("Internal storage/ES-DE", playHistoryFolderLabel(context, "file:///storage/emulated/0/ES-DE"))
        assertEquals("SD card (AB12-CD34)/Emulation/NeoStation", playHistoryFolderLabel(
            context, "content://com.android.externalstorage.documents/tree/AB12-CD34%3AEmulation%2FNeoStation",
        ))
        assertEquals("Internal storage/ES-DE", playHistoryFolderLabel(
            context, "content://com.android.externalstorage.documents/tree/primary%3AES-DE",
        ))
        assertEquals("Internal storage", playHistoryFolderLabel(context, "file:///sdcard"))
    }
}
