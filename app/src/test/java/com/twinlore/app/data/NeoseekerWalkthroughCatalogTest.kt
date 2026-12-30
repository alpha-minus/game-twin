package com.twinlore.app.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NeoseekerWalkthroughCatalogTest {
    private val entries = NeoseekerWalkthroughCatalog.parse(
        File("src/main/assets/${NeoseekerWalkthroughCatalog.ASSET_PATH}").readText(),
    )

    @Test fun bundled_index_has_valid_game_specific_links() {
        assertTrue(entries.size >= 1200)
        val walkthroughUrl = Regex("""https://www\.neoseeker\.com/[a-zA-Z0-9_-]+/walkthrough""")
        assertTrue(entries.values.all { it.title.isNotBlank() && walkthroughUrl.matches(it.url) })
    }

    @Test fun edition_years_distinguish_games_with_the_same_title() {
        assertEquals(
            "https://www.neoseeker.com/lords-of-the-fallen/walkthrough",
            entries[normalizeForMatching("Lords of the Fallen (2014)")]?.url,
        )
        assertEquals(
            "https://www.neoseeker.com/lords-of-the-fallen-2023/walkthrough",
            entries[normalizeForMatching("Lords of the Fallen (2023)")]?.url,
        )
        assertNull(entries[normalizeForMatching("Lords of the Fallen")])
    }

    @Test fun ambiguous_normalized_titles_are_skipped() {
        val guides = NeoseekerWalkthroughCatalog.parse("""[["Game X", "game-x"], ["Game-X", "game-x-remake"]]""")
        assertTrue(guides.isEmpty())
    }
}
