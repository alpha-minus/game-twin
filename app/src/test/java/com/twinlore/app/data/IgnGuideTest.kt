package com.twinlore.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IgnGuideTest {
    @Test fun `missing wiki searches for the original vault name`() {
        assertEquals(
            "https://www.ign.com/search?q=Simpsons+hit+and+run&type=Guides&intent=guides",
            ignSearchFallback("Simpsons hit and run", "https://www.ign.com/wikis/simpsons-hit-and-run")
        )
        assertEquals(
            "https://www.ign.com/search?q=The+Simpsons+Hit+%26+Runjsh&type=Guides&intent=guides",
            ignSearchFallback("The Simpsons Hit & Runjsh", "https://www.ign.com/wikis/the-simpsons-hit-runjsh")
        )
    }

    @Test fun `unrelated pages and search results never redirect`() {
        val wiki = ignGuideUrl("Mario")
        assertEquals(null, ignSearchFallback("Mario", "$wiki/Level_1"))
        assertEquals(null, ignSearchFallback("Luigi", wiki))
        assertEquals(null, ignSearchFallback("Mario", ignSearchFallback("Mario", wiki)))
        assertEquals(null, ignSearchFallback("", ignGuideUrl("")))
    }

    @Test fun `colon and spaces collapse to single dash`() {
        assertEquals("castlevania-circle-of-the-moon", ignSlug("Castlevania: Circle of the Moon"))
    }

    @Test fun `accents are stripped`() {
        assertEquals("pokemon-red", ignSlug("Pokémon Red"))
    }

    @Test fun `digits are kept so sequels survive`() {
        assertEquals("god-of-war-2", ignSlug("God of War 2"))
        assertEquals("sonic-the-hedgehog-3", ignSlug("Sonic the Hedgehog 3"))
    }

    @Test fun `leading and trailing separators are trimmed`() {
        assertEquals("mega-man-x", ignSlug("  Mega Man X!  "))
    }

    @Test fun `builds the wiki guide url`() {
        assertEquals(
            "https://www.ign.com/wikis/castlevania-circle-of-the-moon",
            ignGuideUrl("Castlevania: Circle of the Moon"),
        )
    }

    @Test fun `blank name falls back to the wikis landing page`() {
        assertEquals("https://www.ign.com/wikis", ignGuideUrl("   "))
    }

    @Test fun `Hit and Run title variants open the curated wiki`() {
        val url = "https://www.ign.com/wikis/the-simpsons-hit-run"
        for (name in listOf("The Simpsons: Hit & Run", "The Simpsons - Hit & Run", "Simpsons Hit and Run")) {
            assertEquals(url, curatedIgnGuideUrl(name))
        }
        assertNull(curatedIgnGuideUrl("The Simpsons: Road Rage"))
    }
}
