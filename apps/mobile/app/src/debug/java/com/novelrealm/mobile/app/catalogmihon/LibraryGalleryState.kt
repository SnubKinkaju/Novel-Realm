// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.catalogmihon

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.app.shell.ShellNavigationBar
import com.novelrealm.mobile.app.shell.TopLevelDestination
import com.novelrealm.mobile.core.designsystem.appbar.AppBarTitle
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.appbar.SelectionAppBar
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand
import com.novelrealm.mobile.core.designsystem.settingsitem.FilterChoice
import com.novelrealm.mobile.core.designsystem.tabs.CountedTab
import com.novelrealm.mobile.core.designsystem.tabs.ScrollableTabRow
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import java.io.Serializable

private val GalleryAccount = AvatarIdentity(1, "Camille", null)

internal val LibraryGallery = CatalogFamily("Grille de bibliothèque", "mihon-library", page = { this.LibraryPage(it) })
internal val DenseGallery = CatalogFamily("Grille dense", "mihon-dense", page = {
    this.LibraryPage(it, LibraryGalleryState(columns = 3, showTabs = false))
})

internal val FilterGallery = CatalogFamily("Filtre, tri et affichage", "mihon-sheet", page = {
    this.LibraryPage(it, LibraryGalleryState(sheet = true))
})

internal val SelectionGallery = CatalogFamily("Sélection de romans", "mihon-selection", page = {
    this.LibraryPage(it, LibraryGalleryState(selection = listOf(0, 1)))
})

private const val FOLLOWED_BOOKS = 3

internal data class LibraryGalleryState(
    val query: String? = null,
    val selection: List<Int> = emptyList(),
    val read: List<Int> = emptyList(),
    val sheet: Boolean = false,
    val shelf: Int = 0,
    val comfortable: Boolean = false,
    val descending: Boolean = false,
    val sortBy: Int = 0,
    val columns: Int = 2,
    val showTabs: Boolean = true,
    val filter: FilterChoice = FilterChoice.Any,
    val detail: Int? = null,
    val destination: TopLevelDestination = TopLevelDestination.Library,
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }

    val selecting get() = selection.isNotEmpty()

    fun toggle(id: Int) = copy(selection = if (id in selection) selection - id else selection + id)

    fun open(id: Int) = if (selecting) toggle(id) else copy(detail = id)

    fun sort(index: Int) = copy(sortBy = index, descending = sortBy == index && !descending)

    fun markRead() = copy(read = (read + selection).distinct(), selection = emptyList())

    fun books(): List<GalleryBook> {
        val sorted = galleryBooks.filter { matches(it) }.sortedWith(
            if (sortBy == 0) compareBy { it.title } else compareBy { it.id },
        )

        return if (descending) sorted.reversed() else sorted
    }

    private fun matches(book: GalleryBook) =
        book.title.contains(query.orEmpty(), ignoreCase = true) && (shelf == 0 || book.id < FOLLOWED_BOOKS) &&
            (filter == FilterChoice.Any || (book.id !in read) == (filter == FilterChoice.Include))
}

@Composable
private fun NrAppearance.LibraryPage(close: () -> Unit, initial: LibraryGalleryState = LibraryGalleryState()) {
    val appearance = this

    var state by rememberSaveable { mutableStateOf(initial) }
    val home = { state = state.copy(destination = TopLevelDestination.Library, detail = null) }
    val detail = state.detail

    when {
        detail != null -> ChapterGalleryPage(home, galleryBooks[detail].title, owner = appearance)
        state.destination == TopLevelDestination.Feed -> StatesGalleryPage(home, feed = true, owner = appearance)
        state.destination == TopLevelDestination.Explore -> StatesGalleryPage(home, owner = appearance)
        state.destination == TopLevelDestination.Recents -> ChapterGalleryPage(home, "Récents", owner = appearance)
        state.destination == TopLevelDestination.Profile -> PreferenceGalleryPage(home)
        else -> LibraryGridPage(state, { state = it }, close)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryGridPage(state: LibraryGalleryState, change: (LibraryGalleryState) -> Unit, close: () -> Unit) {
    val clear = { change(state.copy(selection = emptyList())) }
    BackHandler(state.selecting, onBack = clear)
    Scaffold(bars = ScaffoldBars(topBar = { behavior ->
        if (state.selecting) SelectionAppBar(state.selection.size, clear)
        else SearchToolbar(state.query, { change(state.copy(query = it)) }, options = SearchToolbarOptions(
            titleContent = { AppBarTitle("Bibliothèque") }, scrollBehavior = behavior, actions = { GalleryOptions({
            change(state.copy(sheet = true)) }, close) }))
    }, bottomBar = {
        if (state.selecting) SelectionActionBar(true, listOf(SelectionCommand("Marquer comme lu", Icons.Rounded.Check,
            { change(state.markRead()) })))
        else Box(Modifier.navigationBarsPadding()) {
            ShellNavigationBar(state.destination, GalleryAccount) { change(state.copy(destination = it)) }
        }
    })) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.showTabs) ScrollableTabRow(
                listOf(CountedTab("Tous", galleryBooks.size), CountedTab("À suivre", FOLLOWED_BOOKS)),
                state.shelf, { change(state.copy(shelf = it)) },
            )

            GalleryGrid(state, change)
        }
    }

    if (state.sheet) GallerySheet(state, change)
}

@Composable
private fun RowScope.GalleryOptions(filter: () -> Unit, close: () -> Unit) {
    var menu by rememberSaveable { mutableStateOf(false) }
    IconButton(filter) { Icon(Icons.Rounded.FilterList, "Filtres") }
    androidx.compose.foundation.layout.Box {
        IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, "Autres options") }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text("Catalogue") }, { menu = false; close() })
        }
    }
}
