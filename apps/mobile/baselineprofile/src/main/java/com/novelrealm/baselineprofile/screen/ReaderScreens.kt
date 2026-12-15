package com.novelrealm.baselineprofile.screen

import android.graphics.Point
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.CONTENT_TIMEOUT_MS
import com.novelrealm.baselineprofile.journey.READER_TEXT
import com.novelrealm.baselineprofile.journey.await
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.flingMain
import com.novelrealm.baselineprofile.journey.mainScrollable
import com.novelrealm.baselineprofile.journey.openChapter
import com.novelrealm.baselineprofile.journey.poll
import com.novelrealm.baselineprofile.journey.pollOnScreen
import com.novelrealm.baselineprofile.journey.retrying
import java.util.regex.Pattern

/**
 * The novel the discussion journeys open at its first chapter, whose paragraphs carry comments: benchmarkCommentsNovel,
 * or the test novel of the development database.
 */
val COMMENTS_NOVEL: String =
    InstrumentationRegistry.getArguments().getString("benchmarkCommentsNovel") ?: "Les Marées d'Ardent"

private val READER_SETTINGS = By.desc("Réglages de lecture")
private val SETTINGS_TITLE = By.text("Réglages de lecture")
private val CLOSE = By.desc("Fermer")
private val NEXT_CHAPTER = By.desc("Chapitre suivant")
private val PREVIOUS_CHAPTER = By.desc("Chapitre précédent")
private val POSITION = By.text(Pattern.compile("Chapitre \\d+ sur \\d+"))
private val PASSAGE_COMMENTS = By.desc(Pattern.compile("\\d+ commentaires?"))
private val THREAD_TITLE = By.text(Pattern.compile("Commentaires( · \\d+)?"))
private val REPLIES = By.text(Pattern.compile("Afficher \\d+ réponses?"))
private val REPLY = By.desc("Répondre")
private val QUOTE = By.desc("Citer le passage")
private val QUOTE_TOOLBAR = By.desc("Créer une carte")
private val SELECTION_END = By.desc("Fin de la sélection")
private val SELECTION_HANDLE = By.desc(Pattern.compile("(Début|Fin) de la sélection"))

private const val PAGE_FLINGS = 2
private const val SHEET_FLINGS = 2
private const val PRESS_ARRIVAL_MS = 2_000L

/** How far the end of a quote is dragged: about two lines of text. */
private const val HANDLE_DRAG_PX = 200

private const val TOP_FLINGS = 30

/**
 * How far below its top a saved reading stops: a share of the text's height, short of the end of the shortest chapter,
 * which would mark it read and resume at the next one. A fling from there could run past that end.
 */
private const val SAVED_SCROLL = 0.4f

/** The speed of that scroll in pixels per second, slow enough to stop where the finger lifts instead of flinging on. */
private const val SAVED_SCROLL_SPEED = 800

/** The reader saves the position 600 ms after the text stops, and again as it closes. */
private const val POSITION_SAVE_MS = 1_500L

/**
 * Where the account's reading of a novel stands, which decides how its resume bar opens the reader: at the top of a
 * chapter, or at the position where the reading stopped, which the bar shows as a percentage.
 */
enum class ReadingPlace(val resume: BySelector) {
    Top(By.text(Pattern.compile("Commencer|Reprendre ch\\. \\d+"))),
    Saved(By.text(Pattern.compile("Reprendre ch\\. \\d+ · \\d+ %"))),
}

/**
 * From a novel page, places the reading of its resume chapter at [place]: opens it, flings its text to the top, scrolls
 * it a little down for a saved reading, and comes back once the resume bar says so.
 */
fun UiDevice.placeReading(place: ReadingPlace) {
    openChapter()

    var flings = 0

    while (flings < TOP_FLINGS && flingMain("the text of the chapter", Direction.UP)) flings++

    if (place == ReadingPlace.Saved) {
        retrying("a scroll of the text of the chapter") {
            mainScrollable("the text of the chapter").scroll(Direction.DOWN, SAVED_SCROLL, SAVED_SCROLL_SPEED)
        }
    }

    SystemClock.sleep(POSITION_SAVE_MS)
    pressBack()
    pollOnScreen("the resume bar of a reading placed at $place") { findObject(place.resume) }
}

/** Shows the bars of the reader, which a tap on the text toggles. */
private fun UiDevice.showReaderBars() {
    clickUntil(READER_SETTINGS, "the bars of the reader") {
        if (hasObject(READER_SETTINGS)) null else findObject(READER_TEXT)
    }
}

/** The position the bar of the reader shows: « Chapitre 12 sur 40 ». */
private fun UiDevice.position(): String {
    showReaderBars()

    return await(POSITION, "the position in the novel").text
}

/**
 * Turns to the next chapter with the button of the bar, reads a little of it, and turns back; to the previous one
 * first on the last chapter. The account's reading position moves with the other journeys that use it.
 */
fun UiDevice.turnPages() {
    val (chapter, total) = Regex("\\d+").findAll(position()).map { it.value.toInt() }.toList()
    val turns = if (chapter < total) listOf(NEXT_CHAPTER, PREVIOUS_CHAPTER) else listOf(PREVIOUS_CHAPTER, NEXT_CHAPTER)

    turns.forEach { button ->
        val from = position()

        findObject(button).click()
        poll("the chapter after $from") { findObject(POSITION)?.text?.takeIf { it != from } }
        repeat(PAGE_FLINGS) { await(READER_TEXT, "the text of the chapter").fling(Direction.DOWN) }
    }
}

/** Opens the reading settings from the bar, scrolls them, and closes them. */
fun UiDevice.browseSettingsSheet() {
    showReaderBars()
    clickUntil(SETTINGS_TITLE, "the reading settings") { findObject(READER_SETTINGS) }
    flingDown(SHEET_FLINGS) { sheetScrollable("the reading settings") }
    closeSheet(SETTINGS_TITLE, "the reading settings")
}

/**
 * Opens the comments of the first paragraph that has some, scrolls them, unfolds replies, and closes them. A thread of
 * a few comments fits its sheet, whose list then does not scroll: it is scrolled only once its comments show and
 * overflow the sheet.
 */
fun UiDevice.browsePassageComments() {
    clickUntil(THREAD_TITLE, "the comments of a passage") { findObject(PASSAGE_COMMENTS) }
    await(REPLY, "the comments of the passage")

    if (shownSheetScrollable() != null) flingDown(SHEET_FLINGS) { sheetScrollable("the comments of the passage") }

    findObject(REPLIES)?.click()
    waitForIdle()
    closeSheet(THREAD_TITLE, "the comments of the passage")
}

/**
 * Long-presses the tallest paragraph on screen, which opens its comments, quotes it from there, drags the end of the
 * selection further, and leaves the quote with back, before it reaches any action. A paragraph cut by the edge of the
 * screen could take the press on the bar instead, and a press during a scroll is lost: the press repeats until the
 * comments open.
 */
fun UiDevice.quotePassage() {
    poll("the comments of the paragraph") {
        await(READER_TEXT, "the text of the chapter").findObjects(By.longClickable(true))
            .maxByOrNull { it.visibleBounds.height() }?.longClick()
        wait(Until.findObject(QUOTE), PRESS_ARRIVAL_MS)
    }

    clickUntil(QUOTE_TOOLBAR, "the selection of the quote") { findObject(QUOTE) }

    // The end of a tall paragraph may sit below the screen, where only its start shows.
    val handle = findObject(SELECTION_END) ?: await(SELECTION_HANDLE, "a handle of the selection")
    val center = handle.visibleCenter

    handle.drag(Point(center.x, center.y + HANDLE_DRAG_PX))
    waitForIdle()
    // The text does not scroll while a quote is selected: back clears the selection, then the text scrolls again.
    pressBack()
    check(wait(Until.gone(QUOTE_TOOLBAR), CONTENT_TIMEOUT_MS)) { "The quote stays selected" }
    await(READER_TEXT, "the text of the chapter")
}

private fun UiDevice.closeSheet(title: BySelector, what: String) {
    findObject(CLOSE).click()
    check(wait(Until.gone(title), CONTENT_TIMEOUT_MS)) { "$what stay open" }
}
