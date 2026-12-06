package com.novelrealm.mobile.feature.quote.gallery.viewer

import android.net.Uri

internal sealed interface GalleryAction {
    /** The item at [index] is shown, in a box [width] pixels wide. */
    data class Show(val index: Int, val width: Int) : GalleryAction

    /**
     * The viewer is laid out, [width] pixels wide: on its return from La Forge, which disposed of it, or at a new
     * width, the cards print again, as a design may have changed.
     */
    data class Refresh(val width: Int) : GalleryAction
    data class Run(val command: GalleryCommand) : GalleryAction

    /** The file the member chose to save the item in, on Android 8 and 9 without the storage permission. */
    data class Document(val uri: Uri?) : GalleryAction
    data object Consumed : GalleryAction
    data object Close : GalleryAction
}
