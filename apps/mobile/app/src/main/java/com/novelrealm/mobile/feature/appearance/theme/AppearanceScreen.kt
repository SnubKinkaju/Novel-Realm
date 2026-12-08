// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.appearance.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.date.CalendarDateFormat
import com.novelrealm.mobile.core.ui.date.rememberLocalDay
import com.novelrealm.mobile.core.ui.date.systemDateFormatter
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import java.time.LocalDate

@Composable
fun AppearanceScreen(navigation: AppearanceNavigation, modifier: Modifier = Modifier,
    viewModel: AppearanceViewModel = viewModel(factory = AppearanceViewModel.Factory),
    appearance: NrAppearance = materialAppearance()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    appearance.AppearanceContent(state, viewModel::onAction, navigation.onBack, modifier)
}

/** The screen on a [state] the caller holds, as the catalog of the themes in the debug build draws it. */
@Composable
internal fun NrAppearance.AppearanceContent(state: AppearanceUiState, change: (AppearanceAction) -> Unit,
    onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    PreferenceScaffold(NrTopBarSpec("Apparence", onBack),
        appearancePreferences(state, change, this, dateFormats(state.exampleDay)), modifier)
}

@Composable
internal fun appearanceSearchScreen(
    viewModel: AppearanceViewModel = viewModel(factory = AppearanceViewModel.Factory),
): List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    return appearancePreferences(state, viewModel::onAction, materialAppearance(), dateFormats())
}

/** Mihon's appearance: the theme, then the display, here the format of the dates, each shown on today. */
internal fun appearancePreferences(state: AppearanceUiState, change: (AppearanceAction) -> Unit,
    appearance: NrAppearance, dateFormats: Map<CalendarDateFormat, String>): List<Preference> = listOf(
    themePreferences(state, change, appearance),
    Preference.Group("Affichage", listOf(
        Preference.Choice("Format de date", state.calendarFormat, dateFormats,
            { change(AppearanceAction.SelectDateFormat(it)) }),
    )),
)

@Composable
private fun dateFormats(day: LocalDate? = null): Map<CalendarDateFormat, String> {
    val system = systemDateFormatter()
    val today = rememberLocalDay().date.let { day ?: it }

    return CalendarDateFormat.entries.associateWith { format ->
        val example = today.format(format.formatter(system))

        if (format == CalendarDateFormat.SYSTEM) "Système · $example" else example
    }
}
