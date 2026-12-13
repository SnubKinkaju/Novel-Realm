package com.novelrealm.mobile.core.ui.notification

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessagesButtonTest {
    @Test
    fun theEnvelopeCountsUnreadConversations() {
        assertNull(messagesBadge(0))
        assertEquals("3", messagesBadge(3))
        assertEquals(UiText.Resource(R.string.ui_messages_title), messagesDescription(0))
        assertEquals(UiText.Plural(R.plurals.ui_messages_unread_count, 1, listOf(1L)), messagesDescription(1))
        assertEquals(UiText.Plural(R.plurals.ui_messages_unread_count, 4, listOf(4L)), messagesDescription(4))
    }
}
