// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.download

import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.mobile.core.data.download.DownloadedFilter

/**
 * The downloads as the library shows them: the count of downloaded chapters by novel, for the badge of the covers,
 * the « Téléchargés » filter, and the « Téléchargés uniquement » mode, which forces the filter on as Mihon does.
 */
data class LibraryDownloadUiState(
    val counts: Map<Long, Int> = emptyMap(),
    val filter: DownloadedFilter = DownloadedFilter.ANY,
    val downloadedOnly: Boolean = false,
) {
    val effectiveFilter: DownloadedFilter get() = if (downloadedOnly) DownloadedFilter.INCLUDE else filter

    val filtering: Boolean get() = effectiveFilter != DownloadedFilter.ANY

    fun countOf(novelId: Long): Int = counts[novelId] ?: 0

    fun accepts(item: LibraryItemResponse): Boolean {
        val downloaded = countOf(item.novel.id) > 0

        return when (effectiveFilter) {
            DownloadedFilter.ANY -> true
            DownloadedFilter.INCLUDE -> downloaded
            DownloadedFilter.EXCLUDE -> !downloaded
        }
    }

    /** The novels of [items] the grid shows. */
    fun shown(items: List<LibraryItemResponse>): List<LibraryItemResponse> =
        if (filtering) items.filter(::accepts) else items
}
