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
        provider[StrategyWikiMatchViewModel::class.java]
        provider[CodeWheelMatchViewModel::class.java]
        provider[GameFaqsMatchViewModel::class.java]
        provider[SteamGuideMatchViewModel::class.java]
    }

    private fun capture(name: String, count: Int, content: @Composable (Int) -> Unit) {
        var step by mutableIntStateOf(0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                ThemedContent(ThemePalette.OBSIDIAN, AppFont.DEFAULT) {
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
            if (name == "browser" && index > 0) {
                when (index) {
                    1 -> compose.onNodeWithContentDescription("Search the web").performClick()
                    2 -> compose.onNode(hasSetTextAction()).performTextInput("missile")
                    3 -> compose.onNode(hasSetTextAction()).performTextInput(" locations")
                    4 -> compose.onNode(hasSetTextAction()).performImeAction()
                }
                compose.mainClock.advanceTimeBy(400)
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
                if (name == "tools" || (name == "images" && index == 2)) {
                    val panel =
                        android.view.inspector.WindowInspector.getGlobalWindowViews().last {
                            it != compose.activity.window.decorView
                        }
                    canvas.drawColor(0x89000000.toInt())
                    canvas.translate(
                        (view.width - panel.width) / 2f,
                        (view.height - panel.height) / 2f,
                    )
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
        body: @Composable () -> Unit,
    ) {
        val buttons =
            listOf(
                    Icons.Default.ArrowBack to "Library",
                    Icons.Default.MenuBook to "Guide",
                    Icons.Default.Map to "Image",
                    Icons.Default.EmojiEvents to "Achieve",
                    Icons.Default.Checklist to "Checklist",
                    Icons.Default.Language to "Browser",
                    Icons.Default.AutoAwesome to "AI",
                    Icons.Default.Bedtime to "Sleep",
                    Icons.Default.MoreHoriz to "Tools",
                )
                .filter { includeSleep || it.second != "Sleep" }
                .filter { !essentials || it.second in setOf("Library", "Guide", "Image", "Browser", "Tools") }
        Column(Modifier.fillMaxSize()) {
            VaultSessionTopBarRow(
                StatusBarMode.OFF,
                true,
                title = {
                    Text(
                        title,
                        it,
                        color = accent,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                },
                pin = { PinTopBarButtonContent(false, {}, iconSize = 20.dp) },
                divider = {},
                cluster = {},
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
        capture("guides", 4) { index ->
            val step = index % 3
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
        capture("checklists", 4) { n ->
            val vm =
                remember(n) {
                    mock<ChecklistViewModel>().apply {
                        whenever(vaultName).thenReturn(MutableStateFlow(game))
                        whenever(vaultArtworkResourceId).thenReturn(MutableStateFlow(null))
                        whenever(tabs)
                            .thenReturn(
                                MutableStateFlow(
                                    listOf(ChecklistTab("t", "v", "Quests", 3, 0, 0, 0))
                                )
                            )
                        whenever(activeTabId).thenReturn(MutableStateFlow("t"))
                        whenever(searchQuery).thenReturn(MutableStateFlow(""))
                        whenever(pasteSheetOpen).thenReturn(MutableStateFlow(false))
                        whenever(hideCompleted).thenReturn(MutableStateFlow(false))
                        whenever(tapGameHighScore).thenReturn(MutableStateFlow(0))
                        whenever(events).thenReturn(emptyFlow())
                        whenever(completionByTabId)
                            .thenReturn(MutableStateFlow(mapOf("t" to (n to 3))))
                        val section =
                            ChecklistSection("s", "v", "t", "Patent Office", true, 0, 0, 0)
                        val items =
                            listOf(
                                    "Find the Fold Suit",
                                    "Sneak past Al I. Bi",
                                    "File the escape plan",
                                )
                                .mapIndexed { i, title ->
                                    ChecklistItem("$i", "v", "t", "s", title, i < n, i, 0, 0)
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
            val screenshot = step in 1..3
            VaultFrame(2, if (screenshot) "Screenshot" else "Sector 7  /  Patent Office", essentials = step != 4) {
                val marks =
                    listOf(MapMarker("a", .84f, .46f, 1f, 0f, 0f, 1))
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
                    256,
                    341,
                    cache,
                )
            }
        }
        capture("library", 1) {
            Column {
                LibraryTopMenuBar(
                    "",
                    {},
                    {},
                    {},
                    {},
                    {},
                    {},
                    {},
                    firstButtonFocusRequester = remember { FocusRequester() },
                )
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    listOf(game, "The Last Vent", "Circuit Court").forEachIndexed { index, name ->
                        val vault =
                            Vault(
                                "v$index",
                                name,
                                null,
                                null,
                                systemeid = null,
                                gameId = null,
                                source = null,
                                artworkResourceId = "art$index",
                                lastOpened = null,
                                createdAt = Date(),
                            )
                        VaultGridItem(
                            vault,
                            Modifier.weight(1f),
                            onClick = {},
                            isDarkTheme = true,
                            ledEnabled = false,
                        )
                    }
                }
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
