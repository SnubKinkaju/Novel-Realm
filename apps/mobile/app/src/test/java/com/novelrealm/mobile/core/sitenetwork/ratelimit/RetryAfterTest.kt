package com.novelrealm.mobile.core.sitenetwork.ratelimit

import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val Now = ZonedDateTime.parse("2015-10-21T07:28:00Z").toInstant().toEpochMilli()

class RetryAfterTest {

    @Test
    fun aNumberIsAPauseInSeconds() {
        assertEquals(120_000L, retryAfterMillis("120", Now))
        assertEquals(0L, retryAfterMillis(" 0 ", Now))
        assertEquals(0L, retryAfterMillis("-5", Now))
    }

    @Test
    fun aPauseIsCappedAtADay() {
        assertEquals(86_400_000L, retryAfterMillis("999999999", Now))
    }

    @Test
    fun anHttpDateIsThePauseUntilIt() {
        assertEquals(30_000L, retryAfterMillis("Wed, 21 Oct 2015 07:28:30 GMT", Now))
        assertEquals(0L, retryAfterMillis("Wed, 21 Oct 2015 07:27:00 GMT", Now))
    }

    @Test
    fun anAbsentOrUnreadableHeaderAsksForNoPause() {
        assertNull(retryAfterMillis(null, Now))
        assertNull(retryAfterMillis("", Now))
        assertNull(retryAfterMillis("soon", Now))
    }
}
