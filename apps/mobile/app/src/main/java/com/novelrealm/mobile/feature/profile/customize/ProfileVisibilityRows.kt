package com.novelrealm.mobile.feature.profile.customize

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preference.SwitchPreferenceWidget
import com.novelrealm.mobile.core.designsystem.preference.TextPreferenceWidget
import com.novelrealm.mobile.core.designsystem.preference.TogglePreference

/**
 * The tabs members may see, each with its audience in words. « Citations » and « Activité » have no switch: they only
 * ever hold what the member chose to publish.
 */
@Composable
internal fun ProfileVisibilityRows(state: CustomizeUiState, onAction: (CustomizeAction) -> Unit,
    navigation: CustomizeNavigation) {
    val preferences = state.preferences ?: return
    val draft = state.draft ?: return
    val private = preferences.privateProfile
    val enabled = !state.saving

    VisibilitySwitch(Visibility("Commentaires", draft.showComments, private, enabled)) {
        onAction(CustomizeAction.ShowComments(it))
    }

    VisibilitySwitch(Visibility("Statistiques", draft.showStats, private, enabled)) {
        onAction(CustomizeAction.ShowStats(it))
    }

    VisibilitySwitch(Visibility("Bibliothèque", draft.shareLibrary, private, enabled)) {
        if (it && !preferences.shareLibrary) navigation.onShelves(true) else onAction(CustomizeAction.ShareLibrary(it))
    }

    if (draft.shareLibrary) {
        val count = sharedCount(preferences.sharedShelfIds.size)
        val options = PreferenceOptions(count, Icons.Outlined.CollectionsBookmark)
        TextPreferenceWidget("Étagères partagées", options = options,
            onPreferenceClick = { navigation.onShelves(false) })
    }
}

private fun sharedCount(count: Int): String = when (count) {
    0 -> "Aucune"
    1 -> "1 étagère"
    else -> "$count étagères"
}

private data class Visibility(val title: String, val shown: Boolean, val privateProfile: Boolean, val enabled: Boolean)

@Composable
private fun VisibilitySwitch(visibility: Visibility, change: (Boolean) -> Unit) {
    SwitchPreferenceWidget(TogglePreference(visibility.title, visibility.shown, PreferenceOptions(
        subtitle = audienceLabel(visibility.shown, visibility.privateProfile), enabled = visibility.enabled)), change)
}
