package com.novelrealm.mobile.feature.profile.overview

import com.novelrealm.mobile.core.data.account.MemberCommand

sealed interface ProfileAction {
    data object Refresh : ProfileAction
    data object Pull : ProfileAction
    data class Change(val command: MemberCommand) : ProfileAction
    data class NoticeHandled(val id: String, val undo: Boolean) : ProfileAction
    data object CloseSimilar : ProfileAction
}
