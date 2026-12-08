// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.catalogmihon

import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.designsystem.grid.GridArtwork
import com.novelrealm.mobile.core.designsystem.grid.CoverBadges
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.badge.Badge
import com.novelrealm.mobile.core.designsystem.grid.ComfortableGridItem
import com.novelrealm.mobile.core.designsystem.grid.CompactGridItem
import com.novelrealm.mobile.core.designsystem.grid.LazyLibraryGrid
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen

internal data class GalleryBook(val id: Int, val title: String, val art: Int, val count: Int)

internal val galleryBooks = listOf(
    GalleryBook(0, "Le Palais des cendres", R.drawable.catalog_palace, 45),
    GalleryBook(1, "La Forêt des veilleurs", R.drawable.catalog_forest, 12),
    GalleryBook(2, "L’Atlas des ombres", R.drawable.catalog_atlas, 8),
    GalleryBook(3, "La Cité de verre", R.drawable.catalog_city, 26),
    GalleryBook(4, "Les Marées d’Ardent", R.drawable.catalog_sea, 38),
    GalleryBook(5, "Le Sommet rouge", R.drawable.catalog_mountain, 6),
    GalleryBook(6, "La Grande Vague", R.drawable.catalog_wave, 14),
)

@Composable
internal fun GalleryGrid(state: LibraryGalleryState, change: (LibraryGalleryState) -> Unit) {
    val books = state.books()

    if (books.isEmpty()) {
        EmptyScreen("Aucun roman")

        return
    }

    LazyLibraryGrid(state.columns) {
        items(books, key = { it.id }) { book -> GalleryCover(book, state, change) }
    }
}

@Composable
private fun GalleryCover(book: GalleryBook, state: LibraryGalleryState, change: (LibraryGalleryState) -> Unit) {
    val cover: @Composable BoxScope.() -> Unit = {
        Image(painterResource(book.art), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    val badge: @Composable RowScope.() -> Unit = { if (book.id !in state.read) Badge(book.count.toString()) }
    val open = { change(state.open(book.id)) }
    val select = { change(state.toggle(book.id)) }

    if (state.comfortable) {
        ComfortableGridItem(GridArtwork(cover = cover, title = book.title, badges = CoverBadges(badge)),
            GridSelection(book.id in state.selection, open, select))
    } else {
        CompactGridItem(GridArtwork(cover = cover, title = book.title, badges = CoverBadges(badge)),
            GridSelection(book.id in state.selection, open, select))
    }
}
