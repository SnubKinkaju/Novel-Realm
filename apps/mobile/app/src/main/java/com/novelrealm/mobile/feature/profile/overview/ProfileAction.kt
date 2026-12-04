package com.novelrealm.mobile.feature.profile.overview

/** The screens the hub opens. */
enum class ProfileLink { EDIT_PROFILE, ACCOUNT, MY_QUOTES, ACTIVITY, APPEARANCE, READER_SETTINGS }

sealed interface ProfileAction {

    data object Refresh : ProfileAction

    data class Open(val link: ProfileLink) : ProfileAction

    data object Logout : ProfileAction
}
