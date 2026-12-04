package com.novelrealm.mobile.feature.profile.overview

/** The screens the hub opens; NOTIFICATIONS is the screen of Android where the app's channels are set. */
enum class ProfileLink { EDIT_PROFILE, ACCOUNT, MY_QUOTES, ACTIVITY, APPEARANCE, READER_SETTINGS, NOTIFICATIONS }

sealed interface ProfileAction {

    data object Refresh : ProfileAction

    data class Open(val link: ProfileLink) : ProfileAction

    data object Logout : ProfileAction
}
