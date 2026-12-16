package com.novelrealm.baselineprofile.journey

import androidx.test.uiautomator.UiDevice

/** Waits for the tab of the library in the bottom bar, which every tab shows once the app has its session. */
fun UiDevice.awaitLibrary() {
    poll("the library") { tab(LIBRARY_TAB) }
}

/** Opens the Profil tab and waits for its tabs: a member without a photo has no avatar to wait for. */
fun UiDevice.openProfile() {
    clickUntil(PROFILE_QUOTES_TAB, "the profile") { tab(PROFILE_TAB) }
}
