package com.novelrealm.baselineprofile.member

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.CONTENT_TIMEOUT_MS
import com.novelrealm.baselineprofile.journey.TEXT_FIELD
import com.novelrealm.baselineprofile.journey.await
import com.novelrealm.baselineprofile.journey.backTo
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.findInRow
import com.novelrealm.baselineprofile.journey.pollOnScreen
import com.novelrealm.baselineprofile.journey.tab
import java.util.regex.Pattern

private val FEED_TAB: BySelector = By.text("Fil")
private val MESSAGES_BUTTON: BySelector = By.desc(Pattern.compile("Messages(, .*)?"))
private val MAILBOX_FOLDERS = listOf("Non lues", "Demandes", "Archivées", "Toutes")
private val MAILBOX: BySelector = folder(MAILBOX_FOLDERS.last())
private val FOLDER_ROW: BySelector = By.scrollable(true).hasDescendant(folder(MAILBOX_FOLDERS.joinToString("|")))
private val NEW_MESSAGE: BySelector = By.desc("Nouveau message")
private val RECIPIENT: BySelector = By.desc("Destinataire")
private val MESSAGE_SETTINGS: BySelector = By.desc("Paramètres des messages")
private val WHO_MAY_WRITE: BySelector = By.text("Qui peut vous écrire")
private val CONVERSATION_INFO: BySelector = By.desc("Infos de la conversation")
private val COMPOSER: BySelector = By.clazz("android.widget.EditText")
private val FOCUSED_COMPOSER: BySelector = By.clazz("android.widget.EditText").focused(true)

/**
 * A conversation of the inbox with nothing unread and no pending request, by the description of its row: opening it
 * then changes nothing on the server. The QA account has several.
 */
private val READ_CONVERSATION: BySelector =
    By.desc(Pattern.compile("(?!.*non lus?)(?!.*Demande).+, .+", Pattern.DOTALL))

/** A bubble of the history, described as its sender, its time and its text. */
private val BUBBLE: BySelector = By.desc(Pattern.compile(".+, (.+ )?\\d{1,2}:\\d{2} : .*", Pattern.DOTALL))

/** The pseudo the new message searches for, which finds the second QA reader: no message is written to him. */
private const val RECIPIENT_QUERY = "qa"
private val RECIPIENT_FOUND: BySelector = By.text(Pattern.compile("(?i)qa.+"))

/**
 * The chip of the folder [label] names, a regular expression: a chip counts what waits there, as « Demandes, 1 » for
 * the requests.
 */
private fun folder(label: String): BySelector = By.desc(Pattern.compile("($label)(, \\d+)?"))

/** Finds the chip and clicks it in one attempt: a chip that the mailbox recomposed between the two is found again. */
private fun UiDevice.openFolder(label: String) {
    pollOnScreen("the folder $label of the messages") { findInRow(FOLDER_ROW, folder(label))?.also { it.click() } }
}

fun UiDevice.openFeed() {
    clickUntil(MESSAGES_BUTTON, "the Fil") { tab(FEED_TAB) }
}

fun UiDevice.openMailbox() {
    enter(MESSAGES_BUTTON, MAILBOX, "the messages")
    await(READ_CONVERSATION, "the conversations of the messages")
}

fun UiDevice.closeMailbox() {
    backTo(MESSAGES_BUTTON, "the Fil, the messages closed")
}

fun UiDevice.browseMailboxFolders() {
    MAILBOX_FOLDERS.forEach { label ->
        openFolder(label)
        waitForIdle()
    }

    await(READ_CONVERSATION, "the conversations of the messages")
}

fun UiDevice.openConversation() {
    enter(READ_CONVERSATION, CONVERSATION_INFO, "a conversation")
    await(BUBBLE, "the history of the conversation")
    await(COMPOSER, "the composer of the conversation")
}

fun UiDevice.closeConversation() {
    backTo(MAILBOX, "the messages, the conversation closed")
}

/** The history starts at its newest message: its older ones are above. */
fun UiDevice.scrollConversation() {
    flingThrough("the history of the conversation", first = Direction.UP)
}

/** Focuses the composer, which brings up the keyboard, then hides it with nothing typed: nothing is sent. */
fun UiDevice.focusComposer() {
    await(COMPOSER, "the composer").click()
    check(wait(Until.hasObject(FOCUSED_COMPOSER), CONTENT_TIMEOUT_MS)) { "The composer did not take the focus" }
    waitForIdle()
    pressBack()
    waitForIdle()
}

fun UiDevice.searchRecipient() {
    clickUntil(RECIPIENT, "the new message") { findObject(NEW_MESSAGE) }
    await(TEXT_FIELD, "the recipient field").text = RECIPIENT_QUERY
    await(RECIPIENT_FOUND, "the readers the search finds")
    backTo(MAILBOX, "the messages, the new message closed")
}

fun UiDevice.browseMessageSettings() {
    enter(MESSAGE_SETTINGS, WHO_MAY_WRITE, "the settings of the messages")
    peekChoice(WHO_MAY_WRITE, "who may write")
    backTo(MAILBOX, "the messages, their settings closed")
}
