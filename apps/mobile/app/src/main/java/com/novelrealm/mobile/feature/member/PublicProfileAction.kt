package com.novelrealm.mobile.feature.member

sealed interface PublicProfileAction {

    data object Retry : PublicProfileAction

    data object Back : PublicProfileAction
}
