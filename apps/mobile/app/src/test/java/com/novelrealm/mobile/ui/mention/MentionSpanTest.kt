package com.novelrealm.mobile.ui.mention

import com.novelrealm.mobile.data.remote.dto.discussion.MentionDto
import org.junit.Assert.assertEquals
import org.junit.Test

private const val JEAN_ID = 1L
private const val JEAN_PIERRE_ID = 2L

class MentionSpanTest {

    @Test
    fun findMentionSpansMarksEveryOccurrenceInReadingOrder() {
        val spans = findMentionSpans("@Ana salue @Ana", listOf(MentionDto(userId = JEAN_ID, handle = "Ana")))

        assertEquals(listOf(MentionSpan(0, 4, JEAN_ID), MentionSpan(11, 15, JEAN_ID)), spans)
    }

    @Test
    fun findMentionSpansGivesTheLongerHandleTheOverlappingText() {
        val mentions = listOf(
            MentionDto(userId = JEAN_ID, handle = "Jean"),
            MentionDto(userId = JEAN_PIERRE_ID, handle = "Jean-Pierre"),
        )

        val spans = findMentionSpans("@Jean-Pierre et @Jean", mentions)

        assertEquals(listOf(MentionSpan(0, 12, JEAN_PIERRE_ID), MentionSpan(16, 21, JEAN_ID)), spans)
    }

    @Test
    fun findMentionSpansSkipsBlankHandlesAndHandlesAbsentFromTheBody() {
        val mentions = listOf(
            MentionDto(userId = JEAN_ID, handle = " "),
            MentionDto(userId = JEAN_PIERRE_ID, handle = "Zoé"),
        )

        assertEquals(emptyList<MentionSpan>(), findMentionSpans("@ Jean", mentions))
    }

    @Test
    fun findMentionSpansMatchesHandlesLiterallyEvenWithRegexCharacters() {
        val spans = findMentionSpans("salut @a.b*", listOf(MentionDto(userId = JEAN_ID, handle = "a.b*")))

        assertEquals(listOf(MentionSpan(6, 11, JEAN_ID)), spans)
    }
}
