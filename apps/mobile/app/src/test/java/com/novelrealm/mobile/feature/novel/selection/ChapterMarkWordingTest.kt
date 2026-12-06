package com.novelrealm.mobile.feature.novel.selection

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterMarkWordingTest {

    @Test
    fun theUpToLabelSaysTheChapterIsIncluded() {
        assertEquals("Marquer lus jusqu'au chapitre 12 inclus", markReadUpToLabel(12))
    }

    @Test
    fun aBookmarkFailureIdentifiesTheChapterToRetry() {
        assertEquals("Le signet du chapitre 7 n'a pas pu être enregistré. Réessayez.", bookmarkFailure(listOf(7)))
    }

    @Test
    fun aFailureNamesTheChapterWhenItIsAlone() {
        assertEquals("Le chapitre 7 n'a pas pu être marqué non lu. Réessayez.", readFailure(listOf(7), read = false))
        assertEquals("2 chapitres n'ont pas pu être marqués lus. Réessayez.", readFailure(listOf(7, 8), read = true))
    }

    @Test
    fun aFailedBookmarkSelectionNamesTheNumberOfChapters() {
        assertEquals("3 signets n'ont pas pu être enregistrés. Réessayez.", bookmarkFailure(listOf(5, 7, 9)))
    }
}
