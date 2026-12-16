package com.novelrealm.mobile.feature.settings.hub

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation.Page

internal data class SettingsEntry(val page: Page, @StringRes val label: Int, val icon: ImageVector,
    @StringRes val subtitle: Int?)
