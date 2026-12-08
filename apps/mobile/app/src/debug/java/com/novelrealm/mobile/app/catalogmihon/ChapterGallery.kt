// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.catalogmihon

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.ActionButton
import com.novelrealm.mobile.core.designsystem.button.ScrollFloatingActionButton
import com.novelrealm.mobile.core.designsystem.row.ListGroupHeader
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.scroll.FastScrollerOptions
import com.novelrealm.mobile.core.designsystem.scroll.VerticalFastScroller
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val CHAPTER_COUNT = 40

internal val ChapterGallery = CatalogFamily("Actions et défilement", "mihon-detail", page = { ChapterGalleryPage(it,
    owner = this@CatalogFamily) })

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChapterGalleryPage(close: () -> Unit, title: String = "Les Marées d’Ardent", owner: NrAppearance =
    materialAppearance()) {
    var favorite by rememberSaveable { mutableStateOf(false) }
    var chapter by rememberSaveable { mutableStateOf<Int?>(null) }
    val back = { if (chapter == null) close() else chapter = null }
    BackHandler(onBack = back)

    val state = rememberLazyListState()
    Scaffold(bars = ScaffoldBars(topBar = { behavior ->
        AppBar(chapter?.let { "Chapitre $it" } ?: title, options = AppBarOptions(navigateUp = back, scrollBehavior =
            behavior))
    }, floatingActionButton = {
            if (chapter == null) ScrollFloatingActionButton("Reprendre", Icons.Rounded.PlayArrow, { chapter = 1 },
                state)
        })) { padding ->

        if (chapter != null) {
            Text("La mer s’était retirée pendant la nuit.", Modifier.padding(padding))
        } else {
            VerticalFastScroller(state, FastScrollerOptions(topContentPadding = padding.calculateTopPadding(),
                bottomContentPadding = padding.calculateBottomPadding()), Modifier.fillMaxSize()) {
                LazyColumn(state = state, contentPadding = padding) {
                    item { ChapterFavorite(favorite) { favorite = !favorite } }
                    item { ListGroupHeader("40 chapitres") }
                    items(CHAPTER_COUNT) { index ->
                        val number = CHAPTER_COUNT - index
                        owner.NrListRow(NrRowSpec("Chapitre $number", title, onClick = { chapter = number }))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterFavorite(favorite: Boolean, toggle: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        ActionButton(if (favorite) "En bibliothèque" else "Bibliothèque",
            if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                toggle)
    }
}
