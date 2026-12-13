package com.novelrealm.mobile.feature.settings.notifications

import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationSettingsScreenTest {
    private val device = DeviceNotifications(true, emptyList()) {}
    private val labels = NotificationSettingsLabels("Device", "Allow notifications", "Enabled", "Disabled",
        "On", "Off", "Direct messages", "Show preview")

    private fun previewRow(state: NotificationSettingsUiState): Preference.Switch {
        val group = notificationPreferences(device, state, labels) {}.last() as Preference.Group

        return group.items.single() as Preference.Switch
    }

    @Test
    fun thePreviewRowShowsTheServerDefaultDisabledUntilTheAccountAnswers() {
        val row = previewRow(NotificationSettingsUiState(busy = true))

        assertEquals(listOf(true, true, false), listOf(row.visible, row.checked, row.options.enabled))
    }

    @Test
    fun thePreviewRowTakesTheValueOfTheAccountOnceItAnswers() {
        val row = previewRow(NotificationSettingsUiState(previews = false))

        assertEquals(listOf(true, false, true), listOf(row.visible, row.checked, row.options.enabled))
    }
}
