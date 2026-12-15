package com.novelrealm.mobile.core.data.source.browse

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

private val SITES = listOf(TestSite("alpha", "Alpha"))

class SourceBrowseRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "en")

    private fun TestScope.repository(extensions: ExtensionsFixture): SourceBrowseRepository {
        val registry = extensions.registry(preferences.addedExtensions, backgroundScope)

        return SourceBrowseRepository(registry, extensions.index, preferences, StandardTestDispatcher(testScheduler))
    }

    /** The id of the source of alpha, read from an index of its own: an id depends on the site only. */
    private suspend fun TestScope.alphaId(): Long {
        val extensions = ExtensionsFixture(SITES, folder.newFolder("probe"), StandardTestDispatcher(testScheduler))
        val registry = extensions.registry(preferences.addedExtensions, backgroundScope)

        extensions.index.load()
        runCurrent()

        return registry.sources.value.keys.single()
    }

    @Test
    fun aSourceReopenedBeforeTheIndexIsReadWaitsForIt() = runTest {
        preferences.setExtensionAdded("alpha", added = true)

        val id = alphaId()
        val extensions = ExtensionsFixture(SITES, folder.newFolder("app"), StandardTestDispatcher(testScheduler))
        val repository = repository(extensions)

        val source = checkNotNull(repository.source(id))

        assertEquals("Alpha", source.name)
        assertEquals("https://alpha.example.org", repository.homeUrl(source))
    }

    @Test
    fun aSourceNoAddedExtensionGivesIsMissingAndTheOneUsedLastIsKept() = runTest {
        val extensions = ExtensionsFixture(SITES, folder.root, StandardTestDispatcher(testScheduler))
        val repository = repository(extensions)

        repository.markUsed(7L)

        assertNull(repository.source(7L))
        assertEquals(7L, preferences.lastUsedSource.value)
    }
}
