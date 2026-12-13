package com.novelrealm.mobile.feature.member.lists

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.account.MemberListTab
import kotlinx.serialization.Serializable

/**
 * The lists of [memberId], opened on [tab]: Followers and Following, with In common first for a visitor
 * when [known] says the viewer follows some of the member's followers; or the owner's requests. [fresh] rows at the top
 * of Followers are new followers, which flash once.
 */
@Serializable
data class MemberListsRoute(
    val memberId: Long,
    val pseudo: String = "",
    val tab: MemberListTab = MemberListTab.Followers,
    val owner: Boolean = false,
    val fresh: Int = 0,
    val known: Boolean = false,
) : NavKey

data class MemberListsNavigation(
    val onBack: () -> Unit,
    val onProfile: (Long) -> Unit,
    val onMessage: (Long) -> Unit,
    val onReport: (memberId: Long, pseudo: String) -> Unit,
    val onLists: (MemberListsRoute) -> Unit,
    val onSearch: () -> Unit,
)

internal val MemberListsRoute.tabs: List<MemberListTab>
    get() = when {
        tab == MemberListTab.Received || tab == MemberListTab.Sent -> listOf(MemberListTab.Received, MemberListTab.Sent)
        owner -> listOf(MemberListTab.Followers, MemberListTab.Following)
        known || tab == MemberListTab.Known ->
            listOf(MemberListTab.Known, MemberListTab.Followers, MemberListTab.Following)
        else -> listOf(MemberListTab.Followers, MemberListTab.Following)
    }

internal val MemberListTab.label: Int
    get() = when (this) {
        MemberListTab.Known -> R.string.member_known_tab_label
        MemberListTab.Followers -> R.string.member_followers_tab_label
        MemberListTab.Following -> R.string.member_following_tab_label
        MemberListTab.Received -> R.string.member_received_tab_label
        MemberListTab.Sent -> R.string.member_sent_tab_label
    }

internal val MemberListTab.placeholder: Int
    get() = when (this) {
        MemberListTab.Following -> R.string.member_following_search_hint
        MemberListTab.Received, MemberListTab.Sent -> R.string.member_requests_search_hint
        else -> R.string.member_followers_search_hint
    }
