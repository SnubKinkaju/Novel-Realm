package com.novelrealm.mobile.core.data.source.browse

import com.novelrealm.mobile.core.data.source.filter.FilterList

/** What the browse of a source lists, as Mihon's `BrowseSourceViewModel.Listing`. */
sealed interface SourceListing {

    data object Popular : SourceListing

    data object Latest : SourceListing

    /** A search of [query], blank for the filters alone, with the [filters] the member set. */
    data class Search(val query: String, val filters: FilterList) : SourceListing
}
