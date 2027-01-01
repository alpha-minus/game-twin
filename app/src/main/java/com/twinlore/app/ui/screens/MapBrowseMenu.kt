package com.twinlore.app.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.hilt.navigation.compose.hiltViewModel
import com.twinlore.app.data.ContentSources
import com.twinlore.app.data.FocusColor
import com.twinlore.app.data.GuideSeries
import com.twinlore.app.data.SearchEngine
import com.twinlore.app.data.SeriesMatchResult
import com.twinlore.app.data.neoseekerSearchUrl
import com.twinlore.app.ui.LocalCachedFocusColor

/**
 * Source panel shown when the user taps **Browse Image** on the Maps tab picker.
 *
 * Show the series match first when available, followed by the native VGMaps
 * picker, Neoseeker and a search using the configured image search engine.
 *
 * Zelda and Pokemon series matches are intentionally filtered out — the user
 * requested Metroid-only for this menu.
 *
 * @param expanded whether the menu is visible (caller-owned).
 * @param gameName vault display name; blank still shows defaults but disables
 *   per-game search-query prepending.
 * @param currentSearchEngine the user's chosen search engine for image search.
 * @param buildImageSearchUrlForEngine builds an image-search URL for a given engine
 *   and query — reused from `GuideBrowserHelpers.kt`. Threaded in so the menu has
 *   no static dependency on a global helper.
 * @param onPickUrl called when the user picks any row; receives the URL to load
 *   in the Browser tab.
 * @param onOpenVgmapsPicker called when the user taps the VGMaps row; opens
 *   the VGMaps picker screen.
 * @param onDismiss called when the menu is dismissed without a pick.
 * @param onOpenSupportUrl called when the user taps the support chip on a row; receives
 *   the source's support URL and should open it in the Browser tab.
 */
@Composable
fun MapBrowseMenu(
    expanded: Boolean,
    gameName: String,
    currentSearchEngine: SearchEngine,
    buildImageSearchUrlForEngine: (SearchEngine, String) -> String,
    onPickUrl: (String) -> Unit,
    onOpenVgmapsPicker: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSupportUrl: (String) -> Unit = {},
) {
    val seriesVm: GuideSeriesMatchViewModel = hiltViewModel()
    val catalogRevision by seriesVm.catalogRevision.collectAsState()
    val seriesMatch = remember(gameName, catalogRevision) {
        seriesVm.match(gameName)?.takeIf { it.series == GuideSeries.Metroid }
    }

    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val focusColorState by settingsViewModel.focusColor.collectAsState(initial = FocusColor.CRIMSON)
    val cachedFocusColor = LocalCachedFocusColor.current?.value
    val focusColor = com.twinlore.app.ui.theme.launchColor(cachedFocusColor ?: focusColorState.color, MaterialTheme.colorScheme.surface)

    val firstRowFocusRequester = remember { FocusRequester() }
    if (!expanded) return
    SourcePanel("Browse images", onDismiss) {
        val safeName = gameName.trim()

        SourceHeading("Recommended")
        // 1. Metroid series row (optional, highlighted). Label is just "Omega Metroid"
        //    (fits the row's width budget); the "Go to <Game> maps" message lives in
        //    the subtitle with the game name styled in focus color so it still pops.
        if (seriesMatch != null) {
            val (subtitle, url) = when (seriesMatch) {
                is SeriesMatchResult.Direct -> {
                    val annotatedSubtitle = buildAnnotatedString {
                        append("Go to ")
                        withStyle(SpanStyle(color = focusColor, fontWeight = FontWeight.Bold)) {
                            append(seriesMatch.entry.title)
                        }
                        append(" maps")
                    }
                    // Use the curated per-title map page when present; otherwise fall back
                    // to a Google site-restricted image search on omegametroid.com.
                    val target = seriesMatch.entry.mapUrl
                        ?: omegaMetroidMapsSearchUrl(seriesMatch.entry.title)
                    annotatedSubtitle to target
                }
                is SeriesMatchResult.Hub ->
                    AnnotatedString("Browse Omega Metroid maps") to
                        // No curated map for unmatched titles — fall back to site search.
                        omegaMetroidMapsSearchUrl(safeName.ifBlank { "Metroid" })
            }
            VaultSourceRow(
                label = AnnotatedString("Omega Metroid"),
                subtitle = subtitle,
                onClick = { onPickUrl(url) },
                focusColor = focusColor,
                externalFocusRequester = firstRowFocusRequester,
                highlighted = true,
                faviconHost = "omegametroid.com",
                supportUrl = ContentSources.byFaviconHost("omegametroid.com")?.supportUrl,
                onOpenSupport = onOpenSupportUrl,
            )
        }

        VaultSourceRow(
            label = AnnotatedString("VGMaps"),
            subtitle = AnnotatedString(
                if (safeName.isNotBlank()) "Browse vgmaps.com maps for $safeName"
                else "Browse vgmaps.com"
            ),
            onClick = {
                onDismiss()
                onOpenVgmapsPicker()
            },
            focusColor = focusColor,
            externalFocusRequester = if (seriesMatch == null) firstRowFocusRequester else null,
            highlighted = true,
            faviconHost = "vgmaps.com",
            supportUrl = ContentSources.byFaviconHost("vgmaps.com")?.supportUrl,
            onOpenSupport = onOpenSupportUrl,
        )

        SourceHeading("Search by game title")
        VaultSourceRow(
            label = AnnotatedString("Neoseeker"),
            subtitle = AnnotatedString("Search maps and charts"),
            onClick = { onPickUrl(neoseekerSearchUrl(safeName)) },
            focusColor = focusColor,
            externalFocusRequester = null,
            faviconHost = "neoseeker.com",
            supportUrl = ContentSources.byFaviconHost("neoseeker.com")?.supportUrl,
            onOpenSupport = onOpenSupportUrl,
        )

        // 3. Google — the remaining generic image-search shortcut. Routes through the
        //    user's chosen image search engine. The other five categories (Cheat Sheet,
        //    100% Completion, Resource Farming, Boss / Enemy Location, Puzzle Solutions)
        //    moved to the browser landing page's quick-search templates.
        VaultSourceRow(
            label = AnnotatedString("Google"),
            subtitle = AnnotatedString("Search full map image"),
            onClick = {
                val query = if (safeName.isNotBlank()) "$safeName full map high resolution"
                            else "full map high resolution"
                onPickUrl(buildImageSearchUrlForEngine(currentSearchEngine, query))
            },
            focusColor = focusColor,
            // The search engine's host as the icon signals "this opens a web image
            // search" — the actual engine respects the user's setting.
            faviconHost = "google.com",
        )
    }
}

/**
 * Google image search restricted to omegametroid.com for the supplied game name.
 * tbm=isch forces image-results mode (consistent with buildImageSearchUrlForEngine).
 */
private fun omegaMetroidMapsSearchUrl(gameName: String): String {
    val q = java.net.URLEncoder.encode("site:omegametroid.com $gameName map", "UTF-8")
    return "https://www.google.com/search?tbm=isch&q=$q"
}
