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
    PreferenceScaffold(NrTopBarSpec("Avancé", onBack), advancedPreferences(backgroundActivity()), modifier)
}

@Composable
internal fun advancedSearchScreen(): List<Preference> = advancedPreferences(backgroundActivity())

internal fun advancedPreferences(background: BackgroundActivity): List<Preference> = listOf(
    Preference.Group("Activité en arrière-plan", listOf(
        Preference.Text("Désactiver l’optimisation de la batterie", PreferenceOptions(
            if (background.optimized) "Facilite les téléchargements et les notifications en arrière-plan"
            else "Déjà désactivée pour NovelRealm"), onClick = background.onBattery),
        Preference.Text("Restrictions des fabricants", PreferenceOptions(
            "Certains fabricants arrêtent les applications en arrière-plan : le site Don’t kill my app! explique " +
                "comment l’éviter"), onClick = background.onHelp),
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
