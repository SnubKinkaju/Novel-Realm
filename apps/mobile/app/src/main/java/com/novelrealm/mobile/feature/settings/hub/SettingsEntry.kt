package com.novelrealm.mobile.feature.settings.hub

import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation.Page

internal data class SettingsEntry(val page: Page, val label: String, val icon: ImageVector,
    val subtitle: String)
