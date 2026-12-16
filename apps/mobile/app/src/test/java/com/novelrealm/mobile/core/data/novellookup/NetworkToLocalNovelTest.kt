package com.novelrealm.mobile.core.data.novellookup

import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.online.HttpSource
import com.novelrealm.mobile.core.data.sourcedb.SourceRepository
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.networkNovel
import com.novelrealm.mobile.core.database.novel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val ORIGINAL = "archiveofourown"
private const val VARIANT = "archiveofourown-fr"

private fun site(key: String, language: String) = SiteDefinition(schema = 1, revision = 1, minAppEngine = 1, key = key,
    name = "Archive", language = language, baseUrl = "https://archiveofourown.org", kotlin = "ArchiveOfOurOwn")

class NetworkToLocalNovelTest {

    private fun interactor(fixture: DatabaseFixture) =
        NetworkToLocalNovel(NovelRepository(fixture.handler), SourceRepository(fixture.handler))

    @Test
    fun aListedNovelLeavesTheDetailsOfALibraryNovelAsTheyAre() = runTest {
        val fixture = DatabaseFixture.open()
        val stored = fixture.novel()

        val listed = interactor(fixture)(networkNovel().copy(title = "Renamed by the site"))

        assertEquals(stored.id, listed.id)
        assertEquals("A River", NovelRepository(fixture.handler).getNovelById(stored.id).title)
    }

    @Test
    fun aListedNovelRefreshesTheDetailsOfANovelOutsideTheLibrary() = runTest {
        val fixture = DatabaseFixture.open()

        val browsed = fixture.novel(favorite = false)

        interactor(fixture)(networkNovel().copy(title = "Renamed by the site"))

        assertEquals("Renamed by the site", NovelRepository(fixture.handler).getNovelById(browsed.id).title)
    }

    @Test
    fun aNovelOfALanguageVariantIsStoredUnderItsFamily() = runTest {
        val fixture = DatabaseFixture.open()
        val catalog = ExtensionCatalog.EMPTY.copy(revision = 1,
            sites = listOf(site(ORIGINAL, "en"), site(VARIANT, "fr")), families = mapOf(VARIANT to ORIGINAL))

        SourceRepository(fixture.handler).storeCatalog(catalog)

        val fromVariant = interactor(fixture)(networkNovel(sourceId = HttpSource.generateId(VARIANT)))
        val fromOriginal = interactor(fixture)(networkNovel(sourceId = HttpSource.generateId(ORIGINAL)))

        assertEquals(HttpSource.generateId(ORIGINAL), fromVariant.source)
        assertEquals(fromVariant.id, fromOriginal.id)
    }
}
