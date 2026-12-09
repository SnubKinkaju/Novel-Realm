// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmWordmark
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import kotlinx.serialization.Serializable

@Serializable
data object AboutRoute : NavKey

@Serializable
data object LicensesRoute : NavKey

@Serializable
data class LicenseTextRoute(val entry: String) : NavKey

data class LicenseTextNavigation(val onBack: () -> Unit)

/** [onBack] is null beside the list of the settings on a tablet, which has no way back. */
data class AboutNavigation(val onBack: (() -> Unit)?, val onLicenses: () -> Unit, val onCheckUpdate: () -> Unit)

/** [updateStatus] tells what the last "Rechercher une mise à jour" found, under that row. */
@Composable
internal fun AboutScreen(navigation: AboutNavigation, updateStatus: String?, modifier: Modifier = Modifier) {
    PreferenceScaffold(NrTopBarSpec("À propos", navigation.onBack),
        aboutPreferences(navigation.onLicenses, updateStatus, navigation.onCheckUpdate), modifier)
}

internal fun aboutSearchScreen(): List<Preference> = aboutPreferences({}, null) {}

private val LogoPadding = 56.dp

/** Mihon's About: the logo centred over a divider, the version, then the licences of what the app is built with. */
internal fun aboutPreferences(onLicenses: () -> Unit, updateStatus: String?, onCheckUpdate: () -> Unit):
    List<Preference> = listOf(
    Preference.Custom("NovelRealm") { LogoHeader() },
    Preference.Text("Version", PreferenceOptions(BuildConfig.VERSION_NAME)),
    Preference.Text("Rechercher une mise à jour", PreferenceOptions(updateStatus), onClick = onCheckUpdate),
    Preference.Text("Licences open source", onClick = onLicenses),
)

/** Mihon's LogoHeader, with the wordmark in place of the icon. */
@Composable
private fun LogoHeader() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        NovelRealmWordmark(Modifier.padding(vertical = LogoPadding))
        HorizontalDivider()
    }
}
