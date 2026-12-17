package com.novelrealm.mobile.core.data.source.novelfrance

import com.novelrealm.mobile.core.data.source.behaviour.markedLocked
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.http.get
import com.novelrealm.mobile.core.data.source.http.parseAs
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.theme.tryParseInstant
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.supervisorScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val PAGE_SIZE = 100
internal const val CHAPTERS = "chapters"
internal const val FREE_AT = "freeAt"

/** A page of the chapter list, newest first. A release can move the last chapter of a page onto the next. */
@Serializable
private data class ChapterPage(
    val chapters: List<ChapterEntry>,
    val total: Int = 0,
    val skip: Int,
    val take: Int,
    val hasMore: Boolean,
)

@Serializable
private data class ChapterEntry(
    val slug: String,
    val chapterNumber: Float,
    val title: String = "",
    val createdAt: String? = null,
    val isPremium: Boolean = false,
    val freeAt: String? = null,
)

/** Show page one immediately. Request at most one second of pages ahead and deliver them in chapter order. */
internal fun NovelFranceSource.chapterPages(slug: String): Flow<List<SChapter>> = flow {
    var last = chapterPage(slug, 0)

    emit(last.chapters.map { it.toSChapter(slug) })

    while (last.hasMore) {
        val first = last.skip + last.take
        val offsets = (0 until PERMITS_PER_SECOND).map { first + it * last.take }
            .takeWhile { it == first || it < last.total }

        supervisorScope {
            val pages = offsets.map { offset ->
                async(start = CoroutineStart.UNDISPATCHED) { chapterPage(slug, offset) }
            }

            for (page in pages) {
                last = page.await()
                emit(last.chapters.map { it.toSChapter(slug) })

                if (!last.hasMore) break
            }
        }
    }
}

private suspend fun NovelFranceSource.chapterPage(slug: String, offset: Int): ChapterPage {
    val url = api(CHAPTERS, slug).newBuilder()
        .addQueryParameter("skip", offset.toString())
        .addQueryParameter("take", PAGE_SIZE.toString())
        .addQueryParameter("order", "desc")
        .build()
    val page = client.get(url, headers).parseAs<ChapterPage>(novelFranceJson)
    val stalled = page.hasMore && (page.take <= 0 || page.chapters.isEmpty())

    if (page.skip != offset || stalled) throw PageChangedException(url.toString(), "chapter pagination")

    return page
}

private fun ChapterEntry.displayName(): String {
    val number = chapterNumber.toString().removeSuffix(".0")

    return when {
        title.isBlank() -> "Chapitre $number"
        title.hasChapterNumber(chapterNumber) -> title
        else -> "Chapitre $number - $title"
    }
}

private fun ChapterEntry.toSChapter(novelSlug: String): SChapter {
    val chapter = SChapter(
        url = "$NOVEL_PATH$novelSlug/$slug",
        name = displayName(),
        chapterNumber = chapterNumber,
        dateUpload = tryParseInstant(createdAt),
    )

    if (!isPremium || released(freeAt)) return chapter

    val locked = chapter.markedLocked()

    return if (freeAt == null) locked else locked.copy(
        memo = JsonObject(locked.memo + (FREE_AT to JsonPrimitive(freeAt))),
    )
}

// The site opens a premium chapter once its free date passes, even before the next refresh of the list.
internal fun released(freeAt: String?): Boolean {
    val instant = tryParseInstant(freeAt)

    return instant != 0L && instant <= System.currentTimeMillis()
}
