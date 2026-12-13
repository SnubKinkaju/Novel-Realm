// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.messages.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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

    PreferenceScaffold(
        NrTopBarSpec(stringResource(com.novelrealm.mobile.R.string.messages_mailbox_title), navigation.onBack),
        rows, modifier, feedback)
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
    SideEffect(privateProfile) {
        if (known != null && privateProfile != known) viewModel.onAction(MessageSettingsAction.Retry)

        if (privateProfile != null) known = privateProfile
    }

    return messagePreferences(state) { viewModel.onAction(MessageSettingsAction.Change(it)) }
}

private val writerChoiceIds = linkedMapOf(
    AudienceChoice.EVERYONE.name to com.novelrealm.mobile.R.string.messages_settings_everyone,
    AudienceChoice.FOLLOWING.name to com.novelrealm.mobile.R.string.messages_settings_following,
    AudienceChoice.NOBODY.name to com.novelrealm.mobile.R.string.messages_settings_nobody)

/**
 * Who may write to the member, and the read receipts. A private profile with no choice of its own lets only its
 * followers write, which shows as a choice of its own the member cannot pick.
 */
@Composable
internal fun messagePreferences(state: MessageSettingsUiState, change: (MessagingSettingsRequest) -> Unit):
    Preference.Group {
    val settings = state.settings
    val followers = settings?.whoCanWrite == null && settings?.effectiveAudience == EffectiveAudience.FOLLOWERS
    val followerLabel = stringResource(com.novelrealm.mobile.R.string.messages_settings_followers_private)
    val choices = listOf(
        AudienceChoice.EVERYONE.name to stringResource(com.novelrealm.mobile.R.string.messages_settings_everyone),
        AudienceChoice.FOLLOWING.name to stringResource(com.novelrealm.mobile.R.string.messages_settings_following),
        AudienceChoice.NOBODY.name to stringResource(com.novelrealm.mobile.R.string.messages_settings_nobody),
    )

    val entries = buildList {
        if (followers) add(EffectiveAudience.FOLLOWERS.name to followerLabel)
        addAll(choices)
    }.toMap()

    val options = PreferenceOptions(enabled = !state.busy)

    return Preference.Group(stringResource(com.novelrealm.mobile.R.string.messages_mailbox_title), listOf(
        Preference.Choice(
            stringResource(com.novelrealm.mobile.R.string.messages_settings_who_can_write),
            settings?.effectiveAudience?.name.orEmpty(), entries, { key ->
                AudienceChoice.entries.firstOrNull { it.name == key }?.let {
                    change(MessagingSettingsRequest(whoCanWrite = it))
                }
            }, options, visible = settings != null),
        Preference.Info(stringResource(com.novelrealm.mobile.R.string.messages_settings_everyone_info),
            visible = settings != null),
        Preference.Switch(stringResource(com.novelrealm.mobile.R.string.messages_settings_read_receipts),
            settings?.readReceipts == true,
            { change(MessagingSettingsRequest(readReceipts = it)) },
            options.copy(subtitle = stringResource(
                com.novelrealm.mobile.R.string.messages_settings_read_receipts_info)),
            visible = settings != null),
        Preference.Switch(stringResource(com.novelrealm.mobile.R.string.messages_settings_notification_preview),
            settings?.pushPreviews == true,
            { change(MessagingSettingsRequest(pushPreviews = it)) },
            options.copy(subtitle = stringResource(
                com.novelrealm.mobile.R.string.messages_settings_notification_preview_info)),
            visible = settings != null),
    ))
}

internal fun messageChoiceKeys(followers: Boolean): List<String> =
    (if (followers) listOf(EffectiveAudience.FOLLOWERS.name) else emptyList()) + writerChoiceIds.keys
