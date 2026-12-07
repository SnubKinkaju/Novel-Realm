package com.novelrealm.mobile.feature.profile.content

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.feature.profile.pager.ProfileTabMember

/**
 * The member a tab shows, as its ViewModel receives it: through a [SavedStateHandle], since a ViewModel takes only
 * repositories, stores, ids and that handle.
 */
internal data class ProfileTabKey(
    val memberId: Long,
    val owner: Boolean,
    val preview: Boolean,
    val pseudo: String,
    val pinnedPostId: Long? = null,
) {
    fun savedIn(handle: SavedStateHandle) = handle.apply {
        set(MEMBER, memberId)
        set(OWNER, owner)
        set(PREVIEW, preview)
        set(PSEUDO, pseudo)
        set(PINNED, pinnedPostId)
    }

    companion object {
        private const val MEMBER = "memberId"
        private const val OWNER = "owner"
        private const val PREVIEW = "preview"
        private const val PSEUDO = "pseudo"
        private const val PINNED = "pinnedPostId"

        fun of(member: ProfileTabMember) =
            ProfileTabKey(member.memberId, member.owner, member.preview, member.pseudo, member.pinnedPostId)

        fun from(handle: SavedStateHandle) = ProfileTabKey(checkNotNull(handle[MEMBER]), handle[OWNER] ?: false,
            handle[PREVIEW] ?: false, handle[PSEUDO] ?: "", handle[PINNED])

        /**
         * The key of a tab's ViewModel: one per member and per way of seeing them. A new pin keeps it, so that the tab
         * does not load again: the quotes follow the pin themselves.
         */
        fun viewModelKey(tab: String, member: ProfileTabMember) = "profile-$tab-${member.memberId}-${member.preview}"
    }
}
