package com.novelrealm.mobile.feature.explore.extensions

sealed interface ExtensionsAction {

    /** The search of the bar, null once it closes. */
    data class Search(val query: String?) : ExtensionsAction

    data class Add(val key: String) : ExtensionsAction

    /** Mihon's long press of an installed extension: the site is removed at once, as from its details. */
    data class Remove(val key: String) : ExtensionsAction

    data object Refresh : ExtensionsAction

    data class NoticeShown(val id: String) : ExtensionsAction
}
