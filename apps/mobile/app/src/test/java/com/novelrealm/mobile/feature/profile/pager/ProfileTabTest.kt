package com.novelrealm.mobile.feature.profile.pager

import com.novelrealm.client.model.MemberAudience
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.client.model.ProfileTabKind
import com.novelrealm.mobile.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileTabTest {
    private fun profile(tabs: List<ProfileTabKind>, ownerOnly: List<ProfileTabKind> = emptyList(),
        audience: MemberAudience = MemberAudience.MEMBERS) =
        MemberProfileResponse(actions = emptyList(), audience = audience, bannerUrl = null,
            followerCount = 0, followingCount = 0, member = MemberSummaryResponse(avatarUrl = null,
                bio = null, followsYou = false, id = 1, privateProfile = false, pseudo = "Mira",
                relation = MemberRelationStatus.SELF), muted = false, privateProfile = false, reported = false,
            sections = emptyList(), sharedShelves = emptyList(), showcase = emptyList(), tabs = tabs,
            ownerOnlyTabs = ownerOnly, accent = null, pinnedPostId = null, memberSince = null, postCount = 0,
            followsYou = false, knownFollowers = emptyList(), knownFollowerCount = 0, blocked = false)

    @Test
    fun thePagesFollowTheServersTabsAndMarkThoseOnlyTheOwnerSees() {
        val pages = profile(listOf(ProfileTabKind.QUOTES, ProfileTabKind.COMMENTS, ProfileTabKind.ACTIVITY,
            ProfileTabKind.STATS), listOf(ProfileTabKind.STATS)).pages()

        assertEquals(listOf(ProfileTab.Quotes, ProfileTab.Comments, ProfileTab.Activity, ProfileTab.Stats),
            pages.map { it.tab })
        assertEquals(listOf(false, false, false, true), pages.map { it.onlyYou })
        assertEquals(listOf(R.string.profile_quotes_tab_label, R.string.profile_comments_tab_label,
            R.string.profile_activity_tab_label, R.string.profile_stats_tab_label), pages.map { it.tab.title })
    }

    @Test
    fun theOwnerAlwaysHasTheirLibraryInItsPlaceSeenByThemAlone() {
        val pages = profile(listOf(ProfileTabKind.QUOTES, ProfileTabKind.COMMENTS, ProfileTabKind.ACTIVITY,
            ProfileTabKind.STATS), audience = MemberAudience.OWNER).pages()

        assertEquals(listOf(ProfileTab.Quotes, ProfileTab.Comments, ProfileTab.Activity, ProfileTab.Library,
            ProfileTab.Stats), pages.map { it.tab })
        assertEquals(listOf(false, false, false, true, false), pages.map { it.onlyYou })
    }

    @Test
    fun aClosedProfileHasNoPage() {
        assertEquals(emptyList<ProfileTabPage>(), profile(emptyList()).pages())
    }
}
