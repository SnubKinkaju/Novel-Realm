package com.novelrealm.mobile.core.ui.mentionpicker

import com.novelrealm.mobile.core.data.discussion.mentionSuggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MentionMatchTest {

    @Test
    fun aLetterFoldsToItselfWithoutAccentNorCaseOneForOne() {
        assertEquals("elodie", fold("Élodie"))
        assertEquals("francois", fold("FRANÇOIS"))
        assertEquals("łukasz", fold("Łukasz"))
        assertEquals("Ǆ".length, fold("Ǆ").length)
    }

    @Test
    fun theStartOfThePseudoWinsThenTheStartOfAWordThenAnyPlace() {
        assertEquals(PseudoMatch(0, 3, MatchBand.PREFIX), matchPseudo("Alice", "ali"))
        assertEquals(PseudoMatch(5, 8, MatchBand.WORD_START), matchPseudo("jean-alix", "ali"))
        assertEquals(PseudoMatch(2, 5, MatchBand.WORD_START), matchPseudo("QaVoisin", "voi"))
        assertEquals(PseudoMatch(1, 4, MatchBand.CONTAINS), matchPseudo("Zalicia", "ali"))
    }

    @Test
    fun theMatchIgnoresCaseAndAccentsOnBothSides() {
        assertEquals(PseudoMatch(0, 3, MatchBand.PREFIX), matchPseudo("Élodie", "elo"))
        assertEquals(PseudoMatch(0, 3, MatchBand.PREFIX), matchPseudo("Elodie", "ÉLO"))
    }

    @Test
    fun anEmptyQueryOrAnAbsentOneMatchesNothing() {
        assertNull(matchPseudo("Alice", ""))
        assertNull(matchPseudo("Alice", "bob"))
    }

    @Test
    fun narrowingKeepsWhatStillMatchesBestBandFirstInTheOrderReceived() {
        val zalicia = mentionSuggestion(1, "Zalicia")
        val alba = mentionSuggestion(2, "Alba")
        val bob = mentionSuggestion(3, "Bob")
        val alice = mentionSuggestion(4, "Alice")

        assertEquals(listOf(alba, alice, zalicia), narrowSuggestions(listOf(zalicia, alba, bob, alice), "al"))
        assertEquals(listOf(zalicia, bob), narrowSuggestions(listOf(zalicia, bob), ""))
    }
}
