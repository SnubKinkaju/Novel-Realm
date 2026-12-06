package com.novelrealm.mobile.feature.library.download

import com.novelrealm.mobile.core.data.download.DownloadedFilter

/** What the library changes of the downloads: the « Téléchargés » filter. */
sealed interface LibraryDownloadAction {

    data class Filter(val filter: DownloadedFilter) : LibraryDownloadAction
}
