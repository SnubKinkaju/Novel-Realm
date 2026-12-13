package com.novelrealm.mobile.feature.settings.privacy

import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import org.junit.Assert.assertEquals
import org.junit.Test

class PrivacyScreenTest {
    private val labels = PrivacySettingsLabels("Profile", "Private profile", "Follower-only visibility",
        "View as a member", "Profile visibility", "Profile sections", "Members", "Blocked members")

    @Test
    fun theProfileRowsAppearOnceTheirDataIsKnown() {
        val groups = privacyPreferences(PrivacyUiState(), PrivacyLinks({}, {}, {}, {}), labels)
        val rows = (groups.first() as Preference.Group).items

        assertEquals(listOf(false, false, true), rows.map { it.visible })
        assertEquals(labels.visibility, rows.last().title)
    }

    @Test
    fun theBlockedMembersRowOpensTheirList() {
        var opened = false
        val groups = privacyPreferences(PrivacyUiState(), PrivacyLinks({}, {}, {}) { opened = true }, labels)
        val row = (groups.last() as Preference.Group).items.single() as Preference.Text

        row.onClick?.invoke()

        assertEquals(labels.blockedMembers, row.title)
        assertEquals(true, opened)
    }
}
