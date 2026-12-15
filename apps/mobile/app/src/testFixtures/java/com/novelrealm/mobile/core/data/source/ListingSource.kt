package com.novelrealm.mobile.core.data.source

import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.SNovelUpdate
import kotlinx.coroutines.delay

/** The calls of [ListingSource]s at once: the most of them, overall and per source, and the novels asked in order. */
class SourceCalls {
    private val running = mutableMapOf<String, Int>()
    val asked = mutableListOf<String>()
    var mostAtOnce = 0
        private set
    var mostPerSource = 0
        private set

    fun enter(source: String, url: String) {
        asked += url
        running[source] = (running[source] ?: 0) + 1
        mostAtOnce = maxOf(mostAtOnce, running.values.sum())
        mostPerSource = maxOf(mostPerSource, running.getValue(source))
    }

    fun leave(source: String) {
        running[source] = running.getValue(source) - 1
    }
}

/**
 * A source that lists [chapters] for every novel after [millis] of reading, or throws what [failure] gives for the
 * address of a novel; [calls] hears each read.
 */
class ListingSource(override val name: String, private val chapters: List<SChapter>, private val calls: SourceCalls,
    private val millis: Long = 0) : CatalogueSource {
    var failure: (String) -> Exception? = { null }

    override val id: Long = name.hashCode().toLong()
    override val lang: String = "fr"
    override val supportsLatest: Boolean = false

    override suspend fun getPopularNovel(page: Int): NovelsPage = NovelsPage(emptyList(), hasNextPage = false)

    override suspend fun getLatestUpdates(page: Int): NovelsPage = NovelsPage(emptyList(), hasNextPage = false)

    override suspend fun getSearchNovel(page: Int, query: String, filters: FilterList): NovelsPage =
        NovelsPage(emptyList(), hasNextPage = false)

    override suspend fun getNovelUpdate(novel: SNovel, chapters: List<SChapter>, fetchDetails: Boolean,
        fetchChapters: Boolean): SNovelUpdate {
        calls.enter(name, novel.url)

        try {
            delay(millis)
            failure(novel.url)?.let { throw it }
        } finally {
            calls.leave(name)
        }

        return SNovelUpdate(novel.copy(description = "Read on $name"), this.chapters)
    }

    override suspend fun getChapterText(chapter: SChapter): String = ""
}
