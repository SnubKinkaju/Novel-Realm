package com.novelrealm.mobile.core.data.source.madara

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.themeSettingsOf
import com.novelrealm.mobile.core.data.source.themedSite
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BASE_URL = "https://madara.test"
private const val NOVEL_URL = "$BASE_URL/manga/the-lantern-keeper/"

private fun pagesOf(overrides: String = "{}"): MadaraPages {
    val settings = themeSettingsOf(themedSite("madara", BASE_URL, overrides))

    return MadaraPages(settings.decode(MadaraSettings.serializer()), settings.vocabulary)
}

private fun page(name: String, url: String = BASE_URL): Document = Jsoup.parse(recorded("madara/$name"), url)

class MadaraPagesTest {

    @Test
    fun theCardsOfTheArchiveAreNovelsKeptAtTheirPath() {
        val novels = pagesOf().archive(page("load-more.html"))

        assertEquals(listOf("/manga/the-lantern-keeper/", "/manga/salt-and-cinders/"), novels.map { it.url })
        assertEquals(listOf("The Lantern Keeper", "Salt and Cinders"), novels.map { it.title })
        assertEquals(
            listOf(
                "$BASE_URL/wp-content/uploads/2024/01/lantern-110x150.jpg",
                "$BASE_URL/wp-content/uploads/2024/02/salt-175x238.jpg",
            ),
            novels.map { it.thumbnailUrl },
        )

        assertEquals(listOf("101", "102"), novels.map { it.postId })
    }

    @Test
    fun theThumbnailTransformsOfTheSiteApplyToTheCovers() {
        val pages = pagesOf("""{"details": {"thumbnailTransforms": ["stripWordPressSize"]}}""")

        val novel = pages.archive(page("load-more.html")).first()

        assertEquals("$BASE_URL/wp-content/uploads/2024/01/lantern.jpg", novel.thumbnailUrl)
    }

    @Test
    fun theCardsOfTheSearchPageAreRead() {
        val novels = pagesOf().searchCards(page("search.html"))

        assertEquals(listOf("The Lantern Keeper"), novels.map { it.title })
        assertEquals("$BASE_URL/wp-content/uploads/lantern-193x278.jpg", novels.single().thumbnailUrl)
    }

    @Test
    fun theLinkToOlderPostsMeansANextPage() {
        assertTrue(pagesOf().hasNextPage(page("archive.html")))
        assertFalse(pagesOf().hasNextPage(page("load-more.html")))
    }

    @Test
    fun thePageOfANovelGivesItsDetails() {
        val first = "A keeper tends the lanterns of a harbour that no ship has seen in years."
        val novel = pagesOf().details(page("novel.html", NOVEL_URL))

        assertEquals("/manga/the-lantern-keeper/", novel.url)
        assertEquals("The Lantern Keeper", novel.title)
        assertEquals("$BASE_URL/wp-content/uploads/2024/01/lantern-193x278.jpg", novel.thumbnailUrl)
        assertEquals("Ada Quill", novel.author)
        assertNull(novel.artist)
        assertEquals(SNovel.Status.ONGOING, novel.status)
        assertEquals("$first\n\nOne night a lantern lights itself.", novel.description)
        assertEquals(listOf("Fantasy", "Mystery", "Slow burn", "Web Novel"), novel.genres)
        assertEquals(listOf("Keeper of Lanterns", "The Lamp Warden", "Lantern Keeper"), novel.altTitles)
        assertEquals("101", novel.postId)
        assertTrue(novel.initialized)
    }

    @Test
    fun theUrlKeptByTheAppStaysAsGiven() {
        val novel = pagesOf().details(page("novel.html", NOVEL_URL), "/manga/old-path/")

        assertEquals("/manga/old-path/", novel.url)
    }

    @Test
    fun aPageWithoutNovelTitleIsNoNovel() {
        val chapter = page("chapter.html", "${NOVEL_URL}chapter-1/")

        assertNull(pagesOf().titleOf(chapter))
    }

    @Test(expected = PageChangedException::class)
    fun theDetailsOfAPageWithoutTitleAreAPageChanged() {
        pagesOf().details(page("chapter.html", "${NOVEL_URL}chapter-1/"))
    }
}
