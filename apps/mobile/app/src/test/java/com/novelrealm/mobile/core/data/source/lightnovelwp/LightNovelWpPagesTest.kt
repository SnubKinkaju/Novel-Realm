package com.novelrealm.mobile.core.data.source.lightnovelwp

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.themeSettingsOf
import com.novelrealm.mobile.core.data.source.themedSite
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BASE_URL = "https://lnwp.test"

private fun pagesOf(overrides: String = "{}"): LightNovelWpPages {
    val settings = themeSettingsOf(themedSite("lightnovelwp", BASE_URL, overrides))

    return LightNovelWpPages(settings.decode(LightNovelWpSettings.serializer()), settings.vocabulary)
}

private fun page(name: String, url: String = "$BASE_URL/series/"): Document =
    Jsoup.parse(recorded("lightnovelwp/$name"), url)

class LightNovelWpPagesTest {

    @Test
    fun theArticlesOfAListingAreNovels() {
        val listing = pagesOf().listing(page("series.html"))

        assertEquals(listOf("/series/the-copper-orchard/", "/series/glass-river/"), listing.novels.map { it.url })
        assertEquals(listOf("The Copper Orchard", "Glass River"), listing.novels.map { it.title })
        assertEquals(
            listOf("orchard-152x228.jpg", "river-152x228.jpg").map { "$BASE_URL/wp-content/uploads/$it" },
            listing.novels.map { it.thumbnailUrl },
        )

        assertTrue(listing.hasNextPage)
    }

    @Test
    fun thePageOfANovelGivesItsDetails() {
        val path = "/series/the-copper-orchard/"

        val novel = pagesOf().details(page("novel.html", "$BASE_URL$path"), path)

        assertEquals("The Copper Orchard", novel.title)
        assertEquals("$BASE_URL/wp-content/uploads/orchard.jpg", novel.thumbnailUrl)
        assertEquals("Rowan Vale", novel.author)
        assertEquals("Mira Holt", novel.artist)
        assertEquals(SNovel.Status.ONGOING, novel.status)
        assertEquals(listOf("Fantasy", "Drama"), novel.genres)
        assertEquals(listOf("Orchard of Copper", "Copper Grove"), novel.altTitles)
        assertEquals(
            "An orchard of copper trees rings a town that forgot how it was planted.\n\n" +
                "The gardener's apprentice means to find out.",
            novel.description,
        )
    }

    @Test
    fun theLabelsOfASiteInItsLanguageAreRead() {
        val status = "<span><b>Statut :</b> Complété</span>"
        val info = """<div class="spe">$status<span><b>Auteur :</b> Inès Morel</span></div>"""
        val french = Jsoup.parse("""<div class="bigcontent"><h1 class="entry-title">Le Verger</h1>$info</div>""")

        val novel = pagesOf().details(french, "/series/le-verger/")

        assertEquals("Inès Morel", novel.author)
        assertEquals(SNovel.Status.COMPLETED, novel.status)
    }

    @Test
    fun aLineWithoutColonHoldsItsLabelInItsFirstChild() {
        val line = """<div class="serl"><span>Author</span><span class="serval">Rowan Vale</span></div>"""

        val page = Jsoup.parse("""<div class="bigcontent"><h1 class="entry-title">Orchard</h1>$line</div>""")

        val novel = pagesOf().details(page, "/series/o/")

        assertEquals("Rowan Vale", novel.author)
    }

    // Every post of the theme has an entry title: a chapter page has no series block around it.
    @Test
    fun aChapterPageIsNoNovelWhateverItsEntryTitle() {
        assertNull(pagesOf().titleOf(page("chapter.html")))
    }

    @Test(expected = PageChangedException::class)
    fun theDetailsOfAPageWithoutTitleAreAPageChanged() {
        pagesOf().details(Jsoup.parse("<p>Gone</p>"), "/series/gone/")
    }
}
