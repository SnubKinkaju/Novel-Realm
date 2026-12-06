// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.messages.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.AudienceChoice
import com.novelrealm.client.model.EffectiveAudience
import com.novelrealm.client.model.MessagingSettingsRequest
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import com.novelrealm.mobile.feature.messages.chrome.messageFeedback

@Composable
internal fun MessageSettingsScreen(navigation: MessageSettingsNavigation, modifier: Modifier = Modifier,
    viewModel: MessageSettingsViewModel = viewModel(factory = MessageSettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val feedback = messageFeedback(state.busy, state.error, state.settings != null) {
        viewModel.onAction(MessageSettingsAction.Retry) }
    val rows = messagePreferences(state) { viewModel.onAction(MessageSettingsAction.Change(it)) }.items

    PreferenceScaffold(NrTopBarSpec("Messages", navigation.onBack), rows, modifier, feedback)
}

/**
 * The « Messages » group the privacy settings show under the profile. A private profile changes who may write when the
 * member chose no audience, so the group reloads once [privateProfile] changes, the server knowing which it became.
 */
@Composable
internal fun messagePrivacyScreen(privateProfile: Boolean?,
    viewModel: MessageSettingsViewModel = viewModel(factory = MessageSettingsViewModel.Factory)): Preference.Group {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var known by remember { mutableStateOf(privateProfile) }
    LaunchedEffect(privateProfile) {
        if (known != null && privateProfile != known) viewModel.onAction(MessageSettingsAction.Retry)

        if (privateProfile != null) known = privateProfile
    }

    return messagePreferences(state) { viewModel.onAction(MessageSettingsAction.Change(it)) }
}

private val writerChoices = linkedMapOf(AudienceChoice.EVERYONE.name to "Tout le monde",
    AudienceChoice.FOLLOWING.name to "Personnes que vous suivez", AudienceChoice.NOBODY.name to "Personne")

/**
 * Who may write to the member, and the read receipts. A private profile with no choice of its own lets only its
 * followers write, which shows as a choice of its own the member cannot pick.
 */
internal fun messagePreferences(state: MessageSettingsUiState, change: (MessagingSettingsRequest) -> Unit):
    Preference.Group {
    val settings = state.settings
    val followers = settings?.whoCanWrite == null && settings?.effectiveAudience == EffectiveAudience.FOLLOWERS
    val entries = if (followers) mapOf(EffectiveAudience.FOLLOWERS.name to "Vos abonnés · profil privé") +
        writerChoices else writerChoices
    val options = PreferenceOptions(enabled = !state.busy)

    return Preference.Group("Messages", listOf(
        Preference.Choice("Qui peut vous écrire", settings?.effectiveAudience?.name.orEmpty(), entries, { key ->
            AudienceChoice.entries.firstOrNull { it.name == key }?.let { change(MessagingSettingsRequest(whoCanWrite =
                it)) }
        }, options, visible = settings != null),
        Preference.Info("Avec « Tout le monde », les lecteurs que vous ne suivez pas arrivent dans vos demandes.",
            visible = settings != null),
        Preference.Switch("Confirmations de lecture", settings?.readReceipts == true,
            { change(MessagingSettingsRequest(readReceipts = it)) },
            options.copy(subtitle = "Si vous les désactivez, vous ne verrez pas non plus celles des autres."),
            visible = settings != null),
        Preference.Switch("Aperçu dans les notifications", settings?.pushPreviews == true,
            { change(MessagingSettingsRequest(pushPreviews = it)) },
            options.copy(subtitle = "Afficher le texte des messages dans les notifications."),
            visible = settings != null),
    ))
}
