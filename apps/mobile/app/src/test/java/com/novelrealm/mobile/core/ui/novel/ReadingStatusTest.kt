package com.novelrealm.mobile.core.ui.novel

import com.novelrealm.mobile.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingStatusTest {

    @Test
    fun fromIdFindsTheStatusTheServerNames() {
        assertEquals(ReadingStatus.PAUSED, ReadingStatus.fromId("PAUSED"))
        assertEquals(ReadingStatus.PLAN_TO_READ, ReadingStatus.fromId("PLAN_TO_READ"))
    }

    @Test
    fun fromIdReturnsNullForAnUnknownOrMissingStatus() {
        assertNull(ReadingStatus.fromId("DROPPED"))
        assertNull(ReadingStatus.fromId(null))
    }

    @Test
    fun statusesKeepTheDisplayOrderOfTheLibrary() {
        assertEquals(
            listOf(R.string.ui_reading_status_planned_label, R.string.ui_reading_status_reading_label,
                R.string.ui_reading_status_paused_label, R.string.ui_reading_status_completed_label),
            ReadingStatus.entries.map { it.label },
        )
    }
}
