package com.novelrealm.mobile.app.notify.display

import com.novelrealm.client.model.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Test

class PushChannelTest {

    // The server skips a phone by the ids of its channels: they must stay the server's.
    @Test
    fun theIdsOfTheChannelsAreTheServers() {
        assertEquals(listOf("social", "reactions", "chapters"), PushChannel.entries.map { it.id })
    }

    @Test
    fun eachKindRingsOnItsChannel() {
        val channels = NotificationType.entries.associateWith(::channelOf)

        assertEquals(PushChannel.SOCIAL, channels[NotificationType.COMMENT_REPLY])
        assertEquals(PushChannel.SOCIAL, channels[NotificationType.MENTION])
        assertEquals(PushChannel.REACTIONS, channels[NotificationType.REACTION])
        assertEquals(PushChannel.CHAPTERS, channels[NotificationType.NEW_CHAPTER])
    }
}
