package com.novelrealm.mobile.feature.member.rows

import com.novelrealm.client.model.FollowRequestSummaryResponse
import com.novelrealm.client.model.MemberFaceResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class RequestsRowTest {
    private fun summary(received: Long, sent: Long, vararg names: String) = FollowRequestSummaryResponse(
        faces = names.mapIndexed { index, name -> MemberFaceResponse(null, index.toLong(), name) },
        received = received, sent = sent)

    @Test
    fun theRowNamesTwoRequestersThenCountsTheOthers() {
        assertEquals("Ilyas", requestsLine(summary(1, 0, "Ilyas")))
        assertEquals("Ilyas et Bastien", requestsLine(summary(2, 0, "Ilyas", "Bastien")))
        assertEquals("Ilyas, Bastien et 1 autre", requestsLine(summary(3, 0, "Ilyas", "Bastien", "Lea")))
        assertEquals("Ilyas, Bastien et 4 autres", requestsLine(summary(6, 0, "Ilyas", "Bastien", "Lea")))
    }

    @Test
    fun withNothingReceivedTheRowCountsTheRequestsSent() {
        assertEquals("1 demande envoyée", requestsLine(summary(0, 1)))
        assertEquals("2 demandes envoyées", requestsLine(summary(0, 2)))
    }
}
