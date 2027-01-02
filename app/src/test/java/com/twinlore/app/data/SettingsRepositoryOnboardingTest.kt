package com.twinlore.app.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.twinlore.app.data.SettingsRepository.Companion.dataStore
import com.twinlore.app.domain.AppFeature
import com.twinlore.app.domain.VaultTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SettingsRepositoryOnboardingTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @After
    fun clearOnboardingPreferences() = runTest {
        context.dataStore.edit {
            it.remove(booleanPreferencesKey("tour_pending"))
            it.remove(stringPreferencesKey("device_id"))
            it.remove(booleanPreferencesKey("notes_configured"))
            it.remove(androidx.datastore.preferences.core.floatPreferencesKey("notes_text_zoom"))
            it.remove(stringSetPreferencesKey("visible_features"))
            it.remove(stringSetPreferencesKey("custom_vault_features"))
            it.remove(booleanPreferencesKey("internal_library"))
            it.remove(stringPreferencesKey("home_folder_uri"))
            it.remove(booleanPreferencesKey("achievements_tab_visible"))
            it.remove(booleanPreferencesKey("ai_bottom_tab_visible"))
        }
        Unit
    }

    @Test
    fun customToolsSurvivePresetChangesAndRestart() = runTest {
        val settings = SettingsRepository(context)
        settings.setVisibleFeatures(AppFeature.essentials)
        settings.restoreCustomFeatures()
        assertEquals(AppFeature.essentials, settings.visibleFeatures.first())
        settings.setFeatureVisible(AppFeature.ACHIEVEMENTS, true)
        settings.setVisibleFeatures(AppFeature.fullExperience)
        settings.setVisibleFeatures(AppFeature.essentials)
        val reopened = SettingsRepository(context)
        reopened.restoreCustomFeatures()
        assertEquals(AppFeature.essentials + AppFeature.ACHIEVEMENTS, reopened.visibleFeatures.first())

        reopened.setVisibleFeatures(emptySet())
        reopened.setVisibleFeatures(AppFeature.fullExperience)
        reopened.restoreCustomFeatures()
        assertTrue(reopened.visibleFeatures.first().isEmpty())
    }

    @Test
    fun `tour remains available until dismissed and stays dismissed on restart`() = runTest {
        val settings = SettingsRepository(context)
        settings.initializeOnboarding { false }
        assertTrue(settings.tourPending.first())
        settings.dismissTour()
        settings.initializeOnboarding { false }
        assertFalse(settings.tourPending.first())
    }

    @Test
    fun `recovering a library keeps the tour pending until startup is ready`() = runTest {
        val settings = SettingsRepository(context)
        settings.initializeOnboarding { true }
        assertTrue(settings.tourPending.first())
    }

    @Test
    fun `upgrade with configured library and tools offers the tour once`() = runTest {
        val settings = SettingsRepository(context)
        settings.setHomeFolderUri("content://library")
        settings.setVisibleFeatures(setOf(AppFeature.SLEEP))
        settings.initializeOnboarding { error("Configured library should not be scanned") }
        assertTrue(settings.tourPending.first())

        settings.dismissTour()
        val restarted = SettingsRepository(context)
        restarted.initializeOnboarding { error("Configured library should not be scanned") }
        assertFalse(restarted.tourPending.first())
        assertEquals("content://library", restarted.homeFolderUri.first())
        assertEquals(setOf(AppFeature.SLEEP), restarted.visibleFeatures.first())
    }

    @Test
    fun `a clean install has usable internal storage and Essentials`() = runTest {
        val settings = SettingsRepository(context)

        settings.initializeOnboarding { false }

        assertEquals(settings.internalLibraryUri.toString(), settings.homeFolderUri.first())
        assertTrue(settings.internalLibraryDirectory.isDirectory)
        assertTrue(settings.internalLibraryDirectory.canWrite())
        assertEquals(AppFeature.essentials, settings.visibleFeatures.first())
    }

    @Test
    fun `a generated device ID before startup still uses Essentials and internal storage`() = runTest {
        context.dataStore.edit { it[stringPreferencesKey("device_id")] = "generated" }
        val settings = SettingsRepository(context)
        assertEquals(AppFeature.essentials, settings.visibleFeatures.first())
        settings.initializeOnboarding { false }
        assertEquals(AppFeature.essentials, settings.visibleFeatures.first())
        assertEquals(settings.internalLibraryUri.toString(), settings.homeFolderUri.first())
    }

    @Test
    fun `saving tools before startup does not prevent internal storage setup`() = runTest {
        val settings = SettingsRepository(context)
        settings.setVisibleFeatures(setOf(AppFeature.SLEEP))
        settings.initializeOnboarding { false }
        assertTrue(settings.tourPending.first())
        assertEquals(settings.internalLibraryUri.toString(), settings.homeFolderUri.first())
        assertEquals(setOf(AppFeature.SLEEP), settings.visibleFeatures.first())
    }

    @Test
    fun `only an explicit legacy opt in adds an optional tool`() = runTest {
        context.dataStore.edit { it[booleanPreferencesKey("achievements_tab_visible")] = true }
        val settings = SettingsRepository(context)
        settings.initializeOnboarding { false }
        assertEquals(AppFeature.essentials + AppFeature.ACHIEVEMENTS, settings.visibleFeatures.first())
    }

    @Test
    fun `an upgrade keeps the old folder and explicit tab choices`() = runTest {
        val folder = "content://test/tree/library"
        context.dataStore.edit {
            it[stringPreferencesKey("home_folder_uri")] = folder
            it[booleanPreferencesKey("achievements_tab_visible")] = false
            it[booleanPreferencesKey("ai_bottom_tab_visible")] = false
        }
        val settings = SettingsRepository(context)

        settings.initializeOnboarding { true }

        assertEquals(folder, settings.homeFolderUri.first())
        assertEquals(
            AppFeature.essentials,
            settings.visibleFeatures.first(),
        )
    }

    @Test
    fun `restored library without a folder keeps the recovery path`() = runTest {
        val settings = SettingsRepository(context)

        settings.initializeOnboarding { true }

        assertNull(settings.homeFolderUri.first())
        assertEquals(AppFeature.essentials, settings.visibleFeatures.first())
    }

    @Test
    fun `presets and switches share persisted visibility independently of storage`() = runTest {
        val settings = SettingsRepository(context)
        settings.initializeOnboarding { false }
        settings.setVisibleFeatures(AppFeature.fullExperience)
        settings.setFeatureVisible(AppFeature.SLEEP, false)
        val reopened = SettingsRepository(context)

        reopened.initializeOnboarding { error("Onboarding should only run once") }

        assertFalse(AppFeature.SLEEP in reopened.visibleFeatures.first())
        assertEquals(AppFeature.fullExperience - AppFeature.SLEEP, reopened.visibleFeatures.first())
        assertEquals(settings.internalLibraryUri.toString(), reopened.homeFolderUri.first())
    }

    @Test
    fun `notes text size persists independently of the current vault`() = runTest {
        val settings = SettingsRepository(context)
        assertEquals(1f, settings.notesTextZoom.first(), 0f)
        settings.setNotesTextZoom(1.2f)
        assertEquals(1.2f, SettingsRepository(context).notesTextZoom.first(), 0f)
        settings.setNotesTextZoom(4f)
        assertEquals(3f, settings.notesTextZoom.first(), 0f)
    }

    @Test
    fun `notes start enabled on upgrade and stay off after opting out`() = runTest {
        context.dataStore.edit { it[stringSetPreferencesKey("visible_features")] = setOf("SLEEP") }
        val settings = SettingsRepository(context)
        assertTrue(AppFeature.NOTES in AppFeature.essentials)
        assertEquals(setOf(AppFeature.SLEEP, AppFeature.NOTES), settings.visibleFeatures.first())
        settings.setFeatureVisible(AppFeature.NOTES, false)
        assertEquals(setOf(AppFeature.SLEEP), SettingsRepository(context).visibleFeatures.first())
    }

    @Test
    fun `each dependent tab enables and locks Browser until removed`() = runTest {
        val settings = SettingsRepository(context)
        for (feature in listOf(AppFeature.GUIDES, AppFeature.IMAGES, AppFeature.CHECKLISTS)) {
            context.dataStore.edit {
                it[booleanPreferencesKey("notes_configured")] = true
                it[stringSetPreferencesKey("visible_features")] = setOf(feature.name)
            }
            val expected = setOf(feature, AppFeature.BROWSER)
            assertEquals(expected, settings.visibleFeatures.first())
            settings.setFeatureVisible(AppFeature.BROWSER, false)
            assertEquals(expected, settings.visibleFeatures.first())
            settings.setFeatureVisible(feature, false)
            settings.setFeatureVisible(AppFeature.BROWSER, false)
            assertTrue(settings.visibleFeatures.first().isEmpty())
            settings.setFeatureVisible(feature, true)
            assertEquals(expected, settings.visibleFeatures.first())
        }
    }

    @Test
    fun `Sleep is optional and Browser can stay hidden across restarts`() = runTest {
        val settings = SettingsRepository(context)
        settings.setVisibleFeatures(setOf(AppFeature.ACHIEVEMENTS, AppFeature.AI_ASSISTANT, AppFeature.JOURNEY))
        settings.setFeatureVisible(AppFeature.SLEEP, true)
        val saved = SettingsRepository(context).visibleFeatures.first()
        assertFalse(AppFeature.JOURNEY in saved)
        assertTrue(AppFeature.SLEEP in saved)
        assertEquals(listOf(VaultTab.Achievements, VaultTab.Ai), AppFeature.vaultTabs(saved))
        settings.setFeatureVisible(AppFeature.SLEEP, false)
        assertFalse(AppFeature.SLEEP in settings.visibleFeatures.first())
        assertTrue(AppFeature.vaultTabs(emptySet()).isEmpty())
    }
}
