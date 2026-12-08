package com.novelrealm.mobile.core.data.cardprint.drafting

import com.novelrealm.mobile.core.data.cardprint.composition.wordRanges
import com.novelrealm.mobile.core.data.quotecard.CardRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val TEXT = "La mer monte vite sur la jetée du port"

class CardMarksTest {
    @Test
    fun aWordNextToAMarkedRunJoinsIt() {
        val first = toggleMark(emptyList(), CardRange(3, 6), TEXT).orEmpty()

        assertEquals(listOf(CardRange(3, 12)), toggleMark(first, CardRange(7, 12), TEXT))
    }

    @Test
    fun aMarkedWordIsUnmarkedAndItsRunSplit() {
        val run = listOf(CardRange(3, 17))

        assertEquals(listOf(CardRange(3, 6), CardRange(13, 17)), toggleMark(run, CardRange(7, 12), TEXT))
    }

    @Test
    fun aFourthRunIsRefused() {
        val runs = listOf(CardRange(0, 2), CardRange(7, 12), CardRange(18, 21))

        assertNull(toggleMark(runs, CardRange(25, 30), TEXT))
    }

    @Test
    fun theMarksOutsideTheKeptRangeAreCutAtItsEdges() {
        val marks = listOf(CardRange(0, 6), CardRange(25, 30))

        assertEquals(listOf(CardRange(3, 6)), clipMarks(marks, CardRange(3, 17)))
    }

    @Test
    fun aHandleSnapsToTheWordsAndNeverCrossesTheOther() {
        val words = wordRanges(TEXT)
        val kept = CardRange(0, TEXT.length)

        assertEquals(CardRange(7, TEXT.length), movedTrim(words, kept, start = true, offset = 9))
        assertEquals(CardRange(7, 12), movedTrim(words, CardRange(7, 17), start = false, offset = 2))
    }
}
