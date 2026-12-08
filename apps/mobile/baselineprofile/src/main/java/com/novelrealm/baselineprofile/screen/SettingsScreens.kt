package com.novelrealm.baselineprofile.screen

import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.CONTENT_TIMEOUT_MS
import com.novelrealm.baselineprofile.journey.await
import com.novelrealm.baselineprofile.journey.backTo
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.mainScrollable
import com.novelrealm.baselineprofile.journey.openProfile
import com.novelrealm.baselineprofile.journey.poll
import java.util.regex.Pattern

// The settings rows are found by their summaries: their titles repeat on the screens they open, and in the tabs.
private val SETTINGS_BUTTON = By.desc("Paramètres")
private val SETTINGS = By.text("Thème, format de date")
private const val LIBRARY_ROW = "Affichage, étagère de destination, tri"
private const val READER_ROW = "Fond, police, mise en page, discussions"
private val QUEUE_ROW = By.text("File de téléchargement")
private val LIBRARY_SETTINGS = By.text("Étagère de destination")
private val DISPLAY_MODE = By.text("Mode d’affichage")
private val READER_SETTINGS = By.text("Fond de lecture")
private val CANCEL = By.text("Annuler")
private val QUEUE_EMPTY = By.text("Aucun téléchargement en cours")
private val QUEUE_ITEM = By.desc(Pattern.compile("Déplacer|Trier"))

private const val SETTINGS_FLINGS = 2

/** Opens the settings from the profile, as the gear of its bar does. */
fun UiDevice.openSettings() {
    openProfile()
    clickUntil(SETTINGS, "the settings") { findObject(SETTINGS_BUTTON) }
}

/** Opens the library settings, then the choice of the display mode, which it cancels, and goes back. */
fun UiDevice.browseLibrarySettings() {
    clickUntil(LIBRARY_SETTINGS, "the library settings") { findObject(By.text(LIBRARY_ROW)) }
    clickUntil(CANCEL, "the choice of the display mode") { findObject(DISPLAY_MODE) }
    findObject(CANCEL).click()
    await(LIBRARY_SETTINGS, "the library settings after the choice")
    backTo(SETTINGS, "the settings")
}

/** Opens the reader settings, scrolls them, opens the choice of the background and cancels it, then goes back. */
fun UiDevice.browseReaderSettings() {
    clickUntil(READER_SETTINGS, "the reader settings") { findObject(By.text(READER_ROW)) }
    flingBoth(SETTINGS_FLINGS) { mainScrollable("the reader settings") }
    clickUntil(CANCEL, "the choice of the background") { findObject(READER_SETTINGS) }
    findObject(CANCEL).click()
    await(READER_SETTINGS, "the reader settings after the choice")
    backTo(SETTINGS, "the settings")
}

/** Opens the download queue, empty or not, then goes back. */
fun UiDevice.openDownloadQueue() {
    await(QUEUE_ROW, "the row of the download queue").click()
    check(wait(Until.gone(SETTINGS), CONTENT_TIMEOUT_MS)) { "The download queue does not open" }
    poll("the content of the download queue") { findObject(QUEUE_EMPTY) ?: findObject(QUEUE_ITEM) }
    backTo(SETTINGS, "the settings")
}
