package com.twinlore.app.data.steam

/**
 * One curated Steam Community guide for a PC game.
 *
 * [guideId] is the guide's Steam `publishedfileid`, so [guideUrl] deep-links
 * straight to that specific guide. [appId] is the game's Steam app id, stored
 * for favicon / future use only — it is NOT used for matching (matching is by
 * [title], like every other catalog). Set [exactTitleOnly] when the guide
 * should require the same canonical title, including the game subtitle.
 */
data class SteamGuideEntry(
    val title: String,
    val guideId: String,
    val appId: Long? = null,
    val exactTitleOnly: Boolean = false,
) {
    val guideUrl: String
        get() = "https://steamcommunity.com/sharedfiles/filedetails/?id=$guideId"
}
