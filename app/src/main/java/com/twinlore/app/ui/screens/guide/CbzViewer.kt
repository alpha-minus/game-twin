package com.twinlore.app.ui.screens.guide

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.request.ImageRequest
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableState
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
    bottomBarFocusRequester: FocusRequester? = null,
    onShowGuidePicker: (() -> Unit)? = null,
    onWantsKeyboard: (Boolean) -> Unit = {},
    onInitialPageResolved: () -> Unit = {},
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

    val initialPageResolved by rememberUpdatedState(onInitialPageResolved)
    LaunchedEffect(openError) {
        if (openError != null) initialPageResolved()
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
        reader.showPanel(null)
        changeChrome(!chromeVisible)
    }

    fun updateBookmark(update: suspend () -> Boolean) {
        if (saving) return
        bookmarkError = null
        saving = true
        scope.launch {
            try {
                if (!update()) bookmarkError = "Could not update bookmark"
            } finally {
                saving = false
            }
        }
    }

    if (onShowGuidePicker != null) {
        BackHandler(enabled = isActive && panel != null) { reader.showPanel(null) }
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
        Box(
            Modifier.fillMaxSize()
                .cbzPageTaps(enabled = isActive, onTap = ::tapPage)
                .semantics {
                    onClick(label = if (chromeVisible) "Hide reader controls" else "Show reader controls") {
                        if (isActive) tapPage()
                        isActive
                    }
                }
        ) {
            val current = book
            if (current == null) {
                CbzPlaceholder(openError)
            } else key(current) {
                CbzPages(
                    archive = current.first,
                    entries = current.second,
                    reader = reader,
                    isActive = isActive,
                    onSwipe = { if (!chromeVisible) swipePage = reader.page },
                    onPageSettled = { tabs.updatePdfState(guide.id, it, 0f) },
                    onInitialPageResolved = { initialPageResolved() },
                )
            }
        }
        AnimatedVisibility(
            visible = swipePage != null && !chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
        ) {
            Text(
                "$page / $count",
                modifier = Modifier.background(MaterialTheme.colorScheme.inverseSurface, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.inverseOnSurface,
            )
        }
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize().padding(bottom = chromeBelow),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val compact = LocalConfiguration.current.screenWidthDp < 600
                val iconSize = if (compact) 20.dp else 24.dp
                val iconPadding = if (compact) 4.dp else 12.dp
                val saved = bookmarks?.firstOrNull { it.pageNumber == page }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    tonalElevation = 4.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 8.dp)
                            .focusProperties { down = bottomBarFocusRequester ?: FocusRequester.Default },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onShowGuidePicker != null) {
                            NavigableIconButton(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "Guide picker",
                                onClick = onShowGuidePicker,
                                focusId = "cbz_guide_picker",
                                iconSize = iconSize,
                                contentPadding = iconPadding,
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
                        if (count > 0) {
                            NavigableIconButton(
                                imageVector = Icons.Default.Bookmarks,
                                contentDescription = "Show bookmarks",
                                onClick = {
                                    reader.showPanel(if (panel == CbzPanel.Bookmarks) null else CbzPanel.Bookmarks)
                                },
                                iconSize = iconSize,
                                contentPadding = iconPadding,
                                enabled = reader.seeking == null,
                            )
                            NavigableIconButton(
                                imageVector = if (saved == null) Icons.Default.BookmarkAdd else Icons.Default.Bookmark,
                                contentDescription = if (saved == null) "Add bookmark" else "Remove bookmark",
                                enabled = bookmarks != null && !saving && reader.seeking == null,
                                focusId = "cbz_bookmark",
                                iconSize = iconSize,
                                contentPadding = iconPadding,
                                onClick = {
                                    updateBookmark {
                                        val result = if (saved == null) {
                                            tabs.addPdfPageBookmark(guide.vaultId, guide.id, "Page $page", page)
                                        } else {
                                            tabs.deletePdfPageBookmark(guide.vaultId, guide.id, saved.id)
                                        }
                                        !result.isFailure()
                                    }
                                },
                            )
                        }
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
                    CbzPageControls(
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .heightIn(max = (maxHeight - 64.dp).coerceAtLeast(0.dp)),
                        reader = reader,
                        bookmarks = bookmarks.orEmpty(),
                        error = bookmarkError,
                        canDeleteBookmark = !saving,
                        onDeleteBookmark = { bookmark ->
                            updateBookmark {
                                !tabs.deletePdfPageBookmark(guide.vaultId, guide.id, bookmark.id).isFailure()
                            }
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CbzPages(
    archive: File,
    entries: List<String>,
    reader: CbzReaderState,
    isActive: Boolean,
    onSwipe: () -> Unit,
    onPageSettled: suspend (Int) -> Unit,
    onInitialPageResolved: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = reader.page - 1) { entries.size }
    val zoomStates = remember { mutableStateMapOf<Int, ZoomableState>() }
    val swipe by rememberUpdatedState(onSwipe)
    val persist by rememberUpdatedState(onPageSettled)

    val initialPage = remember { reader.page - 1 }
    val target = reader.preview - 1
    val scrubbing = reader.seeking != null
    LaunchedEffect(target, scrubbing) {
        if (scrubbing) {
            pager.scrollToPage(target)
            return@LaunchedEffect
        }
        if (target != pager.settledPage) {
            if (kotlin.math.abs(target - pager.currentPage) == 1) pager.animateScrollToPage(target)
            else pager.scrollToPage(target)
        } else if (pager.isScrollInProgress) {
            pager.scrollToPage(target)
        }
    }

    LaunchedEffect(pager) {
        var previous = pager.settledPage
        snapshotFlow { pager.settledPage }.drop(1).collect { settled ->
            if (reader.seeking == null && reader.page == previous + 1) {
                reader.navigate(settled + 1)
                swipe()
            }
            previous = settled
        }
    }
    LaunchedEffect(reader.page, pager.settledPage, scrubbing) {
        if (!scrubbing && pager.settledPage == reader.page - 1) persist(reader.page)
    }

    HorizontalPager(
        state = pager,
        modifier = Modifier.fillMaxSize(),
        beyondBoundsPageCount = 1,
        userScrollEnabled = isActive && reader.canAutoHide &&
            (zoomStates[pager.settledPage]?.zoomFraction ?: 0f) <= 0f,
    ) { index ->
        val zoom = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 8f))
        DisposableEffect(index, zoom) {
            zoomStates[index] = zoom
            onDispose { zoomStates.remove(index) }
        }
        CbzPage(
            archive, entries[index], index + 1, zoom,
            onResolved = if (index == initialPage) onInitialPageResolved else null,
        )
    }
}

@Composable
private fun CbzPage(
    archive: File,
    entry: String,
    page: Int,
    zoom: ZoomableState,
    onResolved: (() -> Unit)?,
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
                CbzArchive.extractPage(archive, entry, file) { ensureActive() }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0)
                file
            }
            awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        } finally {
            temp?.delete()
        }
    }
    val imageState = rememberZoomableImageState(zoom)
    val resolved by rememberUpdatedState(onResolved)
    var reported by remember { mutableStateOf(false) }
    LaunchedEffect(failed, imageState.isImageDisplayed) {
        if (!reported && (failed || imageState.isImageDisplayed)) {
            reported = true
            resolved?.invoke()
        }
    }
    val request = remember(context, image) {
        image?.let {
            ImageRequest.Builder(context).data(it)
                .listener(onError = { _, _ -> failed = true })
                .build()
        }
    }
    Box(Modifier.fillMaxSize()) {
        when {
            failed -> CbzPlaceholder("Cannot read page $page")
            image == null -> CbzPlaceholder(null)
            else -> ZoomableAsyncImage(
                model = request,
                contentDescription = "Page $page",
                modifier = Modifier.fillMaxSize(),
                state = imageState,
            )
        }
    }
}

@Composable
private fun CbzPlaceholder(error: String?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (error == null) CircularProgressIndicator() else Text(error, Modifier.padding(16.dp))
    }
}

// Observe taps on the whole page, including its margins and loading state.
// The image and pager still own double-tap zoom, pinch, pan and swipes.
@Composable
private fun Modifier.cbzPageTaps(enabled: Boolean, onTap: () -> Unit): Modifier {
    val tap by rememberUpdatedState(onTap)
    return pointerInput(enabled) {
        if (!enabled) return@pointerInput
        val slop = viewConfiguration.touchSlop
        val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
        val longPressTimeout = viewConfiguration.longPressTimeoutMillis
        coroutineScope {
            var pendingTap: Job? = null
            var lastUpTime = 0L
            var lastUpPosition = Offset.Zero
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val isSecondTap = pendingTap?.isActive == true &&
                    down.uptimeMillis - lastUpTime < doubleTapTimeout &&
                    (down.position - lastUpPosition).getDistance() <= slop
                if (isSecondTap) pendingTap?.cancel()
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: break
                    if (change.id != down.id ||
                        (change.position - down.position).getDistance() > slop ||
                        change.uptimeMillis - down.uptimeMillis >= longPressTimeout
                    ) break
                    if (!change.pressed) {
                        if (!isSecondTap) {
                            lastUpTime = change.uptimeMillis
                            lastUpPosition = change.position
                            pendingTap = launch {
                                delay(doubleTapTimeout)
                                tap()
                            }
                        }
                        break
                    }
                }
            }
        }
    }
}
