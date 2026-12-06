package com.novelrealm.mobile.core.ui.comment.actions

import org.junit.Assert.assertEquals
import org.junit.Test

class CountLabelTest {

    @Test
    fun aCountStaysWholeBelowAThousandThenShortensTheFrenchWay() {
        assertEquals("0", compactCount(0))
        assertEquals("999", compactCount(999))
        assertEquals("1 k", compactCount(1_000))
        assertEquals("1,2 k", compactCount(1_250))
        assertEquals("12 k", compactCount(12_400))
        assertEquals("999 k", compactCount(999_999))
        assertEquals("1,2 M", compactCount(1_250_000))
        assertEquals("25 M", compactCount(25_000_000))
    }
}
