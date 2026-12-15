package com.novelrealm.mobile.core.data.source.novel

import org.junit.Assert.assertEquals
import org.junit.Test

/** How far a number recognized may be from the one expected, the error of a double. */
private const val PRECISION = 1e-9

private fun numberOf(name: String, novelTitle: String = ""): Double =
    ChapterRecognition.parseChapterNumber(novelTitle, name)

class ChapterRecognitionTest {

    @Test
    fun theNumberAfterChIsTheChapterOnceTheVolumeIsOut() {
        assertEquals(4.0, numberOf("Mokushiroku Alice Vol.1 Ch. 4: Misrepresentation", "Mokushiroku Alice"), PRECISION)
        assertEquals(15.0, numberOf("Vol. 2 Ch. 15"), PRECISION)
        assertEquals(20.0, numberOf("The Gamer S3 - Chapter 20"), PRECISION)
    }

    @Test
    fun theTitleOfTheNovelIsNoNumberOfItsChapters() {
        assertEquals(12.0, numberOf("86 Eighty-Six Chapter 12", "86 Eighty-Six"), PRECISION)
        assertEquals(567.0, numberOf("Bleach 567 Down With Snowwhite", "Bleach"), PRECISION)
    }

    @Test
    fun aPartOrALetterIsASubChapter() {
        assertEquals(12.3, numberOf("Chapter 12 Part 3"), PRECISION)
        assertEquals(4.1, numberOf("Ch.4.a: The Start"), PRECISION)
        assertEquals(1.5, numberOf("Chapter 1.5 Part II"), PRECISION)
    }

    @Test
    fun theExtrasComeAfterTheirChapter() {
        assertEquals(4.99, numberOf("Ch.4.extra: Bonus"), PRECISION)
        assertEquals(12.97, numberOf("Chapter 12 special"), PRECISION)
    }

    @Test
    fun aNameWithoutNumberHasNoneAndANumberGivenIsKept() {
        assertEquals(-1.0, numberOf("Prologue: The Beginning"), PRECISION)
        assertEquals(7.0, ChapterRecognition.parseChapterNumber("", "Chapter 3", chapterNumber = 7.0), PRECISION)
    }
}
