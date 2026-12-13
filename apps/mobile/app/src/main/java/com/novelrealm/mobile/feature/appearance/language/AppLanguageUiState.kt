package com.novelrealm.mobile.feature.appearance.language

import java.util.Locale

/** The languages of the app, and the member's choice among them: null for the system's language. */
data class AppLanguageUiState(val languages: List<String>, val chosen: String?)

/** How a language reads in the list: its name in itself, and under it its name in [current], when they differ. */
data class LanguageName(val own: String, val translated: String?)

/** As Mihon names each language: « Français » for every member, and « French » under it for an English one. */
fun languageName(tag: String, current: Locale): LanguageName {
    val locale = Locale.forLanguageTag(tag)
    val own = locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
    val translated = locale.getDisplayName(current).replaceFirstChar { it.titlecase(current) }

    return LanguageName(own, translated.takeUnless { it == own })
}
