package com.novelrealm.mobile.core.data.source.novelfrance

import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val HEADINGS = listOf(
    """{"slug":"fifth","chapterNumber":5,"title":"Chapitre 5"}""",
    """{"slug":"fourth","chapterNumber":4,"title":"4 - The sea"}""",
    """{"slug":"third","chapterNumber":3,"title":"Lights"}""",
    """{"slug":"second","chapterNumber":1.5,"title":"The boat"}""",
    """{"slug":"first","chapterNumber":0,"title":""}""",
)

private fun pageAt(skip: Int) = SiteAnswer(
    """{"chapters":[${HEADINGS[skip]}],"skip":$skip,"take":1,"total":5,"hasMore":${skip < HEADINGS.lastIndex}}""",
)

class NovelFranceChaptersPaginationTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val novel = SNovel(url = "/novel/tide", title = "Tide")

    @Test
    fun aReaderLeavingAfterTheFirstPageDoesNotStartLaterRequests() = runTest {
        val site = SiteStub { pageAt(0) }

        val first = novelFranceSource(site, folder).getChapterPages(novel).first()

        assertEquals("Chapitre 5", first.single().name)
        assertEquals(1, site.requests.size)
    }

    @Test
    fun aNumberInTheTitleOnlyCountsWhenItMatchesTheChapterNumber() = runTest {
        val page = """
            {"skip":0,"take":100,"hasMore":false,"chapters":[
              {"slug":"seventh","chapterNumber":7,"title":"100 ans de solitude"},
              {"slug":"sixth","chapterNumber":6,"title":"6 - 100 ans de solitude"},
              {"slug":"extra","chapterNumber":5.5,"title":"5,5 - Sunset"}
            ]}
        """.trimIndent()
        val site = SiteStub { SiteAnswer(page) }

        val chapters = novelFranceSource(site, folder).getChapterList(novel)

        assertEquals(
            listOf("Chapitre 7 - 100 ans de solitude", "6 - 100 ans de solitude", "5,5 - Sunset"),
            chapters.map { it.name },
        )
    }

    @Test
    fun theListKeepsPageOrderAndAddsOnlyMissingNumbersAcrossBatches() = runTest {
        val site = SiteStub { request -> request.url.queryParameter("skip")?.toInt()?.let(::pageAt) }

        val chapters = novelFranceSource(site, folder).getChapterList(novel)

        assertEquals(
            listOf("Chapitre 5", "4 - The sea", "Chapitre 3 - Lights", "Chapitre 1.5 - The boat", "Chapitre 0"),
            chapters.map { it.name },
        )

        assertEquals(5, site.requests.size)
    }
}
