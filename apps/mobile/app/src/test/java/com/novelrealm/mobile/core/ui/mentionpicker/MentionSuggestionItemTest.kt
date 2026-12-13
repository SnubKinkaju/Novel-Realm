package com.novelrealm.mobile.core.ui.mentionpicker

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.novelrealm.client.model.ConversationRole
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.discussion.mentionSuggestion
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MentionSuggestionItemTest {

    @Test
    fun eachRoleIsSaidUnderThePseudoAndAnUnknownOneSaysNothing() {
        assertEquals(R.string.ui_mention_author_label, roleLabel(ConversationRole.REPLIED_AUTHOR))
        assertEquals(R.string.ui_mention_participant_label, roleLabel(ConversationRole.THREAD_PARTICIPANT))
        assertEquals(R.string.ui_mention_passage_label, roleLabel(ConversationRole.PASSAGE_COMMENTER))
        assertEquals(R.string.ui_mention_chapter_label, roleLabel(ConversationRole.CHAPTER_COMMENTER))
        assertNull(roleLabel(ConversationRole.UNKNOWN_DEFAULT_OPEN_API))
        assertNull(roleLabel(null))
    }

    @Test
    fun talkBackHearsHowManyReadersTheListOffers() {
        val one = listOf(mentionSuggestion(1, "Alice"))

        assertEquals(UiText.Plural(R.plurals.ui_mention_suggested_count, 1),
            suggestionsAnnouncement(MentionSuggestionsUiState("a", one)))
        assertEquals(UiText.Plural(R.plurals.ui_mention_suggested_count, 2),
            suggestionsAnnouncement(MentionSuggestionsUiState("a", one + one)))
        assertEquals(UiText.Resource(R.string.ui_mention_searching_state),
            suggestionsAnnouncement(MentionSuggestionsUiState("a", loading = true)))
        assertEquals(UiText.Resource(R.string.ui_mention_no_match_empty),
            suggestionsAnnouncement(MentionSuggestionsUiState("a")))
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
