package com.novelrealm.mobile.feature.profile.similar

sealed interface ProfileSimilarAction {
    data class Follow(val memberId: Long) : ProfileSimilarAction
    data class NoticeHandled(val id: String) : ProfileSimilarAction
    data class Dismiss(val memberId: Long) : ProfileSimilarAction
}
