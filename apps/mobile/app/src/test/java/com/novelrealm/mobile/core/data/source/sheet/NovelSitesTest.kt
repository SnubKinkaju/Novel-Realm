package com.novelrealm.mobile.core.data.source.sheet

import com.novelrealm.client.model.EditionResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val SITES = listOf(TestSite("alpha", "Alpha"), TestSite("zeta", "Zeta"))

private fun novelOn(source: String) = novelDetailResponse(1, "Dune").copy(editions = listOf(EditionResponse(
    address = "/novels/dune", chapterCount = 2, id = 5, language = "en", lastCheckedAt = null, novelId = 1,
    source = source)))

class NovelSitesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "en")

    private suspend fun TestScope.sites(): NovelSites {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val extensions = ExtensionsFixture(SITES, folder.root, dispatcher)
        val registry = extensions.registry(preferences.addedExtensions, backgroundScope)

        preferences.setExtensionAdded("alpha", added = true)
        extensions.index.load()
        runCurrent()

        return NovelSites(registry, extensions.index, preferences, dispatcher)
    }

    @Test
    fun theSiteOfAnAddedExtensionGivesItsSourceAndThePageOfTheNovel() = runTest {
        val site = sites().of(novelOn("alpha"))

        assertEquals("Alpha", site?.name)
        assertEquals(true, site?.installed)
        assertEquals("https://alpha.example.org/novels/dune", site?.webUrl)
        assertEquals("https://alpha.example.org/", site?.coverHeaders?.get("Referer"))
    }

    @Test
    fun aSiteTheMemberNeverAddedIsNamedAsNotInstalledWithoutSourceNorWebView() = runTest {
        val site = sites().of(novelOn("zeta"))

        assertEquals(NovelSite(sourceId = null, name = "Zeta", installed = false, webUrl = null), site)
    }

    @Test
    fun aSiteTheIndexNoLongerListsIsNamedByItsKeyAndANovelWithoutEditionHasNone() = runTest {
        val sites = sites()

        assertEquals(NovelSite(null, "gone", installed = false, webUrl = null), sites.of(novelOn("gone")))
        assertNull(sites.of(novelDetailResponse(2)))
    }

    @Test
    fun aSiteThatLeftTheIndexAfterTheMemberAddedItKeepsItsLastNameWithoutSource() = runTest {
        val sites = sites()

        preferences.setExtensionAdded("gone", added = true)
        preferences.rememberExtension("gone", "Gone Site", "en")

        assertEquals(NovelSite(null, "Gone Site", installed = false, webUrl = null), sites.of(novelOn("gone")))
    }
}
