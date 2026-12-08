// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.privacy

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.SocialPreferencesRequest
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import com.novelrealm.mobile.feature.settings.group.settingsFeedback

/**
 * Mihon's « Sécurité et confidentialité », holding what members see of the profile and, from [messages], who may write
 * to it, given whether the profile is private.
 */
@Composable
internal fun PrivacyScreen(navigation: PrivacyNavigation, modifier: Modifier = Modifier,
    viewModel: PrivacyViewModel = viewModel(factory = PrivacyViewModel.Factory),
    messages: @Composable (Boolean?) -> List<Preference> = { emptyList() }) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reload = { viewModel.onAction(PrivacyAction.Load()) }
    ReloadEffect(onStart = reload)

    val links = PrivacyLinks({
        viewModel.onAction(PrivacyAction.Change(SocialPreferencesRequest(privateProfile = it)))
    }, navigation.onPreview, navigation.onCustomize, navigation.onBlocked)

    val items = privacyPreferences(state, links) + messages(state.preferences?.privateProfile)

    PreferenceScaffold(NrTopBarSpec("Sécurité et confidentialité", navigation.onBack), items, modifier,
        settingsFeedback(state.preferences != null, state.error, reload))
}

@Composable
internal fun privacySearchScreen(viewModel: PrivacyViewModel = viewModel(factory = PrivacyViewModel.Factory)):
    List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReloadEffect { viewModel.onAction(PrivacyAction.Load()) }

    return privacyPreferences(state, PrivacyLinks({}, {}, {}, {}))
}

/**
 * What the rows do: make the profile private, see it as a member does, edit what its tabs show, and list the blocked
 * members.
 */
internal data class PrivacyLinks(val onPrivate: (Boolean) -> Unit, val onPreview: (Long) -> Unit,
    val onCustomize: () -> Unit, val onBlocked: () -> Unit)

internal fun privacyPreferences(state: PrivacyUiState, links: PrivacyLinks): List<Preference> {
    val prefs = state.preferences
    val memberId = state.memberId

    return listOf(Preference.Group("Profil", listOf(
        Preference.Switch("Profil privé", prefs?.privateProfile == true, links.onPrivate, PreferenceOptions(
            "Seuls vos abonnés approuvés voient vos citations et votre activité", enabled = !state.busy),
            visible = prefs != null),
        Preference.Text("Voir mon profil comme un membre", PreferenceOptions(icon = Icons.Outlined.Visibility),
            visible = memberId != null, onClick = { memberId?.let(links.onPreview) }),
        Preference.Text("Visibilité du profil", PreferenceOptions("Commentaires, statistiques, bibliothèque partagée"),
            onClick = links.onCustomize),
    )), Preference.Group("Membres", listOf(
        Preference.Text("Membres bloqués", PreferenceOptions(icon = Icons.Outlined.Block), onClick = links.onBlocked),
    )))
}
