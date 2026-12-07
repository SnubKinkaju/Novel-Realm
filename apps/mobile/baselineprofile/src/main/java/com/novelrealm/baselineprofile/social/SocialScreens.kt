package com.novelrealm.baselineprofile.social

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.CONTENT_TIMEOUT_MS
import com.novelrealm.baselineprofile.journey.PROFILE_AVATAR
import com.novelrealm.baselineprofile.journey.TARGET_PACKAGE
import com.novelrealm.baselineprofile.journey.TEXT_FIELD
import com.novelrealm.baselineprofile.journey.await
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.poll
import com.novelrealm.baselineprofile.journey.tab
import java.util.regex.Pattern

// The labels of the Fil, the composer, La Forge and the profiles, as Screens.kt does for the other screens. None of
// these journeys touches what writes to the server: « Publier » in the composer, « Enregistrer », « Appliquer », the
// buttons that follow, like or send.
private val FEED_TAB: BySelector = By.text("Fil")
private val FEED_POST: BySelector = By.desc("Répondre")
private val POST_TIME: BySelector = By.text(Pattern.compile(" · .+"))
private val POST_PAGE: BySelector = By.desc("Actions de la publication")
private val COMPOSE_BUTTON: BySelector = By.desc("Publier")
private val COMPOSER_TITLE: BySelector = By.text("Nouvelle publication")
private val COMPOSER_CARDS: BySelector = By.text("Carte")
private val MY_QUOTES: BySelector = By.text("Mes citations")
private val CLOSE: BySelector = By.desc("Fermer")
private val QUOTES_TAB: BySelector = By.text("Citations")
private val QUOTE_CARD: BySelector = By.desc(Pattern.compile("(?s).{40,}"))
private val GALLERY_COUNTER: BySelector = By.text(Pattern.compile("\\d+ / \\d+"))
private val EDIT_CARD: BySelector = By.text("Modifier")
private val FORGE_TEMPLATES: BySelector = By.desc("Modèle")
private val FORGE_BACKGROUNDS: BySelector = By.desc("Fond")
private val FORGE_DOCK: BySelector = By.desc("Disposition")
private val EDIT_PROFILE: BySelector = By.desc("Modifier le profil")
private val EDIT_PROFILE_TITLE: BySelector = By.text("Modifier le profil")
private val SHOWCASE_ROW: BySelector = By.text("Romans favoris")
private val SHOWCASE_SEARCH: BySelector = By.desc("Rechercher un roman")
private val PINNED_ROW: BySelector = By.text("Citation épinglée")
private val NO_PINNED_QUOTE: BySelector = By.text("Aucune")
private val SHARED_SHELVES_ROW: BySelector = By.text("Étagères partagées")
private val LIBRARY_SWITCH_ROW: BySelector = By.text("Bibliothèque")
private val DIALOG_CANCEL: BySelector = By.text("Annuler")
private val FOLLOWERS: BySelector = By.desc(Pattern.compile("\\d+ abonnés?"))
private val FOLLOWING_TAB: BySelector = By.text("Abonnements")
private val MEMBER_ROW: BySelector = By.text(Pattern.compile("Suivre en retour|Suivre|Abonné|Demandé"))
private val MEMBER_SINCE: BySelector = By.text(Pattern.compile("Membre depuis .+"))
private val MEMBER_TABS = listOf("Commentaires", "Activité", "Stats", "Citations")

// Templates and backgrounds La Forge offers on every card, the last of each being where every iteration ends, so that
// the next one starts from the same card.
private val FORGE_TEMPLATE_CHOICES = listOf("Fenêtre", "Lueur", "Voile")
private val FORGE_BACKGROUND_CHOICES = listOf("Papier", "Nuit", "Automatique")

private const val FEED_FLINGS = 6
private const val LIST_FLINGS = 3
private const val GALLERY_SWIPES = 3
private const val CHOICE_TIMEOUT_MS = 2_000L
private const val TEXT_VIEW = "android.widget.TextView"
private const val SWIPE_STEPS = 20
private const val PAGE_FLINGS = 2

/**
 * The member whose public profile the journeys open, from the followers of the signed-in account: the instrumentation
 * argument benchmarkMember, Anais_M of the development data by default.
 */
val VISITED_MEMBER: String = InstrumentationRegistry.getArguments().getString("benchmarkMember")
    ?.takeIf { it.isNotBlank() } ?: "Anais_M"

/**
 * Kills the process of the app, which leaves its task without a window. On the VM's emulators, Macrobenchmark's
 * force-stop of an app still on screen makes system_server abort while it saves the snapshot of the task, a defect of
 * their GPU emulation: the kill, which their root shell allows, comes first. A phone refuses it, and nothing changes.
 */
fun UiDevice.killTargetApp() {
    val pid = executeShellCommand("pidof $TARGET_PACKAGE").trim()

    if (pid.isNotEmpty()) executeShellCommand("kill -9 $pid")
}

fun UiDevice.openFeed() {
    clickUntil(FEED_POST, "the posts of the Fil") { tab(FEED_TAB) }
}

fun UiDevice.scrollFeed() {
    val list = largestScrollable("the list of the Fil")

    repeat(FEED_FLINGS) { list.fling(Direction.DOWN) }
    repeat(FEED_FLINGS) { list.fling(Direction.UP) }
}

/** Opens the first post of the Fil through its time, which leads to the post and to nothing else. */
fun UiDevice.openPost() {
    clickUntil(POST_PAGE, "the page of a post") { findObject(POST_TIME) }
}

fun UiDevice.backToFeed() {
    pressBack()
    await(FEED_POST, "the posts of the Fil")
}

fun UiDevice.browseComposer() {
    clickUntil(COMPOSER_TITLE, "the composer") { findObject(COMPOSE_BUTTON) }
    clickUntil(MY_QUOTES, "the quote cards of the composer") { findObject(COMPOSER_CARDS) }
    largestScrollable("the quote cards of the composer").fling(Direction.DOWN)
    clickUntil(COMPOSER_TITLE, "the composer after its quote cards") { findObject(CLOSE) }
    clickUntil(FEED_POST, "the Fil after the composer") { findObject(CLOSE) }
}

fun UiDevice.openGallery() {
    clickUntil(GALLERY_COUNTER, "the gallery of the quote cards") { firstQuoteCard() }
}

private fun UiDevice.firstQuoteCard(): UiObject2? {
    val tabs = findObject(QUOTES_TAB) ?: return null

    return findObjects(QUOTE_CARD)
        .filter { it.visibleBounds.top > tabs.visibleBounds.bottom }
        .minByOrNull { it.visibleBounds.top }
}

fun UiDevice.swipeGallery() {
    repeat(GALLERY_SWIPES) {
        largestScrollable("the pages of the gallery").swipe(Direction.LEFT, 1f)
        waitForIdle()
    }

    repeat(GALLERY_SWIPES) {
        largestScrollable("the pages of the gallery").swipe(Direction.RIGHT, 1f)
        waitForIdle()
    }
}

fun UiDevice.closeGallery() {
    clickUntil(PROFILE_AVATAR, "the profile after the gallery") { findObject(CLOSE) }
}

/**
 * Opens La Forge on the card the gallery shows, tries its templates and its backgrounds, and leaves without saving:
 * the changes stay a draft on the device.
 */
fun UiDevice.forgeCard() {
    clickUntil(FORGE_DOCK, "La Forge") { findObject(EDIT_CARD) }
    chooseAll(FORGE_TEMPLATES, FORGE_TEMPLATE_CHOICES)
    chooseAll(FORGE_BACKGROUNDS, FORGE_BACKGROUND_CHOICES)
    clickUntil(GALLERY_COUNTER, "the gallery after La Forge") { findObject(CLOSE) }
}

private fun UiDevice.chooseAll(panel: BySelector, choices: List<String>) {
    clickUntil(By.desc(choices.first()), "the panel of La Forge holding ${choices.first()}") { findObject(panel) }

    choices.forEach { choice ->
        await(By.desc(choice), "the choice $choice of La Forge").click()
        waitForIdle(CHOICE_TIMEOUT_MS)
    }
}

fun UiDevice.openEditProfile() {
    clickUntil(EDIT_PROFILE_TITLE, "the editing of the profile") { findObject(EDIT_PROFILE) }
}

/** Searches the first novel the favourites offer, the novels of the library, by its title, without choosing it. */
fun UiDevice.browseShowcase() {
    clickUntil(SHOWCASE_SEARCH, "the favourite novels") { reveal(SHOWCASE_ROW, "the favourite novels row") }

    val novels = largestScrollable("the novels offered as favourites")
    val title = poll("a novel offered as a favourite") { novels.findObject(By.clazz(TEXT_VIEW)) }.text

    novels.fling(Direction.DOWN)
    clickUntil(TEXT_FIELD, "the search of the favourite novels") { findObject(SHOWCASE_SEARCH) }.text = title
    await(By.clazz(TEXT_VIEW).text(title), "$title among the favourite novels")
    backToEditProfile()
}

/** Waits for « Aucune », the first choice of the pinned quote, which shows even to a member who never published. */
fun UiDevice.browsePinnedQuote() {
    reveal(PINNED_ROW, "the pinned quote row").click()
    check(wait(Until.gone(EDIT_PROFILE_TITLE), CONTENT_TIMEOUT_MS)) { "The pinned quote does not open" }
    await(NO_PINNED_QUOTE, "the choices of the pinned quote")
    backToEditProfile()
}

/**
 * Opens the shared shelves: through their row when the library is shared, else through the library switch, which then
 * only opens them. Ticks a shelf and unticks it, then cancels.
 */
fun UiDevice.browseSharedShelves() {
    val page = largestScrollable("the editing of the profile")

    repeat(PAGE_FLINGS) { page.fling(Direction.DOWN) }
    (findObject(SHARED_SHELVES_ROW) ?: librarySwitch()).click()

    val cancel = await(DIALOG_CANCEL, "the shared shelves")

    repeat(2) {
        val shelf = poll("a shelf to share") {
            findObjects(By.checkable(true)).firstOrNull { it.visibleBounds.bottom < cancel.visibleBounds.top }
        }

        val ticked = shelf.isChecked

        shelf.click()
        shelf.wait(Until.checked(!ticked), CHOICE_TIMEOUT_MS)
    }

    cancel.click()
    await(EDIT_PROFILE_TITLE, "the editing of the profile after the shared shelves")
}

/**
 * The row of the library switch, which opens the shared shelves only while the library is not shared: switched on, a
 * tap would stop sharing it, a write the journeys never make.
 */
private fun UiDevice.librarySwitch(): UiObject2 {
    val row = await(LIBRARY_SWITCH_ROW, "the library switch").visibleBounds
    val shared = findObjects(By.checkable(true)).any {
        it.isChecked && it.visibleBounds.top <= row.bottom && it.visibleBounds.bottom >= row.top
    }

    check(!shared) { "The library is shared but its shelves row is missing" }

    return await(LIBRARY_SWITCH_ROW, "the library switch")
}

private fun UiDevice.backToEditProfile() {
    poll("the editing of the profile") {
        findObject(EDIT_PROFILE_TITLE) ?: run {
            pressBack()
            wait(Until.findObject(EDIT_PROFILE_TITLE), CHOICE_TIMEOUT_MS)
        }
    }
}

fun UiDevice.openFollowers() {
    clickUntil(MEMBER_ROW, "the followers of the profile") { findObject(FOLLOWERS) }
}

fun UiDevice.browseMemberLists() {
    flingList("the followers")
    clickUntil(MEMBER_ROW, "the members followed") { findObject(FOLLOWING_TAB) }
    flingList("the members followed")
    pressBack()
    await(PROFILE_AVATAR, "the profile after its member lists")
}

private fun UiDevice.flingList(what: String) {
    val list = largestScrollable(what)

    repeat(LIST_FLINGS) { list.fling(Direction.DOWN) }
    repeat(LIST_FLINGS) { list.fling(Direction.UP) }
}

fun UiDevice.openVisitedMember() {
    clickUntil(MEMBER_SINCE, "the profile of $VISITED_MEMBER") { reveal(By.text(VISITED_MEMBER), VISITED_MEMBER) }
}

fun UiDevice.browseVisitedMember() {
    swipe(displayWidth / 2, displayHeight * 3 / 4, displayWidth / 2, displayHeight / 4, SWIPE_STEPS)
    waitForIdle()

    MEMBER_TABS.forEach { label ->
        findObject(By.text(label))?.let { tab ->
            tab.click()
            waitForIdle(CHOICE_TIMEOUT_MS)
        }
    }

    largestScrollable("the tab of the profile").fling(Direction.DOWN)
    pressBack()
    check(wait(Until.gone(MEMBER_SINCE), CONTENT_TIMEOUT_MS)) { "The profile of $VISITED_MEMBER stays open" }
    await(MEMBER_ROW, "the followers after the profile")
}

/** The tallest scrollable on screen, however tall: the lists of these screens leave room to a header or a dialog. */
private fun UiDevice.largestScrollable(what: String): UiObject2 = poll(what) {
    findObjects(By.scrollable(true)).maxByOrNull { it.visibleBounds.height() }
}

private fun UiDevice.reveal(selector: BySelector, what: String): UiObject2 =
    findObject(selector) ?: largestScrollable("the list holding $what").scrollUntil(Direction.DOWN,
        Until.findObject(selector)) ?: error("$what is not on screen")
