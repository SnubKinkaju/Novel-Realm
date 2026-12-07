// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.notifications

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import com.novelrealm.mobile.feature.settings.group.settingsFeedback

/** [onBack] is null beside the list of the settings on a tablet, which has no way back. */
@Composable
internal fun NotificationSettingsScreen(onBack: (() -> Unit)?, modifier: Modifier = Modifier,
    viewModel: NotificationSettingsViewModel = viewModel(factory = NotificationSettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reload = { viewModel.onAction(NotificationSettingsAction.Refresh) }
    val device = deviceNotifications(reload)

    PreferenceScaffold(NrTopBarSpec("Notifications", onBack), notificationPreferences(device, state) {
        viewModel.onAction(NotificationSettingsAction.Preview(it))
    }, modifier, settingsFeedback(true, state.error, reload))
}

/** The notifications the system lets the app post, by category, opened in the settings of the system. */
internal data class DeviceNotifications(val enabled: Boolean, val channels: List<Pair<String, Boolean>>,
    val open: (String?) -> Unit)

@Composable
internal fun notificationSearchScreen(
    viewModel: NotificationSettingsViewModel = viewModel(factory = NotificationSettingsViewModel.Factory),
): List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    return notificationPreferences(deviceNotifications { viewModel.onAction(NotificationSettingsAction.Refresh) },
        state) {}
}

internal fun notificationPreferences(device: DeviceNotifications, state: NotificationSettingsUiState,
    onPreview: (Boolean) -> Unit): List<Preference> = listOf(
    Preference.Group("Sur cet appareil", listOf(
        Preference.Text("Autoriser les notifications", PreferenceOptions(if (device.enabled) "Activées" else
            "Désactivées"), onClick = { device.open(null) }),
    ) + device.channels.map { (name, enabled) ->
        Preference.Text(name, PreferenceOptions(if (enabled) "Activé" else "Désactivé"), visible = device.enabled,
            onClick = { device.open(name) })
    }),
    Preference.Group("Messages privés", listOf(
        Preference.Switch("Afficher un aperçu du message", state.previews ?: PUSH_PREVIEWS_BY_DEFAULT, onPreview,
            PreferenceOptions(enabled = !state.busy && state.previews != null)),
    )),
)

/** What the system allows, read again whenever the screen comes back, as the user may have changed it there. */
@Composable
private fun deviceNotifications(onResume: () -> Unit): DeviceNotifications {
    val context = LocalContext.current
    val manager = remember(context) { NotificationManagerCompat.from(context) }
    var enabled by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    var channels by remember { mutableStateOf(manager.notificationChannelsCompat.toList()) }
    val resumed by rememberUpdatedState(onResume)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = manager.areNotificationsEnabled()
        channels = manager.notificationChannelsCompat.toList()
        resumed()
    }

    val byName = channels.sortedBy { it.name.toString() }
    val rows = byName.map { it.name.toString() to (it.importance != NotificationManagerCompat.IMPORTANCE_NONE) }

    return DeviceNotifications(enabled, rows) { name ->
        context.openNotifications(byName.firstOrNull { it.name.toString() == name }?.id)
    }
}

private fun Context.openNotifications(channelId: String? = null) {
    val action = if (channelId == null) Settings.ACTION_APP_NOTIFICATION_SETTINGS else
        Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
    val intent = Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)

    if (channelId != null) intent.putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
    startActivity(intent)
}
