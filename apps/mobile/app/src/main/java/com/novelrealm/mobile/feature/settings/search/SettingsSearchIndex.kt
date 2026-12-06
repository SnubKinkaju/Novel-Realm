// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.search

import com.novelrealm.mobile.core.designsystem.choice.foldSearchText
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.preferencescreen.preferenceKey
import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation.Page

private const val MAX_RESULTS = 10
private const val BREADCRUMB = " > "

/** A screen of settings as the search reads it: [path] heads the breadcrumbs of what it finds there. */
internal data class SettingsSection(val page: Page, val path: String, val preferences: List<Preference>)

/** A setting the search can find; [key] names the row the screen highlights once opened. */
internal data class SettingsSearchResult(val page: Page, val title: String, val breadcrumbs: String,
    val text: String, val key: String = title)

/** Every setting the screens show, a group by its header and a row by its title and subtitle; notes are left out. */
internal fun settingsIndex(sections: List<SettingsSection>): List<SettingsSearchResult> = sections.flatMap { section ->
    section.preferences.filter { it.visible && it.title.isNotBlank() }.flatMap { preference ->
        when (preference) {
            is Preference.Group -> listOf(section.result(preference.title, preference.title, null)) +
                preference.items.searchable().map { section.result(it.title, it.text(), preference.title) }
            is Preference.Item -> listOf(preference).searchable().map { section.result(it.title, it.text(), null) }
        }
    }
}

/** Mihon's search: the first ten settings holding every word of [query], whatever the case or the accents. */
internal fun List<SettingsSearchResult>.search(query: String): List<SettingsSearchResult> {
    val words = query.normalized().split(' ').filter(String::isNotBlank)

    return if (words.isEmpty()) emptyList() else filter { result -> words.all { it in result.text } }.take(MAX_RESULTS)
}

private fun List<Preference.Item>.searchable() =
    filter { it.visible && it.title.isNotBlank() && it !is Preference.Info }

private fun Preference.Item.text() = listOfNotNull(title, subtitle).joinToString(" ")

private fun SettingsSection.result(title: String, text: String, group: String?) = SettingsSearchResult(page, title,
    listOfNotNull(path, group).joinToString(BREADCRUMB), text.normalized(), preferenceKey(group, title))

/** « Wi-Fi » is found by « wifi », and a typed apostrophe matches the typographic one of the labels. */
private fun String.normalized() = foldSearchText().replace('’', '\'').replace("-", "")
