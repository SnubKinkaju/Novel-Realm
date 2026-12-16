package com.novelrealm.mobile.feature.profile.pager

import com.novelrealm.client.model.MemberAudience
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.ProfileTabKind

enum class ProfileTab(val kind: ProfileTabKind, @androidx.annotation.StringRes val title: Int) {
    Quotes(ProfileTabKind.QUOTES, com.novelrealm.mobile.R.string.profile_quotes_tab_label),
    Comments(ProfileTabKind.COMMENTS, com.novelrealm.mobile.R.string.profile_comments_tab_label),
    Activity(ProfileTabKind.ACTIVITY, com.novelrealm.mobile.R.string.profile_activity_tab_label),
    Library(ProfileTabKind.LIBRARY, com.novelrealm.mobile.R.string.profile_library_tab_label),
    Stats(ProfileTabKind.STATS, com.novelrealm.mobile.R.string.profile_stats_tab_label),
}

/** A tab of the page, and whether only its owner sees it. */
data class ProfileTabPage(val tab: ProfileTab, val onlyYou: Boolean)

/**
 * The server decides the tabs and their order: the page shows exactly those, so no visitor meets an empty tab. The
 * owner always has their Library, which the server lists only once a shelf is shared, in its place among the kinds.
 */
fun MemberProfileResponse.pages(): List<ProfileTabPage> {
    val ownLibrary = audience == MemberAudience.OWNER && ProfileTabKind.LIBRARY !in tabs
    val place = tabs.indexOfFirst { it.ordinal > ProfileTabKind.LIBRARY.ordinal }.takeIf { it >= 0 } ?: tabs.size
    val kinds = if (ownLibrary) tabs.toMutableList().apply { add(place, ProfileTabKind.LIBRARY) } else tabs

    return kinds.mapNotNull { kind ->
        ProfileTab.entries.firstOrNull { it.kind == kind }
            ?.let { ProfileTabPage(it, kind in ownerOnlyTabs || kind !in tabs) }
    }
}
