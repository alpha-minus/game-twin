package com.twinlore.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.twinlore.app.R
import java.io.File
import java.io.IOException

@Composable
internal fun TutorialVideo(name: String, content: @Composable (File) -> Unit) {
    val context = LocalContext.current.applicationContext
    var attempt by remember(name) { mutableIntStateOf(0) }
    var file by remember(name) { mutableStateOf<File?>(null) }
    var percent by remember(name, attempt) { mutableIntStateOf(-1) }
    var failed by remember(name, attempt) { mutableStateOf(false) }
    LaunchedEffect(name, attempt) {
        val store = TutorialStore(File(context.noBackupFilesDir, "tutorials-v1"), bundled = {
            context.assets.open("tutorials-v1.json").bufferedReader().use { it.readText() }
        })
        try {
            file = store.load(name) { percent = it }
        } catch (_: IOException) {
            failed = true
        }
    }
    val ready = file
    when {
        ready != null -> content(ready)
        failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.tutorial_unavailable))
            TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.tutorial_retry)) }
        }
        percent < 0 -> CircularProgressIndicator()
        else -> Text(stringResource(R.string.tutorial_downloading, percent))
    }
}
