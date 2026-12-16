package com.novelrealm.mobile.feature.profile.ownshelf

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.data.novel.NovelCover

/** A cover of a shelf's mosaic, which the image loader fetches as the library's, its custom cover first. */
@Immutable
data class OwnShelfCover(val novelId: Long, val cover: NovelCover?)

/** A category of the member's library as their profile shows it: its name, its count, and its first covers. */
@Immutable
data class OwnShelf(val id: Long, val name: String?, val novelCount: Int, val covers: List<OwnShelfCover>)

@Immutable
data class OwnShelvesUiState(val isLoading: Boolean = true, val shelves: List<OwnShelf> = emptyList())

sealed interface OwnShelvesAction {
    /** The tab is shown: the shelves are read from the library from then on. */
    data object Load : OwnShelvesAction
}
