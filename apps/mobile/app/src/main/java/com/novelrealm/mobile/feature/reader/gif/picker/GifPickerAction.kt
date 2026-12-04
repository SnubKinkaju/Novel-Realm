package com.novelrealm.mobile.feature.reader.gif.picker

import com.novelrealm.client.model.GifResponse

sealed interface GifPickerAction {
    /** Starts afresh on the trending GIFs, at each opening. */
    data object Open : GifPickerAction

    data class ChangeQuery(val query: String) : GifPickerAction

    data class ShowFavorites(val visible: Boolean) : GifPickerAction

    data object LoadMore : GifPickerAction

    data class ToggleFavorite(val gif: GifResponse) : GifPickerAction

    /** Hands the GIF to the composer that opened the picker. */
    data class Pick(val gif: GifResponse) : GifPickerAction

    data object Close : GifPickerAction
}
