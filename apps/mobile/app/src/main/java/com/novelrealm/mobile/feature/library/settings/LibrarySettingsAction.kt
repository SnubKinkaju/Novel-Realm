package com.novelrealm.mobile.feature.library.settings

import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.core.preference.library.LibrarySort

/** A filter of the library's sheet, each kept in its own preference. */
enum class LibraryFilter { Downloaded, Unread, Started, Bookmarked, Completed, IntervalCustom }

/** A check box of the display page of the library's sheet, each kept in its own preference. */
enum class LibraryDisplayOption {
    DownloadBadge, UnreadBadge, LanguageBadge, ContinueButton, CategoryTabs, CategoryCount,
}

sealed interface LibrarySettingsAction {
    data class ToggleFilter(val filter: LibraryFilter) : LibrarySettingsAction

    /** The order of the category [categoryId], or of the whole library when the categories share theirs. */
    data class SetSort(val categoryId: Long?, val type: LibrarySort.Type, val direction: LibrarySort.Direction) :
        LibrarySettingsAction

    data class SetDisplayMode(val mode: LibraryDisplayMode) : LibrarySettingsAction

    data class SetColumns(val landscape: Boolean, val columns: Int) : LibrarySettingsAction

    data class Toggle(val option: LibraryDisplayOption) : LibrarySettingsAction
}
