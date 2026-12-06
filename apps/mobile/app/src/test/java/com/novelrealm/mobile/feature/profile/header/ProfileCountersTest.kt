package com.novelrealm.mobile.feature.profile.header

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileCountersTest {
    @Test
    fun theLineNamesTwoFollowersAndCountsTheOthersTheViewerFollows() {
        assertEquals("Suivi par Lea", knownLine(listOf("Lea"), 1))
        assertEquals("Suivi par Lea et Marc", knownLine(listOf("Lea", "Marc"), 2))
        assertEquals("Suivi par Lea, Marc et 1 autre que vous suivez", knownLine(listOf("Lea", "Marc", "Ilyas"), 3))
        assertEquals("Suivi par Lea, Marc et 5 autres que vous suivez", knownLine(listOf("Lea", "Marc", "Ilyas"), 7))
    }
}
