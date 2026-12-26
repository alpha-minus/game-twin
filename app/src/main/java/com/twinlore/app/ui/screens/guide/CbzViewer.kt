package com.twinlore.app.ui.screens.guide

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.twinlore.app.data.CbzArchive
import com.twinlore.app.data.SavedTabRepository
import com.twinlore.app.data.library.ResourceResolver
import com.twinlore.app.domain.SavedTab
import com.twinlore.app.ui.MainViewModel.ControllerAction
import com.twinlore.app.ui.components.ViewerStepButton
import com.twinlore.app.ui.navigation.NavigableIconButton
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState

@Composable
internal fun CbzViewer(
    guide: SavedTab,
    resolver: ResourceResolver,
    tabs: SavedTabRepository,
    chromeVisible: Boolean,
    onChromeChange: (Boolean) -> Unit,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    chromeBelow: Dp = 0.dp,
    hostInteraction: Long = 0L,
    controllerActions: Flow<ControllerAction>? = null,
    contentFocusRequester: FocusRequester? = null,
    onShowGuidePicker: (() -> Unit)? = null,
    onWantsKeyboard: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    var book by remember { mutableStateOf<Pair<File, List<String>>?>(null) }
    var openError by remember { mutableStateOf<String?>(null) }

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

    val count = book?.second?.size ?: 0
    val reader = remember(book) { CbzReaderState(count, guide.lastPdfPage) }
    val page = reader.page
    val panel = reader.panel
    val changeChrome by rememberUpdatedState(onChromeChange)
    val wantsKeyboard by rememberUpdatedState(onWantsKeyboard)
    val scope = rememberCoroutineScope()
    val bookmarks by remember(guide.id, tabs) {
        tabs.observePageBookmarks(guide.id)
    }.collectAsState(initial = null)
    var swipePage by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var bookmarkError by remember { mutableStateOf<String?>(null) }

    fun tapPage() {
        if (panel != null) {
            reader.showPanel(null)
        } else changeChrome(!chromeVisible)
    }

    if (onShowGuidePicker != null) {
        BackHandler(enabled = isActive && panel != null) { tapPage() }
    }
    LaunchedEffect(isActive, reader, controllerActions) {
        if (!isActive || count == 0) return@LaunchedEffect
        controllerActions?.collect { action ->
            when (action) {
                ControllerAction.OPEN_FAVORITE_MENU -> onShowGuidePicker?.invoke()
                ControllerAction.OPEN_TOC -> reader.showPanel(CbzPanel.Bookmarks)
                ControllerAction.OPEN_FIND_ON_PAGE -> reader.showPanel(CbzPanel.Jump)
                ControllerAction.BROWSER_SCROLL_TO_TOP -> reader.navigate(1)
                ControllerAction.BROWSER_SCROLL_TO_END -> reader.navigate(count)
                ControllerAction.BROWSER_SCROLL_MARKER_NEXT,
                ControllerAction.BROWSER_NEXT_BOOKMARK,
                ControllerAction.BROWSER_SCROLL_MARKER_PREV,
                ControllerAction.BROWSER_PREV_BOOKMARK -> {
                    val forward = action == ControllerAction.BROWSER_SCROLL_MARKER_NEXT ||
                        action == ControllerAction.BROWSER_NEXT_BOOKMARK
                    val pages = bookmarks.orEmpty().map { it.pageNumber }.filter { it in 1..count }.sorted()
                    when {
                        pages.isEmpty() -> reader.showPanel(CbzPanel.Bookmarks)
                        forward -> reader.navigate(pages.firstOrNull { it > reader.page } ?: pages.first())
                        else -> reader.navigate(pages.lastOrNull { it < reader.page } ?: pages.last())
                    }
                }
                else -> return@collect
            }
            changeChrome(true)
        }
    }
    LaunchedEffect(isActive, chromeVisible) {
        if (!isActive || !chromeVisible) {
            reader.showPanel(null)
        }
    }
    LaunchedEffect(isActive, chromeVisible, reader.interaction, hostInteraction, reader.canAutoHide, saving) {
        if (isActive && chromeVisible && reader.canAutoHide && !saving) {
            delay(5000)
            changeChrome(false)
        }
    }
    DisposableEffect(panel == CbzPanel.Jump && isActive) {
        val editing = panel == CbzPanel.Jump && isActive
        if (editing) wantsKeyboard(true)
        onDispose { if (editing) wantsKeyboard(false) }
    }
    LaunchedEffect(swipePage, chromeVisible, isActive) {
        if (swipePage != null) {
            if (isActive && !chromeVisible) delay(1500)
            swipePage = null
        }
    }
    LaunchedEffect(bookmarkError) {
        if (bookmarkError != null) {
            delay(3000)
            bookmarkError = null
        }
    }

    Box(modifier.fillMaxSize()) {
        val current = book
        if (current == null) {
            CbzPlaceholder(openError, ::tapPage)
        } else key(current, page) {
            CbzPage(
                archive = current.first,
                entry = current.second[page - 1],
                page = page,
                onLoaded = { tabs.updatePdfState(guide.id, page, 0f) },
                onTap = ::tapPage,
                onSwipe = { dx, dy, threshold ->
                    if (reader.swipe(dx, dy, threshold) && !chromeVisible) swipePage = reader.page
                },
            )
        }
        AnimatedVisibility(
            visible = swipePage != null && !chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface) {
                Text("$page / $count", Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }
        }
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize().padding(bottom = chromeBelow),
        ) {
            Box(Modifier.fillMaxSize()) {
                Surface(tonalElevation = 4.dp) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp).heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onShowGuidePicker != null) {
                            NavigableIconButton(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "Guide picker",
                                onClick = onShowGuidePicker,
                                focusId = "cbz_guide_picker",
                                externalFocusRequester = contentFocusRequester,
                            )
                        }
                        Text(
                            guide.displayTitle,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (count > 1 && panel == null) {
                    Box(Modifier.align(Alignment.CenterStart).padding(start = 4.dp)) {
                        ViewerStepButton(Icons.Default.ChevronLeft, "Previous page", page > 1) {
                            reader.navigate(page - 1)
                        }
                    }
                    Box(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)) {
                        ViewerStepButton(Icons.Default.ChevronRight, "Next page", page < count) {
                            reader.navigate(page + 1)
                        }
                    }
                }
                if (count > 0) {
                    val saved = bookmarks?.firstOrNull { it.pageNumber == page }
                    CbzPageControls(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        reader = reader,
                        bookmarks = bookmarks.orEmpty(),
                        bookmarked = saved != null,
                        canToggle = bookmarks != null && !saving && reader.seeking == null,
                        error = bookmarkError,
                        onToggle = {
                            saving = true
                            scope.launch {
                                try {
                                    val result = if (saved == null) {
                                        tabs.addPdfPageBookmark(guide.vaultId, guide.id, "Page $page", page)
                                    } else {
                                        tabs.deletePdfPageBookmark(guide.vaultId, guide.id, saved.id)
                                    }
                                    if (result.isFailure()) bookmarkError = "Could not update bookmark"
                                } finally {
                                    saving = false
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CbzPage(
    archive: File,
    entry: String,
    page: Int,
    onLoaded: suspend () -> Unit,
    onTap: () -> Unit,
    onSwipe: (Float, Float, Float) -> Unit,
) {
    val context = LocalContext.current
    var image by remember { mutableStateOf<File?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        var temp: File? = null
        try {
            image = withContext(Dispatchers.IO) {
                val file = File.createTempFile("page_", "." + entry.substringAfterLast('.'), context.cacheDir)
                temp = file
                CbzArchive.extractPage(archive, entry, file)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0)
                file
            }
            onLoaded()
            awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        } finally {
            temp?.delete()
        }
    }
    val zoom = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 8f))
    val swipe by rememberUpdatedState(onSwipe)
    // Observe the whole gesture without taking taps or pinch/pan away from Telephoto.
    val pageModifier = Modifier.fillMaxSize().pointerInput(zoom, failed) {
        val threshold = maxOf(48.dp.toPx(), viewConfiguration.touchSlop * 3)
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            while (true) {
                if (!failed && zoom.zoomFraction != 0f) break
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.singleOrNull() ?: break
                if (change.id != down.id) break
                if (!change.pressed) {
                    val delta = change.position - down.position
                    swipe(delta.x, delta.y, threshold)
                    break
                }
            }
        }
    }
    Box(pageModifier) {
        when {
            failed -> CbzPlaceholder("Cannot read page $page", onTap)
            image == null -> CbzPlaceholder(null, onTap)
            else -> ZoomableAsyncImage(
                model = image,
                contentDescription = "Page $page",
                modifier = Modifier.fillMaxSize(),
                onClick = { onTap() },
                state = rememberZoomableImageState(zoom),
            )
        }
    }
}

@Composable
private fun CbzPlaceholder(error: String?, onTap: () -> Unit) {
    Box(Modifier.fillMaxSize().clickable(onClick = onTap), contentAlignment = Alignment.Center) {
        if (error == null) CircularProgressIndicator() else Text(error, Modifier.padding(16.dp))
    }
}
