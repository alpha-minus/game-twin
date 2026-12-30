package com.twinlore.app.domain

enum class AppFeature(val vaultTab: VaultTab? = null) {
    GUIDES(VaultTab.Guide),
    IMAGES(VaultTab.Map),
    ACHIEVEMENTS(VaultTab.Achievements),
    CHECKLISTS(VaultTab.Checklist),
    NOTES(VaultTab.Notes),
    BROWSER(VaultTab.Browser),
    AI_ASSISTANT(VaultTab.Ai),
    // Sleep is a bottom-bar destination that restores the prior tab on wake.
    SLEEP,
    JOURNEY;

    companion object {
        val essentials: Set<AppFeature> = setOf(GUIDES, IMAGES, BROWSER, NOTES)
        val fullExperience: Set<AppFeature> = entries.toSet() - JOURNEY

        fun requiresBrowser(features: Set<AppFeature>) =
            GUIDES in features || IMAGES in features || CHECKLISTS in features

        fun withDependencies(features: Set<AppFeature>): Set<AppFeature> =
            (if (requiresBrowser(features)) features + BROWSER else features) - JOURNEY

        fun vaultTabs(features: Set<AppFeature>): List<VaultTab> {
            val visible = withDependencies(features)
            return entries.filter { it in visible }.mapNotNull { it.vaultTab }
        }
    }
}
