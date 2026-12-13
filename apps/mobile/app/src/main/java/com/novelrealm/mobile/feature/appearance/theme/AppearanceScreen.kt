// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.appearance.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.date.CalendarDateFormat
import com.novelrealm.mobile.core.ui.date.rememberLocalDay
import com.novelrealm.mobile.core.ui.date.systemDateFormatter
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import com.novelrealm.mobile.feature.appearance.language.languageName
import java.time.LocalDate

@Composable
fun AppearanceScreen(navigation: AppearanceNavigation, modifier: Modifier = Modifier,
    viewModel: AppearanceViewModel = viewModel(factory = AppearanceViewModel.Factory),
    appearance: NrAppearance = materialAppearance()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    appearance.AppearanceContent(state, viewModel::onAction, navigation, modifier)
}

/** The screen on a [state] the caller holds, as the catalog of the themes in the debug build draws it. */
@Composable
internal fun NrAppearance.AppearanceContent(state: AppearanceUiState, change: (AppearanceAction) -> Unit,
    navigation: AppearanceNavigation, modifier: Modifier = Modifier) {
    PreferenceScaffold(NrTopBarSpec(stringResource(R.string.appearance_title), navigation.onBack),
        appearancePreferences(state, change, this, DisplayRows(dateFormats(state.exampleDay),
            languagePreference(navigation.onLanguage))), modifier)
}

@Composable
internal fun appearanceSearchScreen(
    viewModel: AppearanceViewModel = viewModel(factory = AppearanceViewModel.Factory),
): List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    return appearancePreferences(state, viewModel::onAction, materialAppearance(),
        DisplayRows(dateFormats(), languagePreference(null)))
}

internal data class DisplayRows(val dateFormats: Map<CalendarDateFormat, String>, val language: Preference.Item)

/** Mihon's appearance: the theme, then the display, here the format of the dates, each shown on today. */
@Composable
internal fun appearancePreferences(state: AppearanceUiState, change: (AppearanceAction) -> Unit,
    appearance: NrAppearance, display: DisplayRows): List<Preference> = listOf(
    themePreferences(state, change, appearance),
    Preference.Group(stringResource(R.string.appearance_display_title), listOf(
        display.language,
        Preference.Choice(stringResource(R.string.appearance_date_format_label), state.calendarFormat,
            display.dateFormats, { change(AppearanceAction.SelectDateFormat(it)) }),
    )),
)

/**
 * Mihon's « App language », the first row of the display group, under the language the app shows. Debug builds only
 * until the English is complete.
 */
@Composable
private fun languagePreference(onClick: (() -> Unit)?): Preference.Item {
    val current = LocalConfiguration.current.locales[0]

    return Preference.Text(stringResource(R.string.appearance_language_title),
        PreferenceOptions(subtitle = languageName(current.language, current).own), BuildConfig.DEBUG, onClick)
}

@Composable
private fun dateFormats(day: LocalDate? = null): Map<CalendarDateFormat, String> {
    val system = systemDateFormatter()
    val today = rememberLocalDay().date.let { day ?: it }
    val systemExample = today.format(CalendarDateFormat.SYSTEM.formatter(system))
    val systemLabel = stringResource(R.string.appearance_system_value, systemExample)

    return CalendarDateFormat.entries.associateWith { format ->
        val example = today.format(format.formatter(system))

        if (format == CalendarDateFormat.SYSTEM) systemLabel else example
    }
}
