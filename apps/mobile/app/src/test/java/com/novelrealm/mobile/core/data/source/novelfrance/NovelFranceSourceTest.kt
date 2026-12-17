package com.novelrealm.mobile.core.data.source.novelfrance

import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import java.io.File
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val HOST = "https://novelfrance.fr"

private val SITE = SiteDefinition(
    schema = 1,
    revision = 1,
    minAppEngine = 2,
    key = "novelfrance",
    name = "NovelFrance",
    language = "fr",
    baseUrl = HOST,
    kotlin = "NovelFrance",
)

private const val CARD = """{"slug":"tide","title":"Tide","coverImage":"/uploads/covers/tide.webp"}"""

private val DETAIL = """
    {"slug":"tide","title":"Tide","author":"A. North","coverImage":"https://novelfrance.fr/art.webp",
    "description":"At sea","status":"COMPLETED","alternativeTitles":"Wave / Tide / Waves / Wave",
    "genres":[{"name":"Fantasy","slug":"fantasy","id":"abc"}],"firstChapter":{"slug":"chapter-0"}}
""".trimIndent()

internal fun TestScope.novelFranceSource(site: SiteStub, folder: TemporaryFolder): NovelFranceSource =
    NovelFranceSource(SITE, site.client, FilterDataCache(File(folder.root, "novelfrance.json"), backgroundScope))

class NovelFranceSourceTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun theRankingUsesItsTotalAndResolvesTheCoverOnTheSite() = runTest {
        val site = SiteStub { SiteAnswer("""{"novels":[$CARD],"total":21}""") }
        val source = novelFranceSource(site, folder)

        val page = source.getPopularNovel(2)

        assertEquals(listOf("/api/rankings/all-time?skip=20&take=20"), site.paths)
        assertEquals("$HOST/novel/tide", source.getNovelUrl(page.novels.single()))
        assertEquals("$HOST/uploads/covers/tide.webp", page.novels.single().thumbnailUrl)
        assertFalse(page.hasNextPage)
    }

    @Test
    fun latestReleasesArePagedByNovel() = runTest {
        val site = SiteStub { SiteAnswer("""{"data":[$CARD],"limit":20,"offset":20,"hasMore":true}""") }

        val page = novelFranceSource(site, folder).getLatestUpdates(2)

        assertEquals(listOf("/api/chapters/latest-home?limit=20&offset=20"), site.paths)
        assertEquals("Tide", page.novels.single().title)
        assertTrue(page.hasNextPage)
    }

    @Test
    fun aShortSearchPageCanStillHaveAnotherPage() = runTest {
        val site = SiteStub { SiteAnswer("""{"novels":[$CARD],"total":60,"hasMore":true}""") }

        val page = novelFranceSource(site, folder).getSearchNovel(2, " A & B ", FilterList())

        assertEquals(listOf("/api/search?skip=24&take=24&q=A%20%26%20B"), site.paths)
        assertTrue(page.hasNextPage)
        assertFalse(page.novels.single().initialized)
    }

    @Test
    fun theDetailsIncludeDistinctAlternativeTitlesForMigration() = runTest {
        val site = SiteStub { SiteAnswer(DETAIL) }
        val novel = SNovel(url = "/novel/tide", title = "Tide")

        val result = novelFranceSource(site, folder).getNovelDetails(novel)

        assertEquals(listOf("/api/novels/tide"), site.paths)
        assertEquals(
            novel.copy(
                author = "A. North",
                description = "At sea",
                thumbnailUrl = "$HOST/art.webp",
                status = SNovel.Status.COMPLETED,
                genres = listOf("Fantasy"),
                altTitles = listOf("Wave", "Waves"),
                initialized = true,
            ),
            result,
        )
    }

    @Test
    fun aPastedChapterLinkAndTheNovelItselfFindTheSameNovel() = runTest {
        val site = SiteStub { SiteAnswer(DETAIL) }
        val source = novelFranceSource(site, folder)

        val novel = source.getSearchNovel(1, "$HOST/novel/tide/", FilterList())
        val chapter = source.getSearchNovel(1, "$HOST/novel/tide/chapter-0?from=home#top", FilterList())

        assertEquals(listOf("/api/novels/tide", "/api/novels/tide"), site.paths)
        assertEquals("/novel/tide", chapter.novels.single().url)
        assertEquals(novel, chapter)
        assertFalse(chapter.hasNextPage)
    }

    @Test
    fun anUnrelatedAddressDoesNotAskTheSiteForANovel() = runTest {
        val site = SiteStub { null }
        val source = novelFranceSource(site, folder)

        val foreign = source.getSearchNovel(1, "https://elsewhere.test/novel/tide", FilterList())
        val ranking = source.getSearchNovel(1, "$HOST/rankings/weekly", FilterList())

        assertTrue(foreign.novels.isEmpty())
        assertTrue(ranking.novels.isEmpty())
        assertTrue(site.paths.isEmpty())
    }
}
