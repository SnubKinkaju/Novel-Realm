package com.novelrealm.mobile.core.data.source.novelfrance

import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.behaviour.isLocked
import com.novelrealm.mobile.core.data.source.catalogue.ChapterTextException
import com.novelrealm.mobile.core.data.source.catalogue.NoChaptersException
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.catalogue.getChapterListUpdates
import com.novelrealm.mobile.core.data.source.http.HttpException
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import java.time.Instant
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val NOVEL = SNovel(url = "/novel/tide", title = "Tide")
private val CHAPTER = SChapter(url = "/novel/tide/special", name = "Chapitre 900 - Bonus", chapterNumber = 900f)

private val FIRST_PAGE = """
    {"skip":0,"take":2,"total":3,"hasMore":true,"chapters":[
      {"slug":"special","title":"Bonus","chapterNumber":900,"createdAt":"2026-03-16T19:44:41.582Z"},
      {"slug":"chapter-1-5","title":"After","chapterNumber":1.5}
    ]}
""".trimIndent()

private val LAST_PAGE = """
    {"skip":2,"take":2,"total":4,"hasMore":false,"chapters":[
      {"slug":"chapter-1-5","title":"After","chapterNumber":1.5},
      {"slug":"chapter-0","title":"Before","chapterNumber":0}
    ]}
""".trimIndent()

private fun chapterOpening(first: String) = SiteStub {
    SiteAnswer(
        """{"title":"Breaking Waves","chapterNumber":1,"paragraphs":[""" +
            """{"content":"$first"},{"content":"At dawn."}]}""",
    )
}

class NovelFranceChaptersTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun pagesFollowTheReturnedLimitAndKeepTheFirstCopyOfEachChapterWhenTheListMoves() = runTest {
        val site = SiteStub { request ->
            when (request.url.queryParameter("skip")) {
                "0" -> SiteAnswer(FIRST_PAGE)
                "2" -> SiteAnswer(LAST_PAGE)
                else -> null
            }
        }

        val source = novelFranceSource(site, folder)

        val updates = source.getChapterListUpdates(NOVEL).toList()

        assertEquals(
            listOf("/api/chapters/tide?skip=0&take=100&order=desc", "/api/chapters/tide?skip=2&take=100&order=desc"),
            site.paths,
        )

        assertEquals(listOf(2, 3), updates.map { it.size })
        assertEquals(listOf(900f, 1.5f, 0f), updates.last().map { it.chapterNumber })
        assertEquals(
            CHAPTER.copy(dateUpload = Instant.parse("2026-03-16T19:44:41.582Z").toEpochMilli()),
            updates.first().first(),
        )

        assertEquals("/novel/tide/chapter-0", updates.last().last().url)
        assertEquals(updates.last(), source.getChapterList(NOVEL))
    }

    @Test
    fun aRepeatedOffsetFailsAfterTheFirstPageWithoutRequestingItForever() = runTest {
        val site = SiteStub { request ->
            if (request.url.queryParameter("skip") in listOf("0", "2")) SiteAnswer(FIRST_PAGE) else null
        }

        val updates = mutableListOf<List<SChapter>>()

        val failure = runCatching { novelFranceSource(site, folder).getChapterListUpdates(NOVEL).toList(updates) }

        assertTrue(failure.exceptionOrNull() is PageChangedException)
        assertEquals(listOf(900f, 1.5f), updates.single().map { it.chapterNumber })
        assertEquals(2, site.requests.size)
    }

    @Test
    fun aNovelWithoutChaptersFailsAsEmpty() = runTest {
        val site = SiteStub { SiteAnswer("""{"skip":0,"take":100,"hasMore":false,"chapters":[]}""") }

        val failure = runCatching { novelFranceSource(site, folder).getChapterList(NOVEL) }

        assertTrue(failure.exceptionOrNull() is NoChaptersException)
    }

    @Test
    fun onlyPremiumChaptersStillWaitingForReleaseFailWithoutARequestForTheText() = runTest {
        val page = """
            {"skip":0,"take":100,"hasMore":false,"chapters":[
              {"slug":"early","chapterNumber":3,"isPremium":true,"freeAt":"2999-01-01T00:00:00Z"},
              {"slug":"members","chapterNumber":2,"isPremium":true,"freeAt":null},
              {"slug":"now","chapterNumber":1,"isPremium":true,"freeAt":"2020-01-01T00:00:00Z"}
            ]}
        """.trimIndent()
        val site = SiteStub { SiteAnswer(page) }
        val source = novelFranceSource(site, folder)

        val chapters = source.getChapterList(NOVEL)
        val failure = runCatching { source.getChapterText(chapters.first()) }
        val locked = failure.exceptionOrNull() as? ChapterTextException.Locked

        assertEquals(listOf(true, true, false), chapters.map { it.isLocked })
        assertEquals("https://novelfrance.fr/novel/tide/early", locked?.url)
        assertEquals(1, site.requests.size)
    }

    @Test
    fun aChapterThatBecamePremiumSinceListingDoesNotGiveItsTeaserAsTheText() = runTest {
        val site = SiteStub { SiteAnswer("""{"isPremium":true,"paragraphs":[{"content":"Preview"}]}""") }

        val failure = runCatching { novelFranceSource(site, folder).getChapterText(CHAPTER) }

        assertTrue(failure.exceptionOrNull() is ChapterTextException.Locked)
    }

    @Test
    fun theReaderKeepsParagraphOrderBreaksAndStoryBracketsAndSkipsImagePlaceholders() = runTest {
        val body = """
            {"content":null,"isPremium":true,"freeAt":"2020-01-01T00:00:00Z","paragraphs":[
              {"index":0,"content":"<Skill Acquired>"},
              {"kind":"text","content":"<h3><em>Again</em></h3><blockquote><p>A &amp; B<br>here</p></blockquote>"},
              {"kind":"image","src":"/uploads/art.webp","content":"Illustration"},
              {"kind":"text","content":"<strong>Last</strong> <Item Found>"}
            ]}
        """.trimIndent()
        val site = SiteStub { SiteAnswer(body) }

        val text = novelFranceSource(site, folder).getChapterText(CHAPTER)

        assertEquals(listOf("/api/chapters/tide/special"), site.paths)
        assertEquals(listOf("<Skill Acquired>", "Again", "A & B", "here", "Last <Item Found>"), text.lines())
    }

    @Test
    fun theReaderRemovesOnlyTheOpeningCopyOfTheChapterTitle() = runTest {
        val body = """
            {"title":"Breaking Waves","chapterNumber":3269,"paragraphs":[
              {"content":"<strong>3269 Breaking Waves</strong>"},
              {"content":"Breaking Waves"},
              {"content":"At dawn."}
            ]}
        """.trimIndent()
        val site = SiteStub { SiteAnswer(body) }

        val text = novelFranceSource(site, folder).getChapterText(CHAPTER)

        assertEquals("Breaking Waves\nAt dawn.", text)
    }

    @Test
    fun aHeadingCanRepeatTheTitleAloneOrWithAChapterLabel() = runTest {
        val headings = listOf("Breaking Waves", "Chapitre 1 - Breaking Waves", "1: BREAKING  WAVES")

        headings.forEach { heading ->
            val site = chapterOpening(heading)

            assertEquals(heading, "At dawn.", novelFranceSource(site, folder).getChapterText(CHAPTER))
        }
    }

    @Test
    fun theReaderKeepsAQuoteAPartHeadingAndAnOpeningThatOnlyStartsLikeTheTitle() = runTest {
        val openings = listOf("« Breaking Waves »", "Part 1", "2 Breaking Waves", "Breaking Waves rose high.")

        openings.forEach { opening ->
            val site = chapterOpening(opening)

            assertEquals("$opening\nAt dawn.", novelFranceSource(site, folder).getChapterText(CHAPTER))
        }
    }

    @Test
    fun anIllustratedChapterWithoutWordsAndAMissingTextHaveDistinctFailures() = runTest {
        val image = SiteStub { SiteAnswer("""{"paragraphs":[{"kind":"image","content":"Illustration"}]}""") }
        val empty = SiteStub { SiteAnswer("""{"paragraphs":[{"kind":"text","content":"<p> </p>"}]}""") }

        val imagesOnly = runCatching { novelFranceSource(image, folder).getChapterText(CHAPTER) }
        val missing = runCatching { novelFranceSource(empty, folder).getChapterText(CHAPTER) }

        assertTrue(imagesOnly.exceptionOrNull() is ChapterTextException.ImagesOnly)
        assertTrue(missing.exceptionOrNull() is ChapterTextException.Missing)
    }

    @Test
    fun aRestrictedChapterIsLockedAndAServerFailureKeepsItsStatus() = runTest {
        val restricted = SiteStub { SiteAnswer("", 401) }
        val failed = SiteStub { SiteAnswer("", 500) }

        val locked = runCatching { novelFranceSource(restricted, folder).getChapterText(CHAPTER) }
        val error = runCatching { novelFranceSource(failed, folder).getChapterText(CHAPTER) }

        assertTrue(locked.exceptionOrNull() is ChapterTextException.Locked)
        assertEquals(500, (error.exceptionOrNull() as? HttpException)?.code)
    }
}
