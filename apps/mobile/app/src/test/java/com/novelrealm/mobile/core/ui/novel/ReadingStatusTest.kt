package com.novelrealm.mobile.core.ui.novel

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
            listOf("À lire", "En cours", "En pause", "Terminé"),
            ReadingStatus.entries.map { it.label },
        )
    }
}
