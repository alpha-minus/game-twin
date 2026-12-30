package com.twinlore.app.data

import java.text.Normalizer

/**
 * IGN wiki guides are addressed by a slug derived from the game name:
 * accents are stripped, the text is lowercased, and every run of
 * non-alphanumeric characters (spaces, ":", "-", etc.) collapses to a single
 * "-". Digits are kept so sequels survive ("God of War 2" → "god-of-war-2").
 *
 *   "Castlevania: Circle of the Moon" → castlevania-circle-of-the-moon
 *   "Pokémon Red"                     → pokemon-red
 */
internal fun ignSlug(name: String): String {
    val noAccents = Normalizer.normalize(name, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
    return noAccents.lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
}

private const val IGN_WIKIS_URL = "https://www.ign.com/wikis"

private val curatedIgnSlugs = mapOf(
    "the-simpsons-hit-run" to "the-simpsons-hit-run",
    "the-simpsons-hit-and-run" to "the-simpsons-hit-run",
    "simpsons-hit-run" to "the-simpsons-hit-run",
    "simpsons-hit-and-run" to "the-simpsons-hit-run",
)

internal fun curatedIgnGuideUrl(gameName: String): String? =
    curatedIgnSlugs[ignSlug(gameName)]?.let { "$IGN_WIKIS_URL/$it" }

/**
 * Build the IGN wiki guide URL for [gameName] (the game's wiki landing page —
 * no "/walkthrough" suffix). Falls back to the IGN wikis landing page when the
 * name has no usable characters.
 */
internal fun ignGuideUrl(gameName: String): String {
    val slug = ignSlug(gameName)
    return if (slug.isEmpty()) IGN_WIKIS_URL else "$IGN_WIKIS_URL/$slug"
}

internal fun ignSearchFallback(gameName: String?, url: String?): String? {
    val name = gameName?.trim() ?: return null
    if (ignSlug(name).isEmpty() || url?.substringBefore('#')?.trimEnd('/') != ignGuideUrl(name)) return null
    val query = java.net.URLEncoder.encode(name, "UTF-8")
    return "https://www.ign.com/search?q=$query&type=Guides&intent=guides"
}

// IGN can render an error page with a successful HTTP response.
internal val ignMissingPageJs = """
    (function() {
        var missing = /^(?:oops[!,.]?\s*)?(?:404[\s:–-]*)?(?:(?:this |the |that )?page (?:not found|doesn['’]t exist|does not exist)|404)(?:[.!]|\s*[-|] IGN)?$/i;
        if (missing.test(document.title.trim())) return true;
        var heading = document.querySelector('main h1, h1, [role="heading"]');
        if (heading && missing.test(heading.innerText.trim())) return true;
        return (document.body.innerText || '').trim().split(/\n+/).slice(0, 12)
            .some(function(line) { return line.trim() !== '404' && missing.test(line.trim()); });
    })()
""".trimIndent()
