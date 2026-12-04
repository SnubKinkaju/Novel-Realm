package com.novelrealm.mobile.app.root

import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.core.data.preferences.AccentId
import com.novelrealm.mobile.core.data.preferences.ThemeMode

/**
 * Whether the user is signed in, and the theme the whole app is drawn with, sign-in screens included. [pendingTarget]
 * is the place a tapped notification leads to, until the signed-in navigation opens it.
 */
data class AppRootUiState(
    val isSignedIn: Boolean,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentId = AccentId.DEFAULT,
    val pendingTarget: PushTarget? = null,
)
