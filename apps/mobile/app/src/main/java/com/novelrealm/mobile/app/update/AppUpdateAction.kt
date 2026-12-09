package com.novelrealm.mobile.app.update

sealed interface AppUpdateAction {

    /** Downloads the APK of the offer, or downloads it again after a failure. */
    data object Download : AppUpdateAction

    /** Hands the downloaded APK to the installer again, after the user left it. */
    data object Install : AppUpdateAction

    /** The installer of Android is open: the APK is no longer pending. */
    data object InstallerOpened : AppUpdateAction

    /** "Rechercher une mise à jour": asks the server again, and offers its release even if it was put off. */
    data object Check : AppUpdateAction

    /** "Plus tard": the offer goes away, and this release is not offered again. */
    data object Dismiss : AppUpdateAction
}
