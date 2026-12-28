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
            it.remove(stringSetPreferencesKey("visible_features"))
            it.remove(booleanPreferencesKey("internal_library"))
            it.remove(stringPreferencesKey("home_folder_uri"))
            it.remove(booleanPreferencesKey("achievements_tab_visible"))
            it.remove(booleanPreferencesKey("ai_bottom_tab_visible"))
        }
        Unit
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
            AppFeature.fullExperience - setOf(AppFeature.ACHIEVEMENTS, AppFeature.AI_ASSISTANT),
            settings.visibleFeatures.first(),
        )
    }

    @Test
    fun `restored library without a folder keeps the old tabs and the recovery path`() = runTest {
        val settings = SettingsRepository(context)

        settings.initializeOnboarding { true }

        assertNull(settings.homeFolderUri.first())
        assertEquals(AppFeature.fullExperience, settings.visibleFeatures.first())
    }

    @Test
    fun `presets and switches share persisted visibility independently of storage`() = runTest {
        val settings = SettingsRepository(context)
        settings.initializeOnboarding { false }
        settings.setVisibleFeatures(AppFeature.fullExperience)
        settings.setFeatureVisible(AppFeature.JOURNEY, false)
        val reopened = SettingsRepository(context)

        reopened.initializeOnboarding { error("Onboarding should only run once") }

        assertFalse(AppFeature.JOURNEY in reopened.visibleFeatures.first())
        assertEquals(AppFeature.fullExperience - AppFeature.JOURNEY, reopened.visibleFeatures.first())
        assertEquals(settings.internalLibraryUri.toString(), reopened.homeFolderUri.first())
    }

    @Test
    fun `Browser returns for saved choices that excluded it and cannot be hidden`() = runTest {
        context.dataStore.edit {
            it[stringSetPreferencesKey("visible_features")] = setOf(AppFeature.GUIDES.name)
        }
        val settings = SettingsRepository(context)
        assertEquals(setOf(AppFeature.GUIDES, AppFeature.BROWSER), settings.visibleFeatures.first())
        settings.setVisibleFeatures(emptySet())
        settings.setFeatureVisible(AppFeature.BROWSER, false)
        assertEquals(setOf(AppFeature.BROWSER), settings.visibleFeatures.first())
        assertEquals(listOf(VaultTab.Browser), AppFeature.vaultTabs(emptySet()))
    }
}
