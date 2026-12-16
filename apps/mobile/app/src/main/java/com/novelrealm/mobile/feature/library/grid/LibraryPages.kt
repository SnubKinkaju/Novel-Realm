package com.novelrealm.mobile.feature.library.grid

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.feature.library.pipeline.LibraryDisplay
import com.novelrealm.mobile.feature.library.pipeline.LibraryItem

/**
 * What the pages of the library draw: a page per category of [categories], the novels [itemsOf] gives for it, how
 * they draw, which are [selection], and the search and filters an empty page explains itself by.
 */
internal data class LibraryPages(
    val categories: List<Category>,
    val itemsOf: (Category) -> List<LibraryItem>,
    val display: LibraryDisplay,
    val selection: Set<Long>,
    val searchQuery: String? = null,
    val hasActiveFilters: Boolean = false,
)

/** What a page of the library reports: a tap or a long press on a novel, its resume button, the global search. */
internal sealed interface LibraryPageEvent {
    data class Press(val category: Category, val novelId: Long) : LibraryPageEvent

    data class Hold(val category: Category, val novelId: Long) : LibraryPageEvent

    data class Resume(val novelId: Long) : LibraryPageEvent

    data object GlobalSearch : LibraryPageEvent
}
