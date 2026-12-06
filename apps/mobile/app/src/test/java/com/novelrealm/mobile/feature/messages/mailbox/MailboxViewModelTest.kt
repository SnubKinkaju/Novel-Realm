package com.novelrealm.mobile.feature.messages.mailbox

import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.mobile.core.data.messages.Mailbox
import org.junit.Assert.assertEquals
import org.junit.Test

class MailboxViewModelTest {
    private val chat = DirectConversationResponse(false, 1, null, DirectMemberResponse(null, 2, "Reader"),
        false, false, ConversationStatus.ACTIVE, 0)

    @Test
    fun pinAndMuteUpdateVisibleRowsSilentlyInBothDirections() {
        val state = MailboxUiState(Mailbox.Inbox, rows = listOf(chat))

        for (command in listOf(MailboxCommand.Mute, MailboxCommand.Pin)) {
            val updated = if (command == MailboxCommand.Pin) chat.copy(pinned = true) else chat.copy(muted = true)
            val changed = state.changed(updated, command, false)
            assertEquals(listOf(updated), changed.rows)
            assertEquals(emptyList<MailboxUndo>(), changed.notices)
            assertEquals(state, changed.changed(chat, command, true))
        }
    }

    @Test
    fun archiveAndUnarchiveOfferUndoWhenTheConversationLeavesTheFolder() {
        for (folder in listOf(Mailbox.Inbox, Mailbox.Archived)) {
            val archived = folder == Mailbox.Archived
            val state = MailboxUiState(folder, rows = listOf(chat.copy(archived = archived)))
            val changed = state.changed(chat.copy(archived = !archived), MailboxCommand.Archive, archived)
            assertEquals(emptyList<DirectConversationResponse>(), changed.rows)
            assertEquals(chat.id, changed.notices.single().chatId)
            assertEquals(archived, changed.notices.single().previous)
        }
    }
}
