package com.novelrealm.mobile.feature.member.rows

import com.novelrealm.client.model.FollowRequestSummaryResponse
import com.novelrealm.client.model.MemberFaceResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

class RequestsRowTest {
    private fun summary(received: Long, sent: Long, vararg names: String) = FollowRequestSummaryResponse(
        faces = names.mapIndexed { index, name -> MemberFaceResponse(null, index.toLong(), name) },
        received = received, sent = sent)

    @Test
    fun theRowNamesTwoRequestersThenCountsTheOthers() {
        assertEquals(UiText.Raw("Ilyas"), requestsLine(summary(1, 0, "Ilyas")))
        assertEquals(UiText.Resource(R.string.member_request_names_pair, listOf("Ilyas", "Bastien")),
            requestsLine(summary(2, 0, "Ilyas", "Bastien")))
        assertEquals(UiText.Plural(R.plurals.member_request_names_and_others, 1,
            listOf("Ilyas, Bastien", 1)), requestsLine(summary(3, 0, "Ilyas", "Bastien", "Lea")))
        assertEquals(UiText.Plural(R.plurals.member_request_names_and_others, 4,
            listOf("Ilyas, Bastien", 4)), requestsLine(summary(6, 0, "Ilyas", "Bastien", "Lea")))
    }

    @Test
    fun withNothingReceivedTheRowCountsTheRequestsSent() {
        assertEquals(UiText.Plural(R.plurals.member_sent_requests_count, 1), requestsLine(summary(0, 1)))
        assertEquals(UiText.Plural(R.plurals.member_sent_requests_count, 2), requestsLine(summary(0, 2)))
    }
}
