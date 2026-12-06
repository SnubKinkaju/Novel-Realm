package com.novelrealm.mobile.core.designsystem.badge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NrBadgeTest {
    @Test
    fun theVisualCapPreservesTheFullAccessibleCount() {
        val count = NrBadgeSpec.Count(103L)
        assertEquals("99+", count.display())
        assertEquals("103", count.description)
        assertNull(NrBadgeSpec.Count(0).display())
        assertEquals("0", NrBadgeSpec.Count(0, showZero = true).display())
    }
}
