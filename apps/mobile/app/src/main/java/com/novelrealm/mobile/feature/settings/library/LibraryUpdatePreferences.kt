// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.library

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.refresh.DeviceRestriction
import com.novelrealm.mobile.core.data.library.refresh.EntryRestriction
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettings
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencedialog.TriStateList
import com.novelrealm.mobile.core.designsystem.preferencedialog.TriStateListPreferenceWidget
import com.novelrealm.mobile.core.designsystem.preferencedialog.TriStateSelection
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.text.UiText

/** The shelf of the novels on none, as the update counts it. */
private const val NO_SHELF = 0L

// In the order of LibraryUpdateSettings.INTERVALS: off, 12 hours, daily, 2 days, 3 days, weekly.
private val INTERVAL_LABELS = LibraryUpdateSettings.INTERVALS.zip(listOf(
    R.string.settings_library_update_off_label,
    R.string.settings_library_update_12_hours_label,
    R.string.settings_library_update_daily_label,
    R.string.settings_library_update_2_days_label,
    R.string.settings_library_update_3_days_label,
    R.string.settings_library_update_weekly_label,
)).toMap()

private val DEVICE_LABELS = mapOf(
    DeviceRestriction.ONLY_ON_WIFI.key to R.string.settings_library_update_wifi_label,
    DeviceRestriction.NETWORK_NOT_METERED.key to R.string.settings_library_update_unmetered_label,
    DeviceRestriction.CHARGING.key to R.string.settings_library_update_charging_label,
)

private val ENTRY_LABELS = mapOf(
    EntryRestriction.HAS_UNREAD.key to R.string.settings_library_update_skip_unread_label,
    EntryRestriction.NOT_STARTED.key to R.string.settings_library_update_skip_unstarted_label,
    EntryRestriction.COMPLETED.key to R.string.settings_library_update_skip_completed_label,
    EntryRestriction.OUTSIDE_RELEASE_PERIOD.key to R.string.settings_library_update_predict_label,
)

/**
 * Mihon's « Global update » group: how often the library updates itself and on what device, which shelves it reads,
 * whether it refreshes the details, and the novels the smart update skips. The automatic update is off until chosen.
 */
internal fun libraryUpdatePreferences(state: LibrarySettingsUiState, label: (UiText) -> String,
    onAction: (LibrarySettingsAction) -> Unit): Preference.Group {
    val settings = state.update
    val text = { id: Int -> label(UiText.Resource(id)) }
    val change = { transform: (LibraryUpdateSettings) -> LibraryUpdateSettings ->
        onAction(LibrarySettingsAction.Update(transform))
    }

    return Preference.Group(text(R.string.settings_library_update_title), listOf(
        Preference.Choice(text(R.string.settings_library_update_interval_label), settings.intervalHours,
            INTERVAL_LABELS.mapValues { text(it.value) }, { hours -> change { it.copy(intervalHours = hours) } }),
        Preference.MultiChoice(text(R.string.settings_library_update_restrictions_label),
            settings.deviceRestrictions.mapTo(HashSet()) { it.key }, DEVICE_LABELS.mapValues { text(it.value) },
            { keys -> change { it.copy(deviceRestrictions = devicesOf(keys)) } }, visible = settings.automatic),
        shelvesPreference(state, label, onAction),
        Preference.Switch(text(R.string.settings_library_update_metadata_label), settings.refreshMetadata,
            { on -> change { it.copy(refreshMetadata = on) } },
            PreferenceOptions(subtitle = text(R.string.settings_library_update_metadata_summary))),
        Preference.MultiChoice(text(R.string.settings_library_update_smart_label),
            settings.entryRestrictions.mapTo(HashSet()) { it.key }, ENTRY_LABELS.mapValues { text(it.value) },
            { keys -> change { it.copy(entryRestrictions = skipsOf(keys)) } }),
    ))
}

private fun shelvesPreference(state: LibrarySettingsUiState, label: (UiText) -> String,
    onAction: (LibrarySettingsAction) -> Unit): Preference.Custom {
    val member = state.account
    val title = label(UiText.Resource(R.string.settings_library_update_shelves_label))
    val shelves = mapOf(NO_SHELF to label(UiText.Resource(R.string.library_default_shelf_label))) +
        state.shelves.associate { it.id to it.name }
    val included = member?.let(state.update::included).orEmpty()
    val excluded = member?.let(state.update::excluded).orEmpty()
    val summary = shelvesSummary(shelves, included, excluded, label)
    val list = TriStateList(shelves.mapKeys { it.key.toString() }, TriStateSelection(
        included.mapTo(HashSet()) { it.toString() }, excluded.mapTo(HashSet()) { it.toString() }),
        label(UiText.Resource(R.string.settings_library_update_shelves_details)))

    return Preference.Custom(title, summary) {
        TriStateListPreferenceWidget(title, list, { chosen ->
            onAction(LibrarySettingsAction.UpdateShelves(chosen.included.ids(), chosen.excluded.ids()))
        }, PreferenceOptions(subtitle = summary, enabled = member != null))
    }
}

/** Mihon's summary of the categories of the update: those included, all or none, then those excluded. */
internal fun shelvesSummary(shelves: Map<Long, String>, included: Set<Long>, excluded: Set<Long>,
    label: (UiText) -> String): String {
    val all = label(UiText.Resource(R.string.settings_library_update_all_shelves_label))
    val none = label(UiText.Resource(R.string.settings_library_update_no_shelf_label))
    val includedNames = shelves.filterKeys { it in included }.values
    val excludedNames = shelves.filterKeys { it in excluded }.values
    val includedText = when {
        includedNames.isEmpty() -> if (excludedNames.size == shelves.size) none else all
        includedNames.size == shelves.size -> all
        else -> includedNames.joinToString()
    }

    val excludedText = when {
        excludedNames.isEmpty() -> none
        excludedNames.size == shelves.size -> all
        else -> excludedNames.joinToString()
    }

    return label(UiText.Resource(R.string.settings_library_update_include_summary, listOf(includedText))) + "\n" +
        label(UiText.Resource(R.string.settings_library_update_exclude_summary, listOf(excludedText)))
}

private fun devicesOf(keys: Set<String>) = DeviceRestriction.entries.filterTo(HashSet()) { it.key in keys }

private fun skipsOf(keys: Set<String>) = EntryRestriction.entries.filterTo(HashSet()) { it.key in keys }

private fun Set<String>.ids(): Set<Long> = mapNotNullTo(HashSet()) { it.toLongOrNull() }
