package com.novelrealm.mobile.app.notify.direct

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DirectPushTest {
    private val payload = mapOf("payloadType" to "DIRECT_MESSAGE", "recipientId" to "128",
        "conversationId" to "4294967297", "messageId" to "91", "senderId" to "129",
        "senderName" to "Reader", "preview" to "Salut !")

    @Test
    fun aDirectNotificationPreservesItsGroupAndPrivatePreview() {
        assertEquals(DirectPush(4294967297, 91, 128, 129, "Reader", "Salut !"), DirectPush.parse(payload, 128))
    }

    @Test
    fun theServerTextForAHiddenPreviewCarriesNoPreview() {
        val hidden = DirectPush.parse(payload + ("preview" to "Nouveau message"), 128)

        assertEquals(DirectPush(4294967297, 91, 128, 129, "Reader", null), hidden)
    }

    @Test
    fun staleAccountsAndMalformedTargetsAreDropped() {
        assertNull(DirectPush.parse(payload, 129))
        assertNull(DirectPush.parse(payload, null))
        assertNull(DirectPush.parse(payload + ("conversationId" to "-1"), 128))
        assertNull(DirectPush.parse(payload - "senderId", 128))
    }
}
