package com.novelrealm.baselineprofile.screen

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.CONTENT_TIMEOUT_MS
import com.novelrealm.baselineprofile.journey.EXPLORE_TAB
import com.novelrealm.baselineprofile.journey.NOVEL_RESUME
import com.novelrealm.baselineprofile.journey.READER_NOVEL
import com.novelrealm.baselineprofile.journey.SEARCH_BUTTON
import com.novelrealm.baselineprofile.journey.TEXT_FIELD
import com.novelrealm.baselineprofile.journey.await
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.mainScrollable
import com.novelrealm.baselineprofile.journey.poll
import com.novelrealm.baselineprofile.journey.tab
import java.util.regex.Pattern

/** The genre the filter and the lookup choose, one of [READER_NOVEL]'s: benchmarkGenre, or Fantasy. */
val GENRE: String = InstrumentationRegistry.getArguments().getString("benchmarkGenre") ?: "Fantasy"

private val CATALOG_HEADER = By.text("Populaire")
private val FILTER = By.text("Filtrer")
private val GENRES = By.text("Genres")
private val RESET = By.text("Réinitialiser")
private val ACTIVE_FILTERS = By.desc(Pattern.compile("\\d+ filtres? actifs?"))
private val NOVELS_TAB = By.text("Romans")
private val READERS_TAB = By.text("Lecteurs")
private val SEARCH_CHIP_MENU = By.text("Copier dans le presse-papiers")
private val LOOKUP_SEARCH = By.text("Rechercher")

private const val CATALOG_FLINGS = 3

/** The title of a cover, not the clickable title of a novel page, nor the text of a search field. */
private fun cover(title: String): BySelector = By.clazz("android.widget.TextView").text(title).clickable(false)

/** Opens the Explorer tab and waits for the first cover of its catalog. */
fun UiDevice.openExplore() {
    clickUntil(CATALOG_HEADER, "the Explorer tab") { tab(EXPLORE_TAB) }
    poll("a cover of the catalog") { mainScrollable("the catalog").findObject(By.clickable(true)) }
}

fun UiDevice.scrollCatalog() = flingBoth(CATALOG_FLINGS) { mainScrollable("the catalog") }

/** Searches the catalog for [title] and waits for its cover in the results. */
fun UiDevice.searchCatalog(title: String) {
    clickUntil(TEXT_FIELD, "the search of Explorer") { findObject(SEARCH_BUTTON) }.text = title
    await(cover(title), "$title in the results")
}

/** Searches for [READER_NOVEL], switches to the readers and back to the novels, then leaves the search. */
fun UiDevice.browseSearch() {
    searchCatalog(READER_NOVEL)
    await(READERS_TAB, "the tab of the readers").click()
    check(wait(Until.gone(cover(READER_NOVEL)), CONTENT_TIMEOUT_MS)) { "The search of readers does not open" }
    clickUntil(cover(READER_NOVEL), "$READER_NOVEL in the results again") { findObject(NOVELS_TAB) }
    backTo(CATALOG_HEADER, "the catalog")
}

/** Filters the catalog on [GENRE], scrolls the filtered catalog, then resets the filter. */
fun UiDevice.filterByGenre() {
    clickUntil(GENRES, "the filter of the catalog") { findObject(FILTER) }
    clickUntil(By.text(GENRE), "the genres of the filter") { findObject(GENRES) }.click()
    clickUntil(ACTIVE_FILTERS, "the catalog filtered on $GENRE") { findObject(FILTER) }
    await(By.text(READER_NOVEL), "$READER_NOVEL among the novels of $GENRE")

    // A genre of few novels fits on the screen, and its grid does not scroll.
    if (findObjects(By.scrollable(true)).any { it.visibleBounds.height() > displayHeight / 2 }) scrollCatalog()
    clickUntil(RESET, "the filter again") { findObject(FILTER) }.click()
    findObject(FILTER).click()
    check(wait(Until.gone(ACTIVE_FILTERS), CONTENT_TIMEOUT_MS)) { "The filter on $GENRE stays active" }
}

/** Opens the page of the novel [title] through the search of Explorer. */
fun UiDevice.openNovel(title: String) {
    clickUntil(SEARCH_BUTTON, "the search of Explorer") { tab(EXPLORE_TAB) }
    searchCatalog(title)
    clickUntil(NOVEL_RESUME, "the page of $title") { findObject(cover(title)) }
}

/** From a novel page, looks up the other novels of [GENRE] through its chip, then goes back to the page. */
fun UiDevice.lookUpGenre() {
    clickUntil(SEARCH_CHIP_MENU, "the menu of the chip $GENRE") { findObject(By.text(GENRE)) }
    findObject(LOOKUP_SEARCH).click()
    check(wait(Until.gone(NOVEL_RESUME), CONTENT_TIMEOUT_MS)) { "The lookup of $GENRE does not open" }
    await(By.text(READER_NOVEL), "$READER_NOVEL among the novels of $GENRE")
    backTo(NOVEL_RESUME, "the novel page")
}
