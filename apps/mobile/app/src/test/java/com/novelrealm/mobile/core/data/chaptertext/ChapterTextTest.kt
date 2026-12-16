package com.novelrealm.mobile.core.data.chaptertext

import com.novelrealm.mobile.core.database.networkChapter
import org.junit.Assert.assertEquals
import org.junit.Test

private const val NOVEL = 3L
private const val CHAPTER = 12L

class ChapterTextTest {

    @Test
    fun aTextKeepsTheLocalIdNumberAndNameOfItsChapter() {
        val chapter = networkChapter(NOVEL, 2).copy(id = CHAPTER, name = "La vigie", chapterNumber = 2.5)

        assertEquals(ChapterText(CHAPTER, NOVEL, 2.5, "La vigie", "Texte"), chapter.withText("Texte"))
    }
}
