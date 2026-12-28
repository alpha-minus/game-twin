package com.twinlore.app.domain

enum class AppFeature(val vaultTab: VaultTab? = null) {
    GUIDES(VaultTab.Guide),
    IMAGES(VaultTab.Map),
    ACHIEVEMENTS(VaultTab.Achievements),
    CHECKLISTS(VaultTab.Checklist),
    BROWSER(VaultTab.Browser),
    AI_ASSISTANT(VaultTab.Ai),
    JOURNEY;

    companion object {
        val essentials: Set<AppFeature> = setOf(GUIDES, IMAGES, BROWSER)
        val fullExperience: Set<AppFeature> = entries.toSet()

        fun vaultTabs(features: Set<AppFeature>): List<VaultTab> =
            entries.filter { it == BROWSER || it in features }.mapNotNull { it.vaultTab }
    }
}
