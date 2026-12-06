package com.novelrealm.mobile.feature.settings.privacy

import kotlinx.serialization.Serializable

@Serializable
data object PrivacyRoute

@Serializable
data class SharedShelvesRoute(val enableSharing: Boolean)

/**
 * [onBack] is null beside the list of the settings on a tablet; [onCustomize] opens the editor of the profile and
 * [onBlocked] the list of the blocked members.
 */
data class PrivacyNavigation(val onBack: (() -> Unit)?, val onPreview: (Long) -> Unit, val onCustomize: () -> Unit,
    val onBlocked: () -> Unit)

data class SharedShelvesNavigation(val onBack: () -> Unit)
