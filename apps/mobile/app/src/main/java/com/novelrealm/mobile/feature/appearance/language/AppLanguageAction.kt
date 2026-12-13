package com.novelrealm.mobile.feature.appearance.language

/** What the member does on the screen: choose a language, null for the system's, or leave it. */
sealed interface AppLanguageAction {
    data class Choose(val tag: String?) : AppLanguageAction

    data object Back : AppLanguageAction
}
