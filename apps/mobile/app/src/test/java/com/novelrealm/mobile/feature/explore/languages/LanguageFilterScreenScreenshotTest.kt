package com.novelrealm.mobile.feature.explore.languages

import androidx.compose.ui.test.hasText
import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.extensions.ExtensionListRepository
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.sources.SourceListRepository
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val SITES = listOf(
    TestSite("brumes", "Brumes et Lanternes", "fr"),
    TestSite("lumiere", "Lumière Nocturne", "fr"),
    TestSite("tidewater", "Tidewater Tales"),
    TestSite("sakura", "Sakura Shosetsu", "ja"),
)

/** The languages of the Sources tab: a switch per language, and under an enabled one a box per source. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class LanguageFilterScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()
    @get:Rule val folder = TemporaryFolder()

    private val sites = UnconfinedTestDispatcher()

    @Test
    fun anEnabledLanguageListsItsSourcesAndAHiddenOneIsUnchecked() {
        val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "fr")
        val extensions = ExtensionsFixture(SITES, folder.root, sites)
        val registry = extensions.registry(preferences.addedExtensions, CoroutineScope(sites))

        runBlocking { extensions.index.load() }
        SITES.forEach { preferences.setExtensionAdded(it.key, added = true) }
        preferences.setSourceHidden(registry.getCatalogueSources().first { it.name == "Lumière Nocturne" }.id, true)

        val model = LanguageFilterViewModel(SourceListRepository(registry, preferences),
            ExtensionListRepository(extensions.index, preferences), SavedStateHandle(mapOf("sources" to true)))

        screenshots.provide(LanguageFilterViewModel::class.java, model)
        screenshots.capture("language-filter", { screenshots.compose.onAllNodes(hasText("Lumière Nocturne"))
            .fetchSemanticsNodes().isNotEmpty() }) {
            LanguageFilterScreen(LanguageFilterNavigation {})
        }
    }
}
