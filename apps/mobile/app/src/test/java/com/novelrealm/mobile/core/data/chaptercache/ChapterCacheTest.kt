package com.novelrealm.mobile.core.data.chaptercache

import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.chaptertext.chapterText
import com.novelrealm.mobile.core.data.sitetext.chikariFirstChapter
import com.novelrealm.mobile.core.data.source.novel.SChapter
import java.io.File
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val NOVEL = 3L
private const val EDITION = 9L
private const val CHAPTER = 12L

class ChapterCacheTest {

    @get:Rule
    val folder = TemporaryFolder()

    private var time = 1_000_000_000L

    private val folders get() = CacheFolders(File(folder.root, "cache"), File(folder.root, "no-backup"))

    private fun TestScope.cache(): ChapterCache {
        val dispatcher = StandardTestDispatcher(testScheduler)

        return ChapterCache(folders, backgroundScope, dispatcher, CacheClock({ time }, Duration.ZERO))
    }

    @Test
    fun aTextReadsAgainByteForByteUnderItsChapter() = runTest {
        val listed = chapterResponse(CHAPTER, NOVEL, 2, "La vigie").copy(editionId = EDITION, address = "/n/2")
        val text = chapterText(listed, chikariFirstChapter())

        cache().putText(text)

        assertEquals(text, cache().getText(CHAPTER))
        assertNull(cache().getText(EDITION))
    }

    @Test
    fun aTextWithoutAnEditionIsFoundByItsChapterAlone() = runTest {
        val text = chapterText(chapterResponse(CHAPTER, NOVEL, 2), "Texte").copy(editionId = null)

        cache().putText(text)

        assertEquals("Texte", cache().getText(CHAPTER)?.content)
    }

    @Test
    fun aTextKeptInTheBackgroundIsWrittenOnceTheCallerHasMovedOn() = runTest {
        val cache = cache()

        cache.keepText(chapterText(chapterResponse(CHAPTER, NOVEL, 2), "Texte"))

        assertEquals(0, File(folders.entries, "texts").listFiles().orEmpty().size)

        runCurrent()

        assertEquals("Texte", cache.getText(CHAPTER)?.content)
    }

    @Test
    fun aTextIsForgottenADayAfterItWasRead() = runTest {
        val cache = cache()

        cache.putText(chapterText(chapterResponse(CHAPTER, NOVEL, 2), "Texte"))
        time += 1.days.inWholeMilliseconds

        assertNull(cache.getText(CHAPTER))
    }

    @Test
    fun aChapterListReadsAgainWithTheMemosOfItsSite() = runTest {
        val memo = buildJsonObject { put("volume", JsonPrimitive(2)) }
        val chapters = listOf(SChapter("/n/1", "Un", 1f), SChapter("/n/2.5", "Deux et demi", 2.5f, memo = memo))

        cache().putChapterList(EDITION, chapters)

        assertEquals(chapters, cache().getChapterList(EDITION))
        assertNull(cache().getChapterList(NOVEL))
    }

    @Test
    fun anEntryItCannotReadIsDroppedAndReadsAsAbsent() = runTest {
        val cache = cache()

        cache.putChapterList(EDITION, listOf(SChapter("/n/1", "Un", 1f)))
        File(folders.entries, "chapters").listFiles().orEmpty().forEach { it.writeText("{ cut") }

        assertNull(cache.getChapterList(EDITION))
        assertEquals(0, File(folders.entries, "chapters").listFiles().orEmpty().size)
    }

    @Test
    fun theIndexesStayOutsideTheFolderTheSystemClears() = runTest {
        cache().putText(chapterText(chapterResponse(CHAPTER, NOVEL, 2), "Texte"))

        folders.entries.deleteRecursively()

        assertNull(cache().getText(CHAPTER))
        assertEquals(listOf("texts.index"), folders.indexes.list().orEmpty().toList())
    }
}
