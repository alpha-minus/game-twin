package com.twinlore.app.ui.screens.guide

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.twinlore.app.data.CbzArchive
import com.twinlore.app.data.SavedTabRepository
import com.twinlore.app.data.library.ResourceResolver
import com.twinlore.app.domain.SavedTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import java.io.File
import kotlin.math.roundToInt

@Composable
internal fun CbzViewer(
    guide: SavedTab,
    resolver: ResourceResolver,
    tabs: SavedTabRepository,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var book by remember { mutableStateOf<Pair<File, List<String>>?>(null) }
    var openError by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(0) }

    LaunchedEffect(guide.resourceId) {
        var copy: File? = null
        try {
            // Document providers may only offer a stream. ZipFile needs seekable storage.
            val opened = withContext(Dispatchers.IO) {
                val uri = guide.resourceId?.let { resolver.resolve(it) } ?: error("CBZ unavailable")
                val file = if (uri.scheme == "file") File(requireNotNull(uri.path)) else {
                    val tmp = File.createTempFile("cbz_", ".cbz", context.cacheDir)
                    copy = tmp
                    requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                        tmp.outputStream().use { input.copyTo(it) }
                    }
                    tmp
                }
                file to CbzArchive.pages(file)
            }
            page = (guide.lastPdfPage - 1).coerceIn(0, opened.second.lastIndex)
            book = opened
            awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            openError = "Cannot open CBZ. Check that the archive contains readable images."
        } finally {
            copy?.delete()
        }
    }

    Column(Modifier.fillMaxSize()) {
        val count = book?.second?.size ?: 0
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("Guides") }
            Spacer(Modifier.weight(1f))
            TextButton(enabled = page > 0, onClick = { page-- }) { Text("Prev") }
            Text(if (count > 0) "${page + 1} / $count" else "CBZ")
            TextButton(enabled = page + 1 < count, onClick = { page++ }) { Text("Next") }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val current = book
            when {
                current != null -> key(page) {
                    var image by remember { mutableStateOf<File?>(null) }
                    var failed by remember { mutableStateOf(false) }
                    val index = page
                    LaunchedEffect(Unit) {
                        var temp: File? = null
                        try {
                            image = withContext(Dispatchers.IO) {
                                val name = current.second[index]
                                val file = File.createTempFile("page_", "." + name.substringAfterLast('.'), context.cacheDir)
                                temp = file
                                CbzArchive.extractPage(current.first, name, file)
                                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                BitmapFactory.decodeFile(file.path, bounds)
                                require(bounds.outWidth > 0 && bounds.outHeight > 0)
                                file
                            }
                            tabs.updatePdfState(guide.id, index + 1, 0f)
                            awaitCancellation()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failed = true
                        } finally {
                            temp?.delete()
                        }
                    }
                    when {
                        failed -> Text("Cannot read page ${index + 1}")
                        image == null -> CircularProgressIndicator()
                        else -> ZoomableAsyncImage(
                            model = image,
                            contentDescription = "Page ${index + 1}",
                            modifier = Modifier.fillMaxSize(),
                            state = rememberZoomableImageState(rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 8f)))
                        )
                    }
                }
                openError != null -> Text(openError.orEmpty(), Modifier.padding(16.dp))
                else -> CircularProgressIndicator()
            }
        }
        if (count > 1) {
            var seeking by remember { mutableStateOf<Float?>(null) }
            Slider(
                value = seeking ?: page.toFloat(),
                onValueChange = { seeking = it },
                onValueChangeFinished = {
                    seeking?.let { page = it.roundToInt() }
                    seeking = null
                },
                valueRange = 0f..(count - 1).toFloat(),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}
