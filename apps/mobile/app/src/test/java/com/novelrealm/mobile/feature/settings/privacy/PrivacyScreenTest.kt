package com.novelrealm.mobile.feature.settings.privacy

import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import org.junit.Assert.assertEquals
import org.junit.Test

class PrivacyScreenTest {
    @Test
    fun theProfileRowsAppearOnceTheirDataIsKnown() {
        val rows = (privacyPreferences(PrivacyUiState(), PrivacyLinks({}, {}, {})).single() as Preference.Group).items

        assertEquals(listOf(false, false, true), rows.map { it.visible })
        assertEquals("Visibilité du profil", rows.last().title)
    }
}
