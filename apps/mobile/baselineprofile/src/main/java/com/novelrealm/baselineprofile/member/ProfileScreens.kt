package com.novelrealm.baselineprofile.member

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import com.novelrealm.baselineprofile.journey.LIBRARY_TAB
import com.novelrealm.baselineprofile.journey.await
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.openProfile
import com.novelrealm.baselineprofile.journey.poll
import java.util.regex.Pattern

private val EDIT_PROFILE: BySelector = By.desc("Modifier le profil")
private val EDIT_FORM: BySelector = By.text("Identité")
private val BELL: BySelector = By.desc(Pattern.compile("Notifications(, .*)?"))
private val UNREAD_FILTER: BySelector = By.desc("Non lues")
private val ALL_FILTER: BySelector = By.desc("Toutes")

/** A notification, by the line naming its novel and chapter, or the inbox empty of them. */
private val NOTIFICATION: BySelector = By.text(Pattern.compile(".+ · .+|Aucune notification.*", Pattern.DOTALL))

/**
 * The tabs of the profile, as its pager shows them. The library one shows only when the member shares a shelf, and
 * the QA account shares none.
 */
private val PROFILE_TABS = listOf("Citations", "Commentaires", "Activité", "Stats")

internal val PROFILE_HEADER: BySelector = By.text(PROFILE_TABS.first())

fun UiDevice.awaitOwnProfile() {
    openProfile()
    await(PROFILE_HEADER, "the tabs of the profile")
}

fun UiDevice.browseProfileTabs() {
    (PROFILE_TABS.drop(1) + PROFILE_TABS.first()).forEach { label ->
        poll("the tab $label of the profile") {
            profileTab(label, selected = true) ?: profileTab(label, selected = false)?.let {
                it.click()
                null
            }
        }

        waitForIdle()
    }
}

/** The tab of the pager that [label] names: the selected one holds its label and is no longer clickable. */
private fun UiDevice.profileTab(label: String, selected: Boolean): UiObject2? {
    val tab = if (selected) By.selected(true) else By.clickable(true)

    return findObject(tab.hasDescendant(By.text(label)))
}

fun UiDevice.openEditProfile() {
    enter(EDIT_PROFILE, EDIT_FORM, "the form of the profile")
}

fun UiDevice.closeEditProfile() {
    backTo(PROFILE_HEADER, "the profile, the form closed")
}

fun UiDevice.openNotifications() {
    clickUntil(UNREAD_FILTER, "the notifications") { findObject(BELL) }
    await(NOTIFICATION, "the notifications or their empty state")
}

fun UiDevice.closeNotifications() {
    backTo(LIBRARY_TAB, "the library, the notifications closed")
}

fun UiDevice.filterNotifications() {
    listOf(UNREAD_FILTER, ALL_FILTER).forEach { filter ->
        await(filter, "the filter of the notifications").click()
        waitForIdle()
        await(NOTIFICATION, "the filtered notifications")
    }
}
