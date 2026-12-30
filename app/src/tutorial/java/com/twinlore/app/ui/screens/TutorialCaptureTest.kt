package com.twinlore.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import com.twinlore.app.data.local.VaultNote
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.twinlore.app.data.*
import com.twinlore.app.data.ai.*
import com.twinlore.app.data.retroachievements.RaAchievementDisplay
import com.twinlore.app.domain.*
import com.twinlore.app.journey.domain.LayoutEngine
import com.twinlore.app.journey.domain.model.*
import com.twinlore.app.journey.ui.*
import com.twinlore.app.ui.MainViewModel
import com.twinlore.app.ui.ThemedContent
import com.twinlore.app.ui.fold.PinTopBarButtonContent
import com.twinlore.app.ui.navigation.BottomBarItem
import com.twinlore.app.ui.navigation.CompactBottomBar
import com.twinlore.app.ui.screens.ai.*
import com.twinlore.app.ui.screens.stats.*
import com.twinlore.app.ui.fold.guide.FoldGuideTopBar
import com.twinlore.app.ui.fold.guide.FoldGuideBottomBar
import com.twinlore.app.ui.fold.guide.FoldPanelSurface
import com.twinlore.app.data.metrics.MetricSample
import com.twinlore.app.data.metrics.SystemMetricsSnapshot
import com.twinlore.app.ui.screens.catalog.AppCatalogScreen
import com.twinlore.app.ui.screens.catalog.AppCatalogViewModel
import com.twinlore.app.data.vgmaps.VgmapsEntry
import com.twinlore.app.data.vgmaps.VgmapsMap
import java.io.File
import java.util.Date
import kotlinx.coroutines.flow.*
import org.junit.*
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opt-in native Compose captures. See scripts/README.md for the two rendering passes. Screens use
 * local data and simulated view-model state. The browser and guide page contents are original
 * fixtures, since Robolectric cannot render Android WebView.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w600dp-h480dp-land-night-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TutorialCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val game = "Cease & Descend"
    private val accent = Color(0xfff55367)
    private val owner =
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    private val dir
        get() = File(requireNotNull(System.getProperty("captureDir")))

    private val main by lazy {
        mock<MainViewModel>().apply {
            whenever(controllerAction)
                .thenReturn(MutableStateFlow(MainViewModel.ControllerAction.NONE))
            whenever(vaultSessionListScroll).thenReturn(MutableStateFlow(0f))
        }
    }
    private val docs =
        listOf(
                "txt" to "Vent shaft walkthrough",
                "pdf" to "Sue P. Nova’s field manual",
                "cbz" to "Sector maps",
            )
            .mapIndexed { i, (format, title) ->
                SavedTab(
                    "$i",
                    "v",
                    title,
                    "",
                    createdAt = Date(1700000000000L - i),
                    lastAccessed = Date(1700000000000L - i),
                    fileType = format,
                    fileName = "guide.$format",
                )
            }

    @Before
    fun init() {
        val settings =
            mock<SettingsViewModel>(
                defaultAnswer =
                    org.mockito.stubbing.Answer { call ->
                        when (call.method.returnType) {
                            Flow::class.java -> emptyFlow<Any>()
                            else -> org.mockito.Answers.RETURNS_DEFAULTS.answer(call)
                        }
                    }
            )
        whenever(settings.appIcon).thenReturn(MutableStateFlow(AppIcon.entries.first()))
        whenever(settings.ledEnabled).thenReturn(flowOf(false))
        whenever(settings.ledBrightness).thenReturn(flowOf(0))
        whenever(settings.ledSaturationBoost).thenReturn(flowOf(0f))
        kotlinx.coroutines.runBlocking {
            whenever(settings.currentAccentColor()).thenReturn(accent)
        }
        val context = compose.activity.applicationContext
        // Intercept every image request, including RetroAchievements badge URLs.
        // Missing files must never fall back to downloading artwork.
        coil.Coil.setImageLoader(
            coil.ImageLoader.Builder(context)
                .components {
                    add(
                        coil.intercept.Interceptor { chain ->
                            val request = chain.request
                            val source = request.data.toString()
                            val name =
                                if (source.endsWith("shot.png")) "shot.png"
                                else source.substringAfterLast('/')
                            val file = File(dir, name)
                            require(file.isFile) { "Unexpected artwork: $name" }
                            val image = android.graphics.BitmapFactory.decodeFile(file.path)
                            coil.request.SuccessResult(
                                android.graphics.drawable.BitmapDrawable(context.resources, image),
                                request,
                                coil.decode.DataSource.MEMORY,
                            )
                        }
                    )
                }
                .build()
        )
        val library = mock<LibraryViewModel>()
        whenever(library.localBindToast).thenReturn(MutableSharedFlow())
        val factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    when (modelClass) {
                        SettingsViewModel::class.java -> settings as T
                        LibraryViewModel::class.java -> library as T
                        else -> org.mockito.Mockito.mock(modelClass)
                    }
            }
        val provider = ViewModelProvider(owner, factory)
        provider[SettingsViewModel::class.java]
        provider[LibraryViewModel::class.java]
        provider[HiltVgmapsPickerViewModel::class.java]
        whenever(provider[GuideSeriesMatchViewModel::class.java].catalogRevision)
            .thenReturn(MutableStateFlow(0))
        provider[StrategyWikiMatchViewModel::class.java]
        provider[CodeWheelMatchViewModel::class.java]
        whenever(provider[GameFaqsMatchViewModel::class.java].match(game)).thenReturn(
            com.twinlore.app.data.gamefaqs.GameFaqsEntry(game, "SNES", "sample")
        )
        provider[SteamGuideMatchViewModel::class.java]
    }

    @Test
    fun tourSetup() {
        val settings = ViewModelProvider(owner)[SettingsViewModel::class.java]
        whenever(settings.raApiKeyOverride).thenReturn(MutableStateFlow("sample"))
        whenever(settings.raValidationState).thenReturn(MutableStateFlow(SettingsViewModel.RaValidationState.Idle))
        whenever(settings.geminiApiKey).thenReturn(MutableStateFlow(""))
        whenever(settings.geminiModel).thenReturn(MutableStateFlow("gemini-flash-latest"))
        capture("setup", 5) { step ->
            when (step) {
                0 -> AchievementsIntro({}, {})
                1 -> SettingsSubpage(SettingsPage.RETRO_ACHIEVEMENTS, {}, viewModel = settings)
                2 -> AiAssistantIntro({})
                3 -> SettingsSubpage(SettingsPage.AI_ASSISTANT, {}, viewModel = settings)
                else -> com.twinlore.app.ui.screens.checklist.ChecklistEmptyStateCard({}, {}, {}, {})
            }
        }
    }

    @Test
    @Config(shadows = [CaptureStorage::class])
    fun tourSettings() {
        val settings = ViewModelProvider(owner)[SettingsViewModel::class.java]
        with(settings) {
            whenever(licenseUiState).thenReturn(MutableStateFlow(com.twinlore.app.data.license.LicenseUiState.Free))
            whenever(licenseTier).thenReturn(MutableStateFlow(com.twinlore.app.data.license.LicenseTier.NONE))
            whenever(scanState).thenReturn(MutableStateFlow(com.twinlore.app.data.library.MediaIndexer.ScanState.Idle))
            whenever(tapGameHighScore).thenReturn(MutableStateFlow(0))
            whenever(pendingRetroArchHelpDialog).thenReturn(MutableStateFlow(false))
            whenever(pendingESDEHelpDialog).thenReturn(MutableStateFlow(null))
            whenever(pendingCocoonHelpDialog).thenReturn(MutableStateFlow(null))
            whenever(appWallpaperImage).thenReturn(MutableStateFlow(null))
            whenever(syncUpdateNotices).thenReturn(MutableStateFlow(emptyList()))
            whenever(syncRestorableConflicts).thenReturn(MutableStateFlow(emptyList()))
            whenever(syncRestorePoints).thenReturn(MutableStateFlow(emptyList()))
            whenever(internalLibraryUri).thenReturn(android.net.Uri.parse("file:///sample"))
            whenever(homeFolderUri).thenReturn(flowOf("file:///sample"))
            whenever(integrityState).thenReturn(MutableStateFlow(LibraryIntegrityState.Healthy))
            whenever(isIntegrityRescanning).thenReturn(MutableStateFlow(false))
            whenever(historyScan).thenReturn(MutableStateFlow(null))
            whenever(historyScanning).thenReturn(MutableStateFlow(false))
            whenever(historyScanFailed).thenReturn(MutableStateFlow(false))
            whenever(playHistoryStatus).thenReturn(MutableStateFlow(listOf(
                PlayHistorySourceStatus(LastPlayedSource.ES_DE, PlayHistoryConnection.Connected)
            )))
            whenever(automaticHistory).thenReturn(flowOf(true))
            whenever(statusBarMode).thenReturn(flowOf(StatusBarMode.PERFORMANCE))
            whenever(libraryViewMode).thenReturn(flowOf(LibraryViewMode.LAUNCHER))
            whenever(ledEnabled).thenReturn(flowOf(true))
            whenever(ledBrightness).thenReturn(flowOf(80))
        }
        capture("settings", 9) { SettingsScreen() }
    }

    private fun navigateSettings(index: Int) {
        fun show(label: String, click: Boolean = false) {
            val node = compose.onNodeWithText(label)
            node.performScrollTo()
            compose.mainClock.advanceTimeBy(400)
            if (click) {
                node.performClick()
                compose.mainClock.advanceTimeBy(500)
            }
        }
        when (index) {
            1 -> { show("Auto Game Detection", true); show("Scan again") }
            2 -> show("Auto-Create Games")
            3 -> { show("Library Data & Sync", true); show("Choose library folder") }
            4 -> show("Sync now")
            5 -> { show("Look & Feel", true); show("Status Bar") }
            6 -> show("Library view")
            7 -> show("Adaptive Accent Color")
            8 -> show("LED Brightness")
        }
    }

    @Test
    fun tourHistory() {
        val settings = ViewModelProvider(owner)[SettingsViewModel::class.java]
        val scan = PlayHistoryScan(
            sources = listOf(PlayHistorySourceStatus(LastPlayedSource.ES_DE, PlayHistoryConnection.Connected)),
            lastPlayed = game,
        )
        whenever(settings.historyScan).thenReturn(MutableStateFlow(scan))
        whenever(settings.historyScanning).thenReturn(MutableStateFlow(false))
        whenever(settings.historyScanFailed).thenReturn(MutableStateFlow(false))
        capture("history", 3) {
            val detect = rememberAutoDetectAction(settings)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LibraryEmptyState({}, detect, {}, focusColor = accent)
            }
        }
    }

    @Test
    fun tourStatistics() {
        val stats = mock<GameStatsViewModel>()
        val games = listOf(game, "Astral Vow", "Duskkeep").mapIndexed { i, name ->
            GameStat("snes", "./$name.sfc", name, (3 - i) * 3600L, 3 - i)
        }
        whenever(stats.uiState).thenReturn(MutableStateFlow(GameStatsUiState(
            loading = false, hasGamelists = true, topGames = games,
            totals = StatsTotals(21600, 6, 3, 3600),
        )))
        whenever(stats.artwork).thenReturn(MutableStateFlow(emptyMap()))
        whenever(stats.gameMedia).thenReturn(MutableStateFlow(emptyMap()))
        whenever(stats.physicalMedia).thenReturn(MutableStateFlow(emptyMap()))
        whenever(stats.systemLogos).thenReturn(MutableStateFlow(emptyMap()))
        whenever(stats.detail).thenReturn(MutableStateFlow(null))
        capture("statistics", 1) { GameStatsScreen({}, viewModel = stats) }
    }

    @Test
    fun tourDownloads() {
        val model = ViewModelProvider(owner)[HiltVgmapsPickerViewModel::class.java]
        val picker = mock<VgmapsPickerViewModel>()
        val entry = VgmapsEntry(game, "SNES", "sample")
        val url = File(dir, "doc2.png").toURI().toString()
        val maps = listOf(VgmapsMap("Patent Office", url))
        whenever(model.forGame(game)).thenReturn(picker)
        whenever(picker.state).thenReturn(MutableStateFlow(
            VgmapsPickerState.Ready(listOf(entry), entry, maps, setOf(url))
        ))
        capture("downloads", 3) { step ->
            VaultFrame(1) { Document(0) }
            when (step) {
                0 -> SaveTypeBottomSheet(
                    List(3) { com.twinlore.app.data.library.TocEntry("Chapter ${it + 1}", "chapter$it.html", null) },
                    3, {}, {}, {}, {}
                )
                1 -> VgmapsPickerScreen(game, {}, {}, {})
                else -> BrowserImageContextMenu(android.net.Uri.fromFile(File(dir, "doc2.png")).toString(), {}, {}, {})
            }
        }
    }

    @Test
    fun tourCatalog() {
        val catalog = mock<AppCatalogViewModel>()
        val apps = listOf("Dolphin", "RetroArch").map {
            RecommendedApp(it, it, "", Category.Emulator, "", "", "{}")
        }
        val selection = MutableStateFlow(emptySet<String>())
        with(catalog) {
            whenever(selectedTab).thenReturn(MutableStateFlow(Category.Emulator))
            whenever(deviceType).thenReturn(MutableStateFlow(DeviceType.DualScreen))
            whenever(searchQuery).thenReturn(MutableStateFlow(""))
            whenever(filteredApps).thenReturn(MutableStateFlow(apps))
            whenever(allApps).thenReturn(MutableStateFlow(apps))
            whenever(selectedKeys).thenReturn(selection)
            whenever(isRefreshing).thenReturn(MutableStateFlow(false))
            whenever(isCombinedPack).thenReturn(MutableStateFlow(false))
            whenever(downloadStates).thenReturn(MutableStateFlow(emptyMap()))
        }
        capture("catalog", 2) { step ->
            LaunchedEffect(step) { if (step == 1) selection.value = apps.map { it.id }.toSet() }
            AppCatalogScreen({}, viewModel = catalog, mainViewModel = main)
        }
    }

    private val previewMetrics = SystemMetricsSnapshot(
        cpu = MetricSample(0.5f, "1.5"), gpu = MetricSample(0.3f, "300"),
        ram = MetricSample(0.6f, "4.8"), power = MetricSample(0.4f, "-4.2"),
        temp = MetricSample(0.5f, "39"),
    )

    @Test
    fun tourOverlay() =
        capture("overlay", 2) { step ->
            Column {
                FoldGuideTopBar(
                    game, true, {}, if (step == 0) StatusBarMode.STANDARD else StatusBarMode.PERFORMANCE,
                    {}, {}, previewMetrics,
                )
                Box(Modifier.weight(1f)) { Document(2) }
                FoldGuideBottomBar(0.dp, FoldPanelSurface.IMAGE, false, true, {}, {}, {})
            }
        }

    @Test
    fun notes() {
        var note by mutableStateOf(VaultNote("preview"))
        var zoom by mutableFloatStateOf(1f)
        capture("notes", 48) { step ->
            val editor: @Composable () -> Unit = {
                NotesContent(note, false, { note = it }, Modifier, {}, null, zoom) { zoom = it }
            }
            if (step < 47) {
                VaultFrame(3, essentials = true, notes = true, body = editor)
            } else {
                Column(Modifier.fillMaxSize()) {
                    FoldGuideTopBar(game, true, {}, StatusBarMode.PERFORMANCE, {}, {}, previewMetrics)
                    Box(Modifier.weight(1f)) { editor() }
                    FoldGuideBottomBar(
                        0.dp, FoldPanelSurface.NOTES, false, true, {}, {}, {},
                        visibleSurfaces = listOf(FoldPanelSurface.GUIDE, FoldPanelSurface.IMAGE,
                            FoldPanelSurface.NOTES, FoldPanelSurface.SETTINGS),
                    )
                }
            }
        }
        check(zoom in 1.2f..1.3f)
    }

    private fun notesInput(step: Int) {
        val editor = compose.onNodeWithContentDescription("Vault notes")
        val top = editor.fetchSemanticsNode().boundsInRoot.top
        val chunks = listOf("West ", "gate", "   7", " 3", " 1", " 9", "\n\nReturn ", "after ", "sunset.", "\nBring ", "the silver ", "key.")
        when (step) {
            1 -> editor.performTouchInput { click() }
            in 2..13 -> editor.performTextInput(chunks[step - 2])
            14 -> compose.onNodeWithText("Done").performClick()
            in 15..46 -> editor.performTouchInput {
                val n = (step - 15) % 16
                val reach = if (step < 31) 150f + 10f * n else 300f - 7.5f * n
                val left = Offset(600f - reach, 550f - top)
                val right = Offset(600f + reach, 550f - top)
                if (n == 0) {
                    down(0, left)
                    down(1, right)
                } else {
                    updatePointerTo(0, left)
                    updatePointerTo(1, right)
                    move()
                    if (n == 15) {
                        up(1)
                        up(0)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(80)
    }

    private fun capture(name: String, count: Int, content: @Composable (Int) -> Unit) {
        var step by mutableIntStateOf(0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides owner,
                com.twinlore.app.ui.LocalImageLoader provides coil.Coil.imageLoader(compose.activity),
            ) {
                val icon = if (name == "notes" && step == 47) AppIcon.PIXEL else AppIcon.DEFAULT
                ThemedContent(ThemePalette.OBSIDIAN, AppFont.DEFAULT, appIcon = icon) {
                    Surface(Modifier.fillMaxSize()) { content(step) }
                }
            }
        }
        repeat(count) { index ->
            compose.runOnIdle {
                step = index
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            }
            compose.mainClock.advanceTimeBy(80)
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(if (name == "journey" && index > 0) 48 else 600)
            if (name == "history" && index > 0) {
                val label = if (index == 1) "Detect last played game" else "Continue without access"
                compose.onNodeWithText(label).performClick()
                compose.mainClock.advanceTimeBy(400)
            }
            if (name == "notes") notesInput(index)
            if (name == "settings") navigateSettings(index)
            if (name == "browser" && index > 0) {
                when (index) {
                    1 -> compose.onNodeWithContentDescription("Search the web").performClick()
                    2 -> compose.onNode(hasSetTextAction()).performTextInput("missile")
                    3 -> compose.onNode(hasSetTextAction()).performTextInput(" locations")
                    4 -> compose.onNode(hasSetTextAction()).performImeAction()
                }
                compose.mainClock.advanceTimeBy(400)
            }
            val guideMenu = name == "guides" && index == 4
            if (guideMenu) {
                compose.onNodeWithText("Browse Guide").performClick()
                compose.mainClock.advanceTimeBy(500)
                // The popup is a separate window. Let it measure before advancing its fade-in.
                compose.waitForIdle()
                compose.mainClock.advanceTimeBy(500)
                compose.onNodeWithText("Go to $game walkthrough").assertExists()
            }
            if (name == "tools" && index > 0) {
                compose.onNodeWithText("Sleep").performScrollTo()
                compose.mainClock.advanceTimeBy(350)
            }
            compose.waitForIdle()
            compose.runOnIdle {
                val view = compose.activity.findViewById<android.view.View>(android.R.id.content)
                val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                view.draw(canvas)
                if (guideMenu || name == "downloads" || (name == "history" && index > 0) || name == "tools" || (name == "images" && index == 2)) {
                    val panel =
                        android.view.inspector.WindowInspector.getGlobalWindowViews().last {
                            it != compose.activity.window.decorView
                        }
                    if (guideMenu) {
                        check(panel.width > 0 && panel.height > 0)
                        val position = IntArray(2)
                        panel.getLocationOnScreen(position)
                        // Robolectric can position the popup above the simulated display.
                        // Anchor its visible rows below Browse Guide in that case.
                        val top = if (position[1] < 0) 206 else position[1]
                        canvas.translate(position[0].toFloat(), top.toFloat())
                    } else {
                        canvas.drawColor(0x89000000.toInt())
                        canvas.translate(
                            (view.width - panel.width) / 2f,
                            (view.height - panel.height) / 2f,
                        )
                    }
                    panel.draw(canvas)
                }
                File(dir, "$name$index.png").outputStream().use {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                bmp.recycle()
            }
        }
    }

    // Mount the production navigation components around a single screen at a time.
    // The test owner supplies view models without starting background services.
    @Composable
    private fun VaultFrame(
        selected: Int,
        title: String = game,
        includeSleep: Boolean = true,
        essentials: Boolean = false,
        notes: Boolean = false,
        body: @Composable () -> Unit,
    ) {
        val buttons =
            listOf(
                    Icons.Default.ArrowBack to "Library",
                    Icons.Default.MenuBook to "Guide",
                    Icons.Default.Map to "Image",
                    Icons.Default.EmojiEvents to "Achieve",
                    Icons.Default.Checklist to "Checklist",
                    Icons.Default.Edit to "Notes",
                    Icons.Default.Language to "Browser",
                    Icons.Default.AutoAwesome to "AI",
                    Icons.Default.Bedtime to "Sleep",
                    Icons.Default.MoreHoriz to "Tools",
                )
                .filter { notes || it.second != "Notes" }
                .filter { includeSleep || it.second != "Sleep" }
                .filter { !essentials || it.second in setOf("Library", "Guide", "Image", "Notes", "Browser", "Tools") }
        Column(Modifier.fillMaxSize()) {
            VaultSessionTopBarRow(
                if (notes) StatusBarMode.PERFORMANCE else StatusBarMode.OFF,
                true,
                title = {
                    if (!notes) Text(
                        title,
                        it,
                        color = accent,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                },
                pin = { PinTopBarButtonContent(false, {}, iconSize = 20.dp) },
                divider = {},
                cluster = { modifier ->
                    if (notes) com.twinlore.app.ui.components.PerfMeters(previewMetrics, modifier)
                },
                fold = {},
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            )
            Box(Modifier.fillMaxWidth().weight(1f)) { body() }
            CompactBottomBar(
                buttons.map { (icon, label) ->
                    BottomBarItem(icon, label, {}, remember { FocusRequester() })
                },
                selectedIndex = selected,
            )
        }
    }

    @Composable
    private fun Toolbar(browser: Boolean, url: String, bookmark: SavedTab? = null) {
        var input by remember(url) { mutableStateOf(url) }
        GuideBrowserTopBar(
            currentUrl = url,
            urlInput = input,
            onUrlInputChange = { input = it },
            onNavigate = { _, _, query -> submittedQuery = query },
            canGoBack = false,
            canGoForward = false,
            isOnLandingPage = { url.isBlank() },
            onBack = {},
            onForward = {},
            onFavoriteClick = {},
            onSaveAsFavorite = {},
            onRefresh = {},
            onFindOnPage = {},
            hasFavorite = true,
            gameName = game,
            vaultId = "v",
            currentBookmark = bookmark,
            onOpenToc = {},
            vaultSessionMode = if (browser) VaultSessionMode.Browser else VaultSessionMode.Guide,
            browserTabCount = if (browser) 2 else null,
            onOpenBrowserTabSwitcher = {},
            onBrowserBack = {},
            onBrowserForward = {},
            onGoToLandingPage = {},
            onAddNewGuide = {},
        )
    }

    private var submittedQuery by mutableStateOf("")

    @Test
    fun browser() {
        capture("browser", 5) {
            VaultFrame(3, essentials = true) {
                Column {
                    Toolbar(true, "https://nova.example/field-guide")
                    Document(if (submittedQuery.isEmpty()) 0 else 3)
                }
            }
        }
        check(submittedQuery == "missile locations $game") { submittedQuery }
    }

    @Composable
    private fun Document(i: Int) {
        val bmp =
            remember(i) {
                android.graphics.BitmapFactory.decodeFile(File(dir, "doc$i.png").path)
                    .asImageBitmap()
            }
        Image(
            bmp,
            null,
            Modifier.fillMaxWidth(),
            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
            alignment = Alignment.TopCenter,
        )
    }

    @Test
    fun guides() =
        capture("guides", 5) { index ->
            val step = if (index == 4) 0 else index % 3
            VaultFrame(1, if (step == 0) game else docs[step - 1].title, essentials = index != 3) {
                if (step == 0)
                    GuidePickerContent(
                        "v",
                        Vault(
                            "v",
                            game,
                            null,
                            null,
                            systemeid = null,
                            gameId = null,
                            source = null,
                            lastOpened = null,
                            createdAt = Date(),
                        ),
                        docs,
                        remember { mock<SavedTabRepository>() },
                        main,
                        emptyList(),
                        emptyList(),
                        SearchEngine.GOOGLE,
                        { it },
                        remember { mutableStateOf(null) },
                        remember { mutableStateOf(null) },
                        remember { mutableStateOf(null) },
                        remember { mutableStateOf(true) },
                        rememberCoroutineScope(),
                        {},
                        {},
                        {},
                        {},
                        { _, _ -> },
                        {},
                        {},
                    )
                else if (step == 1)
                    Column {
                        Toolbar(false, "", docs[0])
                        Document(0)
                    }
                else Document(1)
            }
        }

    @Test
    fun ai() {
        val chat = mock<AiAssistantViewModel>()
        val question =
            AiMessage(AiRole.USER, "How do I fit in this vent?", File(dir, "shot.png").path)
        val reply =
            AiMessage(
                AiRole.MODEL,
                "Use the Fold Suit. Sue turns into a cube. The sphere was taken.",
            )
        capture("ai", 4) { step ->
            val state =
                AiAssistantUiState(
                    apiKeyConfigured = true,
                    gameName = game,
                    model = "gemini-2.5-flash",
                    messages =
                        when (step) {
                            2 -> listOf(question)
                            3 -> listOf(question, reply)
                            else -> emptyList()
                        },
                    input = if (step == 1) question.text else "",
                    pendingAttachmentPath = if (step == 1) question.imagePath else null,
                )
            key(step) {
                whenever(chat.uiState).thenReturn(MutableStateFlow(state))
                VaultFrame(6) { AiAssistantScreen("v", {}, onSetup = {}, viewModel = chat) }
            }
        }
    }

    @Test
    fun checklist() =
        capture("checklists", 5) { n ->
            val vm =
                remember(n) {
                    mock<ChecklistViewModel>().apply {
                        whenever(vaultName).thenReturn(MutableStateFlow(game))
                        whenever(vaultArtworkResourceId).thenReturn(MutableStateFlow(null))
                        whenever(tabs)
                            .thenReturn(
                                MutableStateFlow(
                                    listOf(ChecklistTab("t", "v", if (n == 4) "Notes" else "Quests", 3, 0, 0, 0))
                                )
                            )
                        whenever(activeTabId).thenReturn(MutableStateFlow("t"))
                        whenever(searchQuery).thenReturn(MutableStateFlow(""))
                        whenever(pasteSheetOpen).thenReturn(MutableStateFlow(false))
                        whenever(hideCompleted).thenReturn(MutableStateFlow(false))
                        whenever(tapGameHighScore).thenReturn(MutableStateFlow(0))
                        whenever(events).thenReturn(emptyFlow())
                        whenever(completionByTabId)
                            .thenReturn(MutableStateFlow(mapOf("t" to (if (n == 4) (0 to 3) else (n to 3)))))
                        val section =
                            ChecklistSection("s", "v", "t", "Patent Office", true, 0, 0, 0)
                        val items =
                            (if (n == 4) listOf(
                                "Door code: 0451",
                                "Shop opens at dusk",
                                "Spare key under the east stairs",
                            ) else listOf(
                                    "Find the Fold Suit",
                                    "Sneak past Al I. Bi",
                                    "File the escape plan",
                                ))
                                .mapIndexed { i, title ->
                                    ChecklistItem("$i", "v", "t", "s", title, n < 4 && i < n, i, 0, 0)
                                }
                        whenever(sectionsWithItems)
                            .thenReturn(
                                MutableStateFlow(
                                    listOf(ChecklistViewModel.SectionWithItems(section, items))
                                )
                            )
                    }
                }
            key(n) {
                VaultFrame(4) {
                    ChecklistScreen("v", true, {}, mainViewModel = main, viewModel = vm)
                }
            }
        }

    @Test
    fun awards() =
        capture("achievements", 7) { step ->
            VaultFrame(3) {
                val query = "patent".take(step)
                Column(
                    Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AchievementDrawerSearch(query, {}, accent, Color.White)
                    listOf(
                            "Square One" to "Fold into a cube for the first time.",
                            "Patent pending" to "Escape without touching a sphere.",
                            "Vent enthusiast" to "Visit all twelve vents.",
                        )
                        .forEachIndexed { i, (title, desc) ->
                            if (title.contains(query, true))
                                RowAchievementItem(
                                    RaAchievementDisplay(
                                        i,
                                        title,
                                        desc,
                                        10,
                                        badgeName = "b$i",
                                        numAwarded = 48 - i * 17,
                                        rarityPercent = 48.0 - i * 17,
                                        dateAwarded = if (i == 0) "2026-03-10 10:30:00" else null,
                                        hardcoreAchieved = false,
                                    ),
                                    game,
                                    100,
                                    accent,
                                    MaterialTheme.colorScheme.surface,
                                    Color.White,
                                    Color.LightGray,
                                    Color.DarkGray,
                                    {},
                                    {},
                                )
                        }
                }
            }
        }

    @Test
    fun images() =
        capture("images", 5) { step ->
            val screenshot = step == 1
            VaultFrame(2, if (screenshot) "Screenshot" else "Sector 7  /  Patent Office", essentials = step != 4) {
                val marks =
                    listOf(MapMarker("a", .717f, .56f, 1f, 0f, 0f, 1))
                        .take(if (step == 3) 1 else 0)
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    Document(if (screenshot) 4 else 2)
                    val w = constraints.maxWidth.toFloat()
                    val h = constraints.maxHeight.toFloat()
                    MapMarkerOverlay(marks, w, h, w, h, 1f, 0f, 0f, {})
                    if (step == 2) MarkerStyleSelectionDialog({}, {})
                    MapSheetTopBar(
                        visible = true,
                        inVaultSessionMapTab = true,
                        hasAnyMap = true,
                        hasMultipleDisplays = true,
                        markers = marks,
                        filteredMarkers = marks,
                        selectedFilterStyle = null,
                        contentFocusRequester = null,
                        bottomBarFocusRequester = null,
                        onDismiss = {},
                        updateInteraction = {},
                        onShowMapSelection = {},
                        onTakeScreenshot = {},
                        onCarouselMarkerTap = {},
                        onCarouselMarkerLongPress = {},
                        onShowFilterDialog = {},
                    )
                }
            }
        }

    @After
    fun resetLoader() {
        if (System.getProperty("captureDir") != null) coil.Coil.reset()
    }

    @Test
    fun library() {
        val ctx = compose.activity.applicationContext
        val cache = mock<com.twinlore.app.data.library.ArtworkThumbnailCache>()
        val metrics = ctx.resources.displayMetrics
        val decode = gridDecodeSize(
            metrics.widthPixels, 3, GridDisplayRatio.RATIO_3_4.aspectRatio,
            (GRID_SPACING_DP * metrics.density).toInt(),
        )
        val resolver = mock<com.twinlore.app.data.library.ResourceResolver>()
        kotlinx.coroutines.runBlocking {
            repeat(3) { i ->
                whenever(cache.pathFor("v$i")).thenReturn(File(dir, "cover$i.png"))
                prewarmGridArtwork(
                    ctx,
                    coil.Coil.imageLoader(ctx),
                    resolver,
                    "v$i",
                    "art$i",
                    decode.width,
                    decode.height,
                    cache,
                )
            }
        }
        val settings = ViewModelProvider(owner)[SettingsViewModel::class.java]
        whenever(settings.metricsSnapshot).thenReturn(MutableStateFlow(SystemMetricsSnapshot()))
        val library = ViewModelProvider(owner)[LibraryViewModel::class.java]
        val vaults = listOf(game, "Astral Vow", "Duskkeep").mapIndexed { index, name ->
            Vault(
                "v$index", name, null, null, systemeid = null, gameId = null, source = null,
                artworkResourceId = "art$index", lastOpened = null, createdAt = Date(),
            )
        }
        capture("library", 1) {
            Box(Modifier.fillMaxSize()) {
                LibraryGridMode(
                    sortedVaults = vaults,
                    achievementInfoById = emptyMap(),
                    showAchievementBars = false,
                    focusedVaultId = vaults.first().id,
                    displayFocusColor = FocusColor.CRIMSON,
                    displayAccentColorRaw = accent,
                    accentColorProvider = { accent },
                    scrapingVaultIds = emptySet(),
                    detectionTransitionInProgress = false,
                    focusSoundEnabled = false,
                    hapticFeedbackIntensity = HapticFeedbackIntensity.NONE,
                    artDisplayMode = ArtDisplayMode.FIT,
                    columns = 3,
                    topMenuFocusRequester = remember { FocusRequester() },
                    requestFocusTrigger = 0,
                    isTopBarFocused = false,
                    blurArtworkInvalidateTimestamp = null,
                    ledEnabled = false, ledBrightness = 0, ledSaturationBoost = 0f,
                    ledTurnOffTime = LedTurnOffTime.SEC_15,
                    gridAspectRatio = GridDisplayRatio.RATIO_3_4.aspectRatio,
                    showLibraryItemNames = true,
                    isDarkTheme = true,
                    focusColorFallback = accent,
                    searchQuery = "",
                    isScraping = false,
                    addButtonFocusRequester = remember { FocusRequester() },
                    canFocusGrid = true,
                    libraryViewModel = library,
                    mainViewModel = main,
                    onSelectVaultForContextMenu = {},
                    onRefreshTransition = {},
                    onShowCreateVault = {},
                    onShowSearch = {},
                    onRequestGridFocus = {},
                    triggerLibraryRefresh = {},
                    gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState(),
                )
                LibraryBottomHintBar(
                    true, LibraryViewMode.GRID_EXTRA_LARGE, LibrarySortField.DATE_ADDED,
                    SortDirection.DESC, false, {}, {}, {}, {}, {}, {}, {}, ButtonGlyphStyle.XBOX, false,
                )
            }
        }
    }

    @Test
    fun tools() =
        capture("tools", 3) { step ->
            VaultFrame(1, includeSleep = false) { Document(0) }
            val visible =
                if (step == 2) AppFeature.fullExperience
                else AppFeature.fullExperience - AppFeature.SLEEP
            VaultTabDrawer(visible, {}, { _, _ -> }, {})
        }

    @Test
    fun sleep() =
        capture("sleep", 4) { step ->
            if (step == 1) SleepScreen(main)
            else
                VaultFrame(1, docs[0].title, includeSleep = step != 3) {
                    Column {
                        Toolbar(false, "", docs[0])
                        Document(0)
                    }
                }
        }

    // Let the actual player run on the Compose test clock. The encoder speeds
    // this up for the short clip without reconstructing the curves or the HUD.
    @Test
    fun journey() {
        val day = 86_400_000L
        val start = 1735689600000L
        val games = mapOf(1 to GameRef(1, game, null, emptyList(), 0, 100, null))
        fun run(name: String, offset: Int) =
            PlayerJourney(
                name,
                (0 until 22).map { i ->
                    Unlock(
                        i + 1,
                        "Sector ${i+1}",
                        "",
                        5 + (i * 13 + offset * 9) % 21,
                        "b${i%4}",
                        AchievementType.STANDARD,
                        start + i * day + offset * day / 2,
                        20,
                        1,
                    )
                },
                games,
                emptyList(),
            )
        val frame =
            JourneyFrame(
                JourneyMode.SPAN,
                run("Sue P. Nova", 0),
                listOf(run("Al I. Bi", 1)),
                start,
                start + 22 * day,
            )
        val layout = LayoutEngine.layout(frame, includeNodes = true)
        val badges =
            (0..3).associate { id ->
                com.twinlore.app.data.retroachievements.RaUrls.badge("b$id") to
                    android.graphics.BitmapFactory.decodeFile(File(dir, "b$id.png").path)
                        .asImageBitmap()
            }
        val ready = JourneyUiState.Ready(frame, layout, layout, 0, emptyList())
        capture("journey", 121) { step ->
            if (step == 0) {
                JourneyScreenContent(
                    state = JourneyUiState.Idle,
                    controls = JourneyControls(),
                    userName = frame.main.name,
                    notice = null,
                    lockedGameId = null,
                    lockedGameTitle = null,
                    playedGames = emptyList(),
                    playedGamesError = false,
                    onOpenPlayedGamesPicker = {},
                    onSelectGame = { _, _ -> },
                    onBack = {},
                    onOpenSettings = {},
                    onSetMode = {},
                    onSetSpanPreset = {},
                    onSetCustomRange = { _, _ -> },
                    onAddRival = {},
                    onRemoveRival = {},
                    onSetSpeed = {},
                    onSetFollowMode = {},
                    onLoad = {},
                    onRetry = {},
                    onDismissNotice = {},
                    rivalRoster = listOf("Al I. Bi"),
                )
            } else
                Box(Modifier.fillMaxSize()) {
                    val playback = remember { JourneyPlaybackHolder() }
                    JourneyPlayer(
                        ready,
                        JourneyControls(),
                        frame.main.name,
                        rememberChartStyle(),
                        badges,
                        playback = playback,
                        export = rememberJourneyExportState(),
                        onShareVideo = {},
                        onShareImage = {},
                        onSaveVideo = {},
                        onSaveImage = {},
                        onClose = {},
                        onRetry = {},
                        onSetSpeed = {},
                        onSetFollowMode = {},
                    )
                }
        }
    }
}

// The recorder has no mounted device storage. Avoid querying a nonexistent primary volume.
@org.robolectric.annotation.Implements(android.os.Environment::class)
class CaptureStorage : org.robolectric.shadows.ShadowEnvironment() {
    companion object {
        @JvmStatic
        @org.robolectric.annotation.Implementation
        fun isExternalStorageManager() = false
    }
}
