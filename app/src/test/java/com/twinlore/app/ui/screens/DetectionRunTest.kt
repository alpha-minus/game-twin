package com.twinlore.app.ui.screens

import kotlinx.coroutines.Job
import org.junit.Assert.*
import org.junit.Test

class DetectionRunTest {
    @Test
    fun cancellingReleasesButtonImmediatelyAndLateCleanupCannotStopNextRun() {
        val run = DetectionRun()
        val first = Job()
        assertFalse(run.cancel())
        run.begin(first)
        assertTrue(run.running.value)
        assertTrue(run.cancel())
        assertFalse(run.running.value)
        assertTrue(first.isCancelled)
        val second = Job()
        run.begin(second)
        run.finish(first)
        assertTrue(run.running.value)
        assertTrue(second.isActive)
        run.finish(second)
        assertFalse(run.running.value)
        assertFalse(run.cancel())
        second.complete()
    }
}
