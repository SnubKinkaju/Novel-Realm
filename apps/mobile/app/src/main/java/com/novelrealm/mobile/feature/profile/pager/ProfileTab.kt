package com.novelrealm.mobile.feature.profile.pager

import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.ProfileTabKind

enum class ProfileTab(val kind: ProfileTabKind, val title: String) {
    Quotes(ProfileTabKind.QUOTES, "Citations"),
    Comments(ProfileTabKind.COMMENTS, "Commentaires"),
    Activity(ProfileTabKind.ACTIVITY, "Activité"),
    Library(ProfileTabKind.LIBRARY, "Bibliothèque"),
    Stats(ProfileTabKind.STATS, "Stats"),
}

/** A tab of the page, and whether only its owner sees it. */
data class ProfileTabPage(val tab: ProfileTab, val onlyYou: Boolean)

/** The server decides the tabs and their order: the page shows exactly those, so no visitor meets an empty tab. */
fun MemberProfileResponse.pages(): List<ProfileTabPage> = tabs.mapNotNull { kind ->
    ProfileTab.entries.firstOrNull { it.kind == kind }?.let { ProfileTabPage(it, kind in ownerOnlyTabs) }
}
