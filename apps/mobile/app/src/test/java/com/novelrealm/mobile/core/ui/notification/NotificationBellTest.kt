package com.novelrealm.mobile.core.ui.notification

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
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
        assertEquals(UiText.Resource(R.string.common_notifications_title), bellDescription(0))
        assertEquals(UiText.Plural(R.plurals.ui_notification_unread_count, 1, listOf(1L)), bellDescription(1))
        assertEquals(UiText.Plural(R.plurals.ui_notification_unread_count, 42, listOf(42L)), bellDescription(42))
    }
}
