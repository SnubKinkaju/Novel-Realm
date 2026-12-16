package com.novelrealm.mobile.feature.profile.pager

import androidx.compose.foundation.layout.PaddingValues
import com.novelrealm.mobile.core.data.communitybook.CommunityNovel
import kotlinx.coroutines.flow.Flow

data class ProfileTabMember(
    val memberId: Long,
    val pseudo: String,
    val owner: Boolean,
    val preview: Boolean,
    val pinnedPostId: Long? = null,
    val accent: String? = null,
    val memberSinceLabel: String? = null,
)

/** Where a tab leads, and [onChanged], which reads the profile again once a tab changed what its header counts. */
data class ProfileTabNavigation(
    val open: (Any) -> Unit,
    val onNovel: (CommunityNovel) -> Unit,
    val onCustomize: () -> Unit,
    val onChanged: () -> Unit = {},
)

data class ProfileTabArgs(
    val member: ProfileTabMember,
    val navigation: ProfileTabNavigation,
    val contentPadding: PaddingValues,
    val scrollToTop: Flow<Unit>,
    val refreshRequests: Flow<Unit>,
    val onlyYou: Boolean = false,
    val onRefreshing: (Boolean) -> Unit = {},
)
