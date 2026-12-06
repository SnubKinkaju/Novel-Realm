package com.novelrealm.mobile.feature.settings.privacy

import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import org.junit.Assert.assertEquals
import org.junit.Test

class PrivacyScreenTest {
    @Test
    fun theProfileRowsAppearOnceTheirDataIsKnown() {
        val groups = privacyPreferences(PrivacyUiState(), PrivacyLinks({}, {}, {}, {}))
        val rows = (groups.first() as Preference.Group).items

        assertEquals(listOf(false, false, true), rows.map { it.visible })
        assertEquals("Visibilité du profil", rows.last().title)
    }

    @Test
    fun theBlockedMembersRowOpensTheirList() {
        var opened = false
        val groups = privacyPreferences(PrivacyUiState(), PrivacyLinks({}, {}, {}) { opened = true })
        val row = (groups.last() as Preference.Group).items.single() as Preference.Text

        row.onClick?.invoke()

        assertEquals("Membres bloqués", row.title)
        assertEquals(true, opened)
    }
}
