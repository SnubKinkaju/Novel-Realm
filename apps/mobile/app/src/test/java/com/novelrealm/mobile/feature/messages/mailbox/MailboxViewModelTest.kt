package com.novelrealm.mobile.feature.messages.mailbox

import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.mobile.core.data.messages.Mailbox
import org.junit.Assert.assertEquals
import org.junit.Test

class MailboxViewModelTest {
    private val chat = DirectConversationResponse(false, 1, null,
        DirectMemberResponse(avatarUrl = null, id = 2, pseudo = "Reader"),
        false, false, ConversationStatus.ACTIVE, 0)

    @Test
    fun aBlockClosesTheConfirmationAndRemovesOnlyTheBlockedRequest() {
        val kept = chat.copy(id = 9)
        val state = MailboxUiState(Mailbox.Requests, rows = listOf(chat, kept),
            safety = RequestSafety(chat, blocking = true))

        val blocked = state.blocked(chat.id)

        assertEquals(null, blocked.safety)
        assertEquals(listOf(kept), blocked.rows)
    }

    @Test
    fun acceptingARequestRemovesOnlyThatRequestAndItsPendingAnswer() {
        val kept = chat.copy(id = 9)
        val state = MailboxUiState(Mailbox.Requests, rows = listOf(chat, kept), answering = setOf(chat.id, kept.id))

        val accepted = state.accepted(chat.id)

        assertEquals(listOf(kept), accepted.rows)
        assertEquals(setOf(kept.id), accepted.answering)
    }

    @Test
    fun pinAndMuteUpdateVisibleRowsSilentlyInBothDirections() {
        val state = MailboxUiState(Mailbox.Inbox, rows = listOf(chat))

        for (command in listOf(MailboxCommand.Mute, MailboxCommand.Pin)) {
            val updated = if (command == MailboxCommand.Pin) chat.copy(pinned = true) else chat.copy(muted = true)
            val changed = state.changed(updated, command)
            assertEquals(listOf(updated), changed.rows)
            assertEquals(state, changed.changed(chat, command))
        }
    }

    @Test
    fun archiveAndUnarchiveRemoveTheConversationFromItsCurrentFolder() {
        for (folder in listOf(Mailbox.Inbox, Mailbox.Archived)) {
            val archived = folder == Mailbox.Archived
            val state = MailboxUiState(folder, rows = listOf(chat.copy(archived = archived)))
            val changed = state.changed(chat.copy(archived = !archived), MailboxCommand.Archive)
            assertEquals(emptyList<DirectConversationResponse>(), changed.rows)
        }
    }
}
