package com.novelrealm.mobile.app.catalogcontrols

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.app.catalogbooks.CATALOG_COVER_WIDTH
import com.novelrealm.mobile.app.catalogbooks.CatalogBookDetail
import com.novelrealm.mobile.app.catalogbooks.catalogCard
import com.novelrealm.mobile.app.catalogscenes.books
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.previewmenu.NrPreviewEvents
import com.novelrealm.mobile.core.designsystem.previewmenu.NrPreviewMenu
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.novel.NovelCover

internal val MenuFamily = CatalogFamily("Menus", "menus", page = { this.MenuExample(it) })

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NrAppearance.MenuExample(close: () -> Unit) {
    val appearance = this

    var preview by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf(false) }
    val book = catalogCard(books.first())
    val back = if (opened) ({ opened = false }) else close
    BackHandler(onBack = back)

    val command = if (saved) "Retirer des favoris" else "Ajouter aux favoris"

    if (opened) {
        appearance.CatalogBookDetail(book, back)

        return
    }

    NrScreen(NrFrame.Detail()) { padding ->
        Column(Modifier.padding(padding)) {
            AppBar("Mes étagères", options = AppBarOptions(navigateUp = close, actions = { appearance.SortMenu() },
                windowInsets = WindowInsets(0)))

            val action = NrMenuItemSpec(command, { saved = !saved }, Icons.Outlined.BookmarkAdd)

            appearance.NrPreviewMenu(NrMenuSpec(preview, listOf(action), "Actions du roman", preview = {
                NrText(NrTextRole.Item, book.title, Modifier.padding(NrSpace.lg))
            }), NrPreviewEvents({ opened = true }, { preview = true }, { preview = false }),
                Modifier.fillMaxWidth(CATALOG_COVER_WIDTH).padding(horizontal = NrSpace.lg)) {
                appearance.NovelCover(book.coverUrl, book.title, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun NrAppearance.SortMenu() {
    val appearance = this

    var sort by rememberSaveable { mutableStateOf("Ajout récent") }
    var menu by rememberSaveable { mutableStateOf(false) }
    val options = listOf("Ajout récent", "Titre", "Non lus").map { label ->
        NrMenuItemSpec(label, { sort = label }, checked = sort == label)
    }

    appearance.NrMenu(NrMenuSpec(menu, options, "Trier les romans"), { menu = false }) {
        NrIconButton(NrIconButtonSpec("Trier les romans", Icons.AutoMirrored.Outlined.Sort), { menu = true }, owner =
            appearance)
    }
}
