package com.novelrealm.baselineprofile.screen

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.EXPLORE_TAB
import com.novelrealm.baselineprofile.journey.LIBRARY_TAB
import com.novelrealm.baselineprofile.journey.SEED_LAST_READ
import com.novelrealm.baselineprofile.journey.SEED_NOVEL
import com.novelrealm.baselineprofile.journey.SEED_SHELF
import com.novelrealm.baselineprofile.journey.SOURCES_TAB
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.findInRow
import com.novelrealm.baselineprofile.journey.mainScrollable
import com.novelrealm.baselineprofile.journey.pollOnScreen
import com.novelrealm.baselineprofile.journey.tab
import java.util.regex.Pattern

// The library, the novel page, the reader and History on the library of the seed (journey/SignIn.kt): its novels are
// "Seed novel N" on the shelves "Seed 1" to "Seed 5", and its chapter texts are sentences of a made-up story.
private val RECENTS_TAB = By.text("Récents")
private val HISTORY_PAGE = By.text("Historique")
private val MIGRATE_TAB = By.text("Migrer")
private val SEED_SHELVES = By.hasDescendant(By.text(SEED_SHELF)).hasDescendant(By.text("Seed 2"))
private val RESUME = By.text(Pattern.compile("Commencer|Reprendre.*"))
private val SEED_TEXT = By.textContains("caravan")
private val SEED_SOURCE = By.text(Pattern.compile("seed", Pattern.CASE_INSENSITIVE))

private const val GRID_FLINGS = 3
private const val CHAPTER_FLINGS = 3
private const val TEXT_FLINGS = 2

/** The cover of [title] in the library, its title under it, rather than the same words in a search field. */
private fun libraryCover(title: String): BySelector = By.clazz("android.widget.TextView").text(title)

/** From another tab, opens the library and waits for the shelf of the seed. */
fun UiDevice.openLibrary() {
    clickUntil(SEED_SHELVES, "the library and its shelves") { tab(LIBRARY_TAB) }
}

/** Shows the shelf of [SEED_NOVEL], scrolled down to its cover, wherever the sort of the library puts it. */
fun UiDevice.openSeedShelf() {
    pollOnScreen("the cover of $SEED_NOVEL") {
        findInRow(SEED_SHELVES, By.text(SEED_SHELF))?.click()
        findObject(libraryCover(SEED_NOVEL))
            ?: mainScrollable("the library").scrollUntil(Direction.DOWN, Until.findObject(libraryCover(SEED_NOVEL)))
    }
}

fun UiDevice.scrollLibrary() = flingBoth(GRID_FLINGS) { mainScrollable("the library") }

/** From the shelf of [SEED_NOVEL], opens its novel page and waits for its chapters and its resume button. */
fun UiDevice.openSeedNovel() {
    clickUntil(RESUME, "the novel page of $SEED_NOVEL") { findObject(libraryCover(SEED_NOVEL)) }
}

fun UiDevice.scrollChapters() = flingBoth(CHAPTER_FLINGS) { mainScrollable("the chapters") }

/** From the novel page, opens the reader on the chapter to read next and waits for its text. */
fun UiDevice.resumeNovel() {
    clickUntil(SEED_TEXT, "the text of the chapter") { findObject(RESUME) }
}

/** Scrolls the text of the chapter a little, never to its end, which would finish the chapter the journeys reopen. */
fun UiDevice.scrollText() = flingBoth(TEXT_FLINGS) { mainScrollable("the text of the chapter") }

/** From another tab, opens the Recents tab on its History page and waits for the novel read last. */
fun UiDevice.openHistory() {
    clickUntil(HISTORY_PAGE, "the Récents tab") { tab(RECENTS_TAB) }
    clickUntil(By.text(SEED_LAST_READ), "the history") { findObject(HISTORY_PAGE) }
}

/** From History, resumes the novel read last and waits for its text. */
fun UiDevice.resumeFromHistory() {
    clickUntil(SEED_TEXT, "the text of the chapter") { findObject(By.text(SEED_LAST_READ)) }
}

/** Opens the Migrer tab of Explorer and waits for the source of the seed among the sources of the library. */
fun UiDevice.openMigrate() {
    clickUntil(SOURCES_TAB, "the Explorer tab") { tab(EXPLORE_TAB) }
    clickUntil(SEED_SOURCE, "the sources of the library") { findObject(MIGRATE_TAB) }
}
