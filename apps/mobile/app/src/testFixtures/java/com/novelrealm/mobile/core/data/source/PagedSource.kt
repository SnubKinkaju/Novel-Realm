package com.novelrealm.mobile.core.data.source

import com.novelrealm.mobile.core.data.source.catalogue.Source
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.SNovelUpdate
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Chapters [numbers] as a site lists them, the newest first, each at `/chapter/<number>`. */
fun siteChapters(numbers: IntProgression): List<SChapter> =
    numbers.sortedDescending().map { SChapter("/chapter/$it", "Chapter $it", it.toFloat()) }

/**
 * A site that lists a novel's chapters in [pages], one after the other, each [pageMillis] after the one before; it
 * fails before the page of index [failAt], and calls [beforePage] with the index of each page it is about to give.
 */
class PagedSource(private val pages: List<List<SChapter>>) : Source {
    var pageMillis = 0L
    var failAt: Int? = null
    var beforePage: suspend (Int) -> Unit = {}

    override val id: Long = 7
    override val name: String = "Paged"
    override val lang: String = "en"
    override val supportsLatest: Boolean = false

    override suspend fun getPopularNovel(page: Int): NovelsPage = NovelsPage(emptyList(), hasNextPage = false)

    override suspend fun getLatestUpdates(page: Int): NovelsPage = NovelsPage(emptyList(), hasNextPage = false)

    override suspend fun getSearchNovel(page: Int, query: String, filters: FilterList): NovelsPage =
        NovelsPage(emptyList(), hasNextPage = false)

    override suspend fun getNovelUpdate(novel: SNovel, chapters: List<SChapter>, fetchDetails: Boolean,
        fetchChapters: Boolean): SNovelUpdate = SNovelUpdate(novel, pages.flatten())

    override fun getChapterPages(novel: SNovel): Flow<List<SChapter>> = flow {
        pages.forEachIndexed { index, page ->
            delay(pageMillis)

            if (index == failAt) throw IOException("The site failed before page $index")

            beforePage(index)
            emit(page)
        }
    }

    override suspend fun getChapterText(chapter: SChapter): String = ""
}
