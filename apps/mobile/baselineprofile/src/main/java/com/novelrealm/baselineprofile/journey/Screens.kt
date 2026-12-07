package com.novelrealm.baselineprofile.journey

import android.os.SystemClock
import android.util.Log
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

// What the journeys recognise on screen. The app sets no test tags, so these are its visible French labels and the
// descriptions of its icons: a label that changes in the app changes here.
internal val SIGN_IN_BUTTON: BySelector = By.text("Se connecter")
internal val LIBRARY_TAB: BySelector = By.text("Bibliothèque")
internal val EXPLORE_TAB: BySelector = By.text("Explorer")
internal val PROFILE_TAB: BySelector = By.text("Profil")
internal val SEARCH_BUTTON: BySelector = By.desc("Rechercher")
internal val TEXT_FIELD: BySelector = By.clazz("android.widget.EditText")
// The library has a search button and a search field too: Explorer shows itself by its listings, its search by the
// tabs of the results.
internal val CATALOG_HEADER: BySelector = By.text("Populaire")
internal val NOVELS_TAB: BySelector = By.text("Romans")
internal val NOVEL_RESUME: BySelector = By.text(Pattern.compile("Commencer|Reprendre ch\\. .*|Relire depuis le début"))
// The reader is the one screen built on a ScrollView. Its reading time sits above the title, out of sight when the
// chapter opens at the position where the reading stopped.
internal val READER_TEXT: BySelector = By.clazz("android.widget.ScrollView").scrollable(true)
internal val PROFILE_AVATAR: BySelector = By.desc(Pattern.compile("Photo de profil de .*"))
internal val NOTIFICATION_ALLOW: BySelector = By.res("com.android.permissioncontroller", "permission_allow_button")

/** How long a screen may take to show its content, a network request included. */
internal const val CONTENT_TIMEOUT_MS = 15_000L

private const val POLL_INTERVAL_MS = 100L
private const val ARRIVAL_TIMEOUT_MS = 2_000L
private const val LOG_TAG = "NovelRealmBenchmark"

internal fun UiDevice.await(selector: BySelector, what: String): UiObject2 =
    wait(Until.findObject(selector), CONTENT_TIMEOUT_MS) ?: error("Timed out waiting for $what")

/**
 * The tallest scrollable that covers most of the screen: the grid of a library tab, the text of a chapter. The tabs of
 * the library scroll too, and show before the grid has loaded.
 */
internal fun UiDevice.mainScrollable(what: String): UiObject2 = poll(what) {
    findObjects(By.scrollable(true))
        .filter { it.visibleBounds.height() > displayHeight / 2 }
        .maxByOrNull { it.visibleBounds.height() }
}

/**
 * Clicks what [target] finds until [arrival] shows. A list that reloads may replace its item under the click, and the
 * first touch on a screen that has just appeared is sometimes lost; [target] returns null where a click must not land.
 */
internal fun UiDevice.clickUntil(arrival: BySelector, what: String, target: () -> UiObject2?): UiObject2 = poll(what) {
    try {
        target()?.click()
    } catch (replaced: StaleObjectException) {
        Log.d(LOG_TAG, "Clicking again: the target of $what changed under the click", replaced)
    }

    wait(Until.findObject(arrival), ARRIVAL_TIMEOUT_MS)
}

/** Calls [find] until it finds something, for what no selector describes alone. */
internal fun <T : Any> poll(what: String, find: () -> T?): T {
    val deadline = SystemClock.uptimeMillis() + CONTENT_TIMEOUT_MS
    var found = find()

    while (found == null) {
        check(SystemClock.uptimeMillis() < deadline) { "Timed out waiting for $what" }
        SystemClock.sleep(POLL_INTERVAL_MS)
        found = find()
    }

    return found
}

/** The tab of the bottom bar that [label] names: the lowest match, since a screen may show the same word above it. */
internal fun UiDevice.tab(label: BySelector): UiObject2? = findObjects(label).maxByOrNull { it.visibleBounds.top }
