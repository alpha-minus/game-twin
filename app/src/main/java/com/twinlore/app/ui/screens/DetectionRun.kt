package com.twinlore.app.ui.screens

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Main-thread ownership of the library check. A cancelled job can finish after a new press. */
internal class DetectionRun {
    private var owner: Job? = null
    private val active = MutableStateFlow(false)
    val running = active.asStateFlow()

    fun begin(job: Job) {
        owner = job
        active.value = true
    }

    fun finish(job: Job) {
        if (owner !== job) return
        owner = null
        active.value = false
    }

    fun cancel(): Boolean {
        val job = owner ?: return false
        finish(job)
        job.cancel()
        return true
    }
}
