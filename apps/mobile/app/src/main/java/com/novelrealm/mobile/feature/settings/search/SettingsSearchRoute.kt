package com.novelrealm.mobile.feature.settings.search

import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation.Page
import kotlinx.serialization.Serializable

@Serializable
data object SettingsSearchRoute

/** [onOpen] opens a category on the setting found there, by its key, in place of the search. */
data class SettingsSearchNavigation(val onBack: () -> Unit, val onOpen: (Page, String) -> Unit)
