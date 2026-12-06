package com.novelrealm.mobile.feature.messages.start

import com.novelrealm.client.model.CommonNovel
import com.novelrealm.client.model.CommonNovelsResponse
import com.novelrealm.client.model.MemberAudience
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.client.model.MemberSummaryResponse
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class StartCardLinesTest {
    private val profile = MemberProfileResponse(actions = emptyList(), audience = MemberAudience.MEMBERS,
        bannerUrl = null, followerCount = 12, followingCount = 0, member = MemberSummaryResponse(avatarUrl = null,
            bio = null, followsYou = false, id = 1, privateProfile = false, pseudo = "Tomas",
            relation = MemberRelationStatus.FOLLOWING), muted = false, privateProfile = false, reported = false,
        sections = emptyList(), sharedShelves = emptyList(), showcase = emptyList(), tabs = emptyList(),
        ownerOnlyTabs = emptyList(), accent = null, pinnedPostId = null, memberSince = "2026-11-03T10:00:00Z",
        postCount = 0, followsYou = false, knownFollowers = emptyList(), knownFollowerCount = 0,
        blocked = false)

    private fun common(count: Long, vararg titles: String) =
        CommonNovelsResponse(count, titles.mapIndexed { index, title -> CommonNovel(null, index.toLong(), title) })

    @Test
    fun theContextLineJoinsTheRelationTheFollowersAndTheSince() {
        assertEquals("Dans vos abonnements · 12 abonnés · depuis nov. 2026", startContext(profile, ZoneOffset.UTC))
        assertEquals("Vous vous suivez · 1 abonné", startContext(profile.copy(followsYou = true, followerCount = 1,
            memberSince = null), ZoneOffset.UTC))
        assertEquals("", startContext(profile.copy(followerCount = null, memberSince = null,
            member = profile.member.copy(relation = MemberRelationStatus.NONE)), ZoneOffset.UTC))
    }

    @Test
    fun theNovelsInCommonAreCountedThenNamed() {
        assertEquals("1 roman en commun", commonCount(1))
        assertEquals("3 romans en commun", commonCount(3))
        assertEquals("Dune", commonTitles(common(1, "Dune")))
        assertEquals("Dune et Hyperion", commonTitles(common(2, "Dune", "Hyperion")))
        assertEquals("Dune, Hyperion et 1 autre", commonTitles(common(3, "Dune", "Hyperion", "Solaris")))
        assertEquals("Dune, Hyperion et 5 autres", commonTitles(common(7, "Dune", "Hyperion", "Solaris")))
    }
}
