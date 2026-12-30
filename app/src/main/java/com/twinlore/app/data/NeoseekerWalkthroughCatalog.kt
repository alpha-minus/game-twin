package com.twinlore.app.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import javax.inject.Inject
import javax.inject.Singleton

data class NeoseekerWalkthrough(val title: String, val url: String)

/** Game-specific wiki walkthroughs from https://www.neoseeker.com/walkthroughs/. */
@Singleton
class NeoseekerWalkthroughCatalog @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val byTitle by lazy {
        val json = context.assets.open(ASSET_PATH).bufferedReader().use { it.readText() }
        parse(json)
    }

    fun match(gameName: String): NeoseekerWalkthrough? = byTitle[normalizeForMatching(gameName)]

    companion object {
        const val ASSET_PATH = "neoseeker_walkthroughs.json"

        internal fun parse(json: String): Map<String, NeoseekerWalkthrough> {
            val rows = JSONArray(json)
            val guides = (0 until rows.length()).map { index ->
                val row = rows.getJSONArray(index)
                val title = row.getString(0)
                val slug = row.getString(1)
                NeoseekerWalkthrough(title, "https://www.neoseeker.com/$slug/walkthrough")
            }
            // Keep edition years and other qualifiers. Skip ambiguous matches
            // if two wiki guides still share a title after normalization.
            return guides.groupBy { normalizeForMatching(it.title) }
                .mapNotNull { (key, entries) ->
                    entries.singleOrNull()?.let { key to it }
                }.toMap()
        }
    }
}
