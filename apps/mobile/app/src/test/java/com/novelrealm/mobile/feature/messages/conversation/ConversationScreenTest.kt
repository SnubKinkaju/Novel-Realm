package com.novelrealm.mobile.feature.messages.conversation

import com.novelrealm.mobile.feature.messages.entry.ConversationRemoval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationScreenTest {
    @Test
    fun onlyADeletionOrARefusalLeavesAnOperationForTheMailboxToUndo() {
        assertNull(ConversationExit.Blocked.pendingRemoval(3))
        assertEquals(ConversationRemoval(3, refuse = false), ConversationExit.Delete.pendingRemoval(3))
        assertEquals(ConversationRemoval(3, refuse = true), ConversationExit.Refuse.pendingRemoval(3))
    }
}
