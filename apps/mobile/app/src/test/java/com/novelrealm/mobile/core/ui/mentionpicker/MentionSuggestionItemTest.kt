package com.novelrealm.mobile.core.ui.mentionpicker

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.novelrealm.client.model.ConversationRole
import com.novelrealm.mobile.core.data.discussion.mentionSuggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MentionSuggestionItemTest {

    @Test
    fun eachRoleIsSaidUnderThePseudoAndAnUnknownOneSaysNothing() {
        assertEquals("Auteur du commentaire", roleLabel(ConversationRole.REPLIED_AUTHOR))
        assertEquals("Dans la discussion", roleLabel(ConversationRole.THREAD_PARTICIPANT))
        assertEquals("A commenté ce passage", roleLabel(ConversationRole.PASSAGE_COMMENTER))
        assertEquals("A commenté ce chapitre", roleLabel(ConversationRole.CHAPTER_COMMENTER))
        assertNull(roleLabel(ConversationRole.UNKNOWN_DEFAULT_OPEN_API))
        assertNull(roleLabel(null))
    }

    @Test
    fun talkBackHearsHowManyReadersTheListOffers() {
        val one = listOf(mentionSuggestion(1, "Alice"))

        assertEquals("1 lecteur suggéré", suggestionsAnnouncement(MentionSuggestionsUiState("a", one)))
        assertEquals("2 lecteurs suggérés", suggestionsAnnouncement(MentionSuggestionsUiState("a", one + one)))
        assertEquals("Recherche de lecteurs", suggestionsAnnouncement(MentionSuggestionsUiState("a", loading = true)))
        assertEquals("Aucun lecteur trouvé", suggestionsAnnouncement(MentionSuggestionsUiState("a")))
    }

    @Test
    fun theLettersTypedAreEmphasisedWhereTheyMatch() {
        val pseudo = emphasised("QaVoisin", "voi", Color.Red)

        assertEquals("QaVoisin", pseudo.text)
        assertEquals(2, pseudo.spanStyles.single().start)
        assertEquals(5, pseudo.spanStyles.single().end)
        assertEquals(FontWeight.Bold, pseudo.spanStyles.single().item.fontWeight)
    }
}
