package com.novelrealm.baselineprofile.screen

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.CONTENT_TIMEOUT_MS
import com.novelrealm.baselineprofile.journey.LIBRARY_TAB
import com.novelrealm.baselineprofile.journey.READER_NOVEL
import com.novelrealm.baselineprofile.journey.TEXT_FIELD
import com.novelrealm.baselineprofile.journey.await
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.backTo
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.mainScrollable
import com.novelrealm.baselineprofile.journey.retrying
import com.novelrealm.baselineprofile.journey.tab
import java.util.regex.Pattern

internal val SELECTION_EXIT: BySelector = By.desc("Quitter la sélection")
internal val SELECT_ALL: BySelector = By.desc("Tout sélectionner")

private val LIBRARY_OPTIONS = By.desc("Filtre")
private val MORE_OPTIONS = By.desc("Plus d’options")
private val SORT_TAB = By.text("Tri")
private val EDIT_SHELVES = By.text("Modifier les catégories")
private val ADD_SHELF = By.desc("Ajouter")
private val RENAME_SHELF = By.desc("Renommer la catégorie")
private val CANCEL = By.text("Annuler")
private val RECENTS_TAB = By.text("Récents")
private val HISTORY_TAB = By.text("Historique")
private val HISTORY_COVER = By.desc(Pattern.compile("Couverture de .*"))
private val SEARCH = By.desc("Rechercher")
private val CLEAR_HISTORY = By.desc("Effacer l’historique")

/** The row of the category tabs is the short scrollable at the top of the library, above its tall grid. */
private const val TAB_ROW_SHARE = 8
private const val HISTORY_FLINGS = 2

/**
 * Opens each category tab of the library from its row, then the first again: each tab loads a page of its own. The row
 * is found again for each click, since the pager rebuilds the page under it.
 */
fun UiDevice.browseLibraryTabs() {
    val count = retrying("the tabs of the library") { tabRow()?.findObjects(By.clickable(true))?.size }

    check(count > 1) { "The library shows $count category tab: the account needs a category" }
    ((1 until count) + 0).forEach { index ->
        retrying("the category tab $index") { tabRow()?.findObjects(By.clickable(true))?.getOrNull(index)?.click() }
        waitForIdle()
    }

    awaitLibrary()
}

private fun UiDevice.tabRow(): UiObject2? =
    findObjects(By.scrollable(true)).firstOrNull { it.visibleBounds.height() < displayHeight / TAB_ROW_SHARE }

/**
 * Long-presses the first cover of the library, which selects it and swaps the bottom bar for the actions of the
 * selection, selects every cover, and leaves the selection with back, which brings the bottom bar again.
 */
fun UiDevice.selectInLibrary() {
    retrying("a cover of the library") {
        mainScrollable("the grid of the library").findObject(By.longClickable(true))?.longClick()
    }

    await(SELECTION_EXIT, "the selection of the library")
    check(wait(Until.gone(LIBRARY_TAB), CONTENT_TIMEOUT_MS)) { "The bottom bar stays under the selection" }
    await(SELECT_ALL, "the selection of every cover").click()
    backTo(LIBRARY_TAB, "the bottom bar of the library")
}

/** Opens the sheet of the filters, the sort and the display of the library, and goes through its three tabs. */
fun UiDevice.browseLibraryOptions() {
    clickUntil(SORT_TAB, "the options of the library") { findObject(LIBRARY_OPTIONS) }
    listOf("Tri", "Affichage", "Filtre").forEach { label ->
        await(By.text(label), "the tab $label of the options").click()
        waitForIdle()
    }

    pressBack()
    check(wait(Until.gone(SORT_TAB), CONTENT_TIMEOUT_MS)) { "The options of the library stay open" }
}

/** Opens the categories from the menu, opens the renaming of the first and cancels it, then goes back. */
fun UiDevice.editCategories() {
    clickUntil(EDIT_SHELVES, "the menu of the library") { findObject(MORE_OPTIONS) }
    clickUntil(ADD_SHELF, "the categories") { findObject(EDIT_SHELVES) }
    clickUntil(CANCEL, "the renaming of a category") { await(RENAME_SHELF, "the list of the categories") }
    findObject(CANCEL).click()
    await(RENAME_SHELF, "the list of the categories after the renaming")
    backTo(LIBRARY_TAB, "the library")
    awaitLibrary()
}

/** Opens the Recents tab, then its history, which lists the chapters read last. */
fun UiDevice.openHistory() {
    clickUntil(HISTORY_TAB, "the Recents tab") { tab(RECENTS_TAB) }
    clickUntil(HISTORY_COVER, "the history") { findObject(HISTORY_TAB) }
}

/** Scrolls the history, then searches it for [READER_NOVEL] and goes back to the whole history. */
fun UiDevice.browseHistory() {
    flingBoth(HISTORY_FLINGS) { mainScrollable("the history") }
    clickUntil(TEXT_FIELD, "the search of the history") { findObject(SEARCH) }.text = READER_NOVEL
    await(By.desc("Couverture de $READER_NOVEL"), "$READER_NOVEL in the history")
    backTo(CLEAR_HISTORY, "the whole history")
}
