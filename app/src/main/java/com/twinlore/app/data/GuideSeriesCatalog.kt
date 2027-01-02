package com.twinlore.app.data

import com.twinlore.app.data.catalog.GameTwinCatalogs
import org.json.JSONObject
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One walkthrough entry within a series catalog: the canonical title and the direct URL
 * to that title's walkthrough page on the series' chosen host. `mapUrl`, when present,
 * points to a dedicated maps page for the title on the same host (currently populated
 * only for Metroid entries — Omega Metroid has per-title /map/ pages).
 */
data class SeriesEntry(val title: String, val url: String, val mapUrl: String? = null)

/** Metadata for the supported series and their fallback guide hubs. */
enum class GuideSeries(val displayName: String, val keyword: String, val hubUrl: String) {
    Metroid("Omega Metroid", "metroid", "https://omegametroid.com/"),
    Zelda("Zelda Dungeon", "zelda", "https://www.zeldadungeon.net/"),
    Pokemon("Bulbapedia", "pokemon", "https://bulbapedia.bulbagarden.net/wiki/Browse:Walkthroughs"),
    FireEmblem("Fire Emblem WoD", "fire emblem", "https://www.fireemblemwod.com/english.htm"),
    FinalFantasy("Jegged", "final fantasy", "https://jegged.com/Games/"),
}

@Singleton
class GuideSeriesCatalog @Inject constructor(private val catalogs: GameTwinCatalogs) {
    val revision = catalogs.revision

    fun match(gameName: String): SeriesMatchResult? = matchSeries(gameName, catalogs.guideSeries.get())

    companion object {
        const val ASSET_PATH = "guide_series_catalog.json"

        internal fun parse(json: String): List<List<SeriesEntry>> {
            val root = JSONObject(json)
            return GuideSeries.entries.map { series ->
                // Older downloaded catalogs predate Jegged. The bundled
                // section fills the gap when the catalog is loaded.
                if (series == GuideSeries.FinalFantasy && !root.has(series.name)) {
                    return@map emptyList()
                }
                val rows = root.getJSONArray(series.name)
                require(rows.length() > 0) { "Empty guide series: ${series.name}" }
                List(rows.length()) { index ->
                    val entry = rows.getJSONObject(index)
                    SeriesEntry(
                        title = entry.getString("title").also { require(it.isNotBlank()) },
                        url = entry.getString("url").also { require(it.startsWith("https://")) },
                        mapUrl = entry.optString("mapUrl").takeIf { it.isNotBlank() }
                            ?.also { require(it.startsWith("https://")) },
                    )
                }
            }
        }
    }
}

/**
 * Result of matching a vault name against the series catalog.
 *
 * - [Direct] — a curated title is contained in the normalized name. Series keyword
 *   is NOT required (so "Phantom Hourglass" alone matches the Zelda entry).
 * - [Hub]    — no curated title matched, but the series keyword IS present in the name;
 *   the series' [hubUrl] is the fallback target.
 * - null returned by [matchSeries] — no entry matched and no series keyword present.
 */
sealed class SeriesMatchResult {
    abstract val series: GuideSeries

    data class Direct(override val series: GuideSeries, val entry: SeriesEntry) : SeriesMatchResult()
    data class Hub(override val series: GuideSeries) : SeriesMatchResult()
}

/**
 * Match a vault game name against the curated catalog.
 *
 * Returns:
 * - `Direct(series, entry)` when distinctive game-name tokens overlap an entry's
 *   tokens. The previous substring approach failed when the entry was longer than
 *   the game name (e.g. vault "Pokemon HeartGold" against entry "Pokemon HeartGold
 *   and SoulSilver"). Token overlap with series-keyword filtering catches both:
 *
 *     1. Normalize both game name and entry title via [normalizeForMatching].
 *     2. Split each into whitespace tokens.
 *     3. Drop the series keyword from the game tokens (so just "Zelda" alone
 *        never produces a Direct match — it falls to Hub).
 *     4. Also drop any token that appears in >= 50% of this series' entries
 *        (catches things like "metroid" being non-distinctive within the Metroid
 *        catalog without hardcoding per-series stopword lists).
 *     5. If no distinctive game tokens remain, no Direct match.
 *     6. Score each entry by `|distinctiveGameTokens ∩ entryTokens|`.
 *     7. Pick the entry with the highest score; tiebreak by shorter title
 *        (so "Pokemon Diamond" picks "Pokemon Diamond and Pearl" over the longer
 *        "Pokemon Brilliant Diamond and Shining Pearl" when both score 1).
 *
 * - `Hub(series)` if no Direct match but the series keyword is present in the name.
 * - `null` if no entry matches and no series keyword is present.
 *
 * Series are tested in enum declaration order (Metroid, Zelda, Pokemon); first match wins.
 */
internal fun matchSeries(gameName: String, entries: List<List<SeriesEntry>>): SeriesMatchResult? {
    if (gameName.isBlank()) return null
    val normalized = normalizeForMatching(gameName)
    if (normalized.isEmpty()) return null
    val gameTokens = normalized.split(' ').filter { it.isNotBlank() }.toSet()
    // Try series whose keyword appears in the game name first. Otherwise
    // declaration order. Without this, vault "Pokemon Sword" would land on
    // Zelda's "Skyward Sword" entry (matched on the bare "sword" token)
    // because the Zelda series is iterated before Pokemon.
    val orderedSeries = GuideSeries.values().sortedByDescending {
        if (normalized.contains(it.keyword)) 1 else 0
    }
    for (series in orderedSeries) {
        val keywordInName = normalized.contains(series.keyword)
        val seriesEntries = entries[series.ordinal]
        val direct = if (series == GuideSeries.FinalFantasy) {
            matchFinalFantasy(normalized, seriesEntries)
        } else {
            val tokens = if (series == GuideSeries.Pokemon) pokemonTokens(normalized) else gameTokens
            matchEntryByTokens(series, seriesEntries, tokens, keywordInName)
        }
        if (direct != null) return SeriesMatchResult.Direct(series, direct)
        if (keywordInName) return SeriesMatchResult.Hub(series)
    }
    return null
}

// Keep word order and require a known edition. Token overlap would send VII Remake
// to the original VII walkthrough and could confuse X with X-2.
private fun matchFinalFantasy(normalized: String, entries: List<SeriesEntry>): SeriesEntry? {
    val number = when (normalized.removeSuffix(" remastered").removeSuffix(" hd remaster")) {
        "final fantasy vii", "final fantasy 7" -> "VII"
        "final fantasy viii", "final fantasy 8" -> "VIII"
        "final fantasy ix", "final fantasy 9" -> "IX"
        "final fantasy x", "final fantasy 10" -> "X"
        "final fantasy x 2", "final fantasy 10 2" -> "X-2"
        "final fantasy xii", "final fantasy 12",
        "final fantasy xii the zodiac age", "final fantasy 12 the zodiac age" -> "XII"
        else -> return null
    }
    return entries.firstOrNull { it.title == "Final Fantasy $number" }
}

// Spaced cartridge names otherwise match Red/Blue or Gold/Silver.
private fun pokemonTokens(normalized: String): Set<String> =
    normalized.replace(Regex("""\b(fire red|leaf green|heart gold|soul silver)\b""")) {
        it.value.replace(" ", "")
    }.split(' ').toSet()

/**
 * Generic stopwords filtered from both game tokens and entry tokens before
 * scoring. Covers English filler (the, of, a, an, ...) and common version/
 * release suffix words on vault names ("Pokemon Yellow Version Special
 * Pikachu Edition" should match "Pokemon Yellow" despite the noise).
 */
private val MATCHER_STOPWORDS = setOf(
    // English filler.
    "the", "of", "a", "an", "in", "on", "at", "for", "to", "with", "by", "plus",
    // Version / release suffix words seen on real vault names.
    "version", "edition", "deluxe", "remastered", "remaster", "hd", "definitive",
    "complete", "ultimate", "enhanced", "directors", "cut", "anniversary",
)

/**
 * Minimum F1 score (harmonic mean of precision and recall over distinctive
 * tokens) for a Direct match. F1 naturally rejects sparse single-token
 * coincidences ("Final Fantasy X" matching "Pokemon X and Y" on bare "x")
 * without needing to enumerate every English filler word as a stopword.
 *
 * 0.45 lets through real but noisy vault names like "Pokemon Yellow Version
 * Special Pikachu Edition" (F1 ~0.50 against "Pokemon Yellow") while filtering
 * "pokemon fan project alpha" against ORAS (F1 ~0.29).
 */
private const val MIN_F1 = 0.45

/**
 * Token-overlap matcher with series-keyword + dynamic-frequency + stopword
 * filtering and a coverage-ratio floor. See [matchSeries] KDoc.
 */
private fun matchEntryByTokens(
    series: GuideSeries,
    entries: List<SeriesEntry>,
    gameTokens: Set<String>,
    keywordInName: Boolean,
): SeriesEntry? {
    val entryTokenMap = entries.associateWith {
        normalizeForMatching(it.title).split(' ').filter { tok -> tok.isNotBlank() }.toSet()
    }
    if (entryTokenMap.isEmpty()) return null

    // When the series keyword is absent from the game name, a single shared
    // token is too weak to anchor a Direct match: the keyword itself is dropped
    // from both sides (below), so "Super Metroid" reduces to just "super", which
    // any "Super <X>" game (e.g. "Super Mario Galaxy") would hit. Require >= 2
    // distinctive overlapping tokens in that case — a genuinely distinctive
    // multi-word title ("Phantom Hourglass") still matches without the keyword,
    // but a generic single-token coincidence does not. With the keyword present
    // a single distinctive token still suffices ("Pokemon Yellow" on "yellow").
    val minScore = if (keywordInName) 1 else 2

    // Tokens that appear in at least half of the series' entries are
    // non-distinctive within this series (catches "metroid" being noise inside
    // the Metroid catalog without hand-curated per-series lists).
    val halfThreshold = (entryTokenMap.size + 1) / 2
    val tokenCounts = entryTokenMap.values.flatten().groupingBy { it }.eachCount()
    val dynamicNondistinctive = tokenCounts.filterValues { it >= halfThreshold }.keys

    fun distinctive(tokens: Set<String>): Set<String> =
        tokens - series.keyword - dynamicNondistinctive - MATCHER_STOPWORDS

    val gameDistinctive = distinctive(gameTokens)
    if (gameDistinctive.isEmpty()) return null

    return entryTokenMap.entries
        .mapNotNull { (entry, tokens) ->
            val entryDistinctive = distinctive(tokens)
            if (entryDistinctive.isEmpty()) return@mapNotNull null
            val score = gameDistinctive.intersect(entryDistinctive).size
            if (score < minScore) return@mapNotNull null
            val precision = score.toDouble() / gameDistinctive.size
            val recall = score.toDouble() / entryDistinctive.size
            val f1 = 2 * precision * recall / (precision + recall)
            if (f1 < MIN_F1) return@mapNotNull null
            Triple(entry, score, normalizeForMatching(entry.title).length)
        }
        // Highest score wins; tied scores tiebreak by shorter entry title
        // (so "Pokemon Diamond" picks DP over BDSP when both score 1).
        // compareBy(score) ascending + maxWithOrNull returns largest score;
        // thenByDescending(length) for tied scores returns smallest length.
        .maxWithOrNull(
            compareBy<Triple<SeriesEntry, Int, Int>> { it.second }
                .thenByDescending { it.third }
        )
        ?.first
}

/**
 * Normalize a name for relaxed substring matching. Shared between the guide
 * series matcher (this file) and the VGMaps catalog matcher.
 *
 * 1. Strip Unicode combining marks (Pokémon to Pokemon)
 * 2. Lowercase
 * 3. Replace any run of non-alphanumeric ASCII with a single space
 * 4. Drop the connective word "and"
 * 5. Collapse whitespace and trim
 */
internal fun normalizeForMatching(s: String): String {
    val decomposed = Normalizer.normalize(s, Normalizer.Form.NFD)
    val stripped = decomposed.replace(Regex("\\p{Mn}+"), "")
    val lowered = stripped.lowercase()
    val ascii = lowered.replace(Regex("[^a-z0-9]+"), " ")
    val noAnd = ascii.replace(Regex("\\band\\b"), " ")
    return noAnd.replace(Regex("\\s+"), " ").trim()
}
