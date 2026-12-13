// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.advanced

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold

private const val DONT_KILL_MY_APP = "https://dontkillmyapp.com/"

/** What the system does to the app in the background, links to its settings and help, as Mihon's Advanced has. */
internal data class BackgroundActivity(val optimized: Boolean, val onBattery: () -> Unit, val onHelp: () -> Unit)

@Composable
internal fun AdvancedSettingsScreen(onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    PreferenceScaffold(NrTopBarSpec(stringResource(R.string.settings_advanced_title), onBack),
        advancedPreferences(backgroundActivity()), modifier)
}

@Composable
internal fun advancedSearchScreen(): List<Preference> = advancedPreferences(backgroundActivity())

@Composable
internal fun advancedPreferences(background: BackgroundActivity): List<Preference> = listOf(
    Preference.Group(stringResource(R.string.settings_background_activity_title), listOf(
        Preference.Text(stringResource(R.string.settings_disable_battery_optimization_label), PreferenceOptions(
            if (background.optimized) stringResource(R.string.settings_battery_optimization_summary)
            else stringResource(R.string.settings_battery_optimization_disabled_state)),
            onClick = background.onBattery),
        Preference.Text(stringResource(R.string.settings_manufacturer_restrictions_title), PreferenceOptions(
            stringResource(R.string.settings_manufacturer_restrictions_message)), onClick = background.onHelp),
    )),
)

@Composable
private fun backgroundActivity(): BackgroundActivity {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    var optimized by remember { mutableStateOf(context.batteryOptimized()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { optimized = context.batteryOptimized() }

    return BackgroundActivity(optimized, { context.openBatterySettings() }, { uri.openUri(DONT_KILL_MY_APP) })
}

private fun Context.batteryOptimized(): Boolean =
    getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) != true

private fun Context.openBatterySettings() {
    try {
        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
