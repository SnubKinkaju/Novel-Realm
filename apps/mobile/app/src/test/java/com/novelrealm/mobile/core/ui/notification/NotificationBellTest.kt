package com.novelrealm.mobile.core.ui.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationBellTest {

    @Test
    fun theBadgeShowsNothingAtZeroTheCountUpToNineThenNinePlus() {
        assertNull(badgeLabel(0))
        assertEquals("1", badgeLabel(1))
        assertEquals("9", badgeLabel(9))
        assertEquals("9+", badgeLabel(10))
        assertEquals("9+", badgeLabel(250))
    }

    @Test
    fun theDescriptionSaysTheExactUnreadCountEvenPastNine() {
        assertEquals("Notifications", bellDescription(0))
        assertEquals("Notifications, 1 non lue", bellDescription(1))
        assertEquals("Notifications, 42 non lues", bellDescription(42))
    }
}
