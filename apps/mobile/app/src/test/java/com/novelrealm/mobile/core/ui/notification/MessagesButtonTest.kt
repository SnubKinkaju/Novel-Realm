package com.novelrealm.mobile.core.ui.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessagesButtonTest {
    @Test
    fun theEnvelopeCountsUnreadConversations() {
        assertNull(messagesBadge(0))
        assertEquals("3", messagesBadge(3))
        assertEquals("Messages", messagesDescription(0))
        assertEquals("Messages, 1 conversation non lue", messagesDescription(1))
        assertEquals("Messages, 4 conversations non lues", messagesDescription(4))
    }
}
