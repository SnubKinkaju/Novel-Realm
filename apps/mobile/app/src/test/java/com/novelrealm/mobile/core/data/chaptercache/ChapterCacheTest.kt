package com.novelrealm.mobile.core.data.chaptercache

import java.io.File
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val CHAPTER = CachedChapter("royalroad", "/fiction/1/chapter/2")

// Quotes, accents, an emoji and line breaks, which the encoding of the cache must keep as they are.
private val CONTENT = """
    « Vigie ! » cria-t-elle.

    "Déjà ?" 🌊
    — Oui.
""".trimIndent()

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
        cache().putText(CHAPTER, CONTENT)

        assertEquals(CONTENT, cache().getText(CHAPTER))
        assertNull(cache().getText(CHAPTER.copy(url = "/fiction/1/chapter/3")))
    }

    @Test
    fun aTextIsSharedByTheLanguagesOfAFamilyButNotByAnotherSite() = runTest {
        cache().putText(CHAPTER, "Texte")

        assertEquals("Texte", cache().getText(CachedChapter("royalroad", CHAPTER.url)))
        assertNull(cache().getText(CachedChapter("scribblehub", CHAPTER.url)))
    }

    @Test
    fun aTextKeptInTheBackgroundIsWrittenOnceTheCallerHasMovedOn() = runTest {
        val cache = cache()

        cache.keepText(CHAPTER, "Texte")

        assertEquals(0, File(folders.entries, "texts").listFiles().orEmpty().size)

        runCurrent()

        assertEquals("Texte", cache.getText(CHAPTER))
    }

    @Test
    fun aTextIsForgottenADayAfterItWasRead() = runTest {
        val cache = cache()

        cache.putText(CHAPTER, "Texte")
        time += 1.days.inWholeMilliseconds

        assertNull(cache.getText(CHAPTER))
    }

    @Test
    fun aTextItCannotReadIsDroppedAndReadsAsAbsent() = runTest {
        val cache = cache()

        cache.putText(CHAPTER, "Texte")
        File(folders.entries, "texts").listFiles().orEmpty().forEach { it.writeText("{ cut") }

        assertNull(cache.getText(CHAPTER))
        assertEquals(0, File(folders.entries, "texts").listFiles().orEmpty().size)
    }

    @Test
    fun theIndexesStayOutsideTheFolderTheSystemClears() = runTest {
        cache().putText(CHAPTER, "Texte")

        folders.entries.deleteRecursively()

        assertNull(cache().getText(CHAPTER))
        assertEquals(listOf("texts.index"), folders.indexes.list().orEmpty().toList())
    }
}
