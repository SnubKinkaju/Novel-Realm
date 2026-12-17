package com.novelrealm.mobile.feature.explore.languages

import com.novelrealm.mobile.core.data.source.definition.ContentRating

sealed interface LanguageFilterAction {

    data class ToggleRating(val rating: ContentRating) : LanguageFilterAction

    data object ToggleHideInLibrary : LanguageFilterAction

    data class ToggleLanguage(val language: String) : LanguageFilterAction

    data class ToggleSource(val sourceId: Long) : LanguageFilterAction
}
