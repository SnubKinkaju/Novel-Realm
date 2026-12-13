package com.novelrealm.mobile.feature.profile.activity

import com.novelrealm.client.model.SocialPostKind
import com.novelrealm.mobile.core.data.publication.socialPost
import com.novelrealm.mobile.feature.profile.paging.ProfilePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

class ProfileActivityUiStateTest {
    @Test
    fun publicationsAreGroupedByTheMonthOfTheReadersZone() {
        val posts = listOf(post(1, "2026-12-01T10:00:00Z"), post(2, "2026-11-30T23:30:00Z"),
            post(3, "2026-11-02T08:00:00Z"))

        val months = activityMonths(posts, ZoneId.of("Europe/Paris"), Locale.ENGLISH)

        assertEquals(listOf("December 2026", "November 2026"), months.map { it.label })
        assertEquals(listOf(1L, 2L), months.first().posts.map { it.id })
    }

    @Test
    fun theTimelineIsCompleteOnlyOnceItsLastPageIsLoaded() {
        val more = ProfileActivityUiState(ProfilePage(listOf(post(1, "2026-12-01T10:00:00Z")), "next", false))
        val last = more.copy(page = more.page.copy(cursor = null))

        assertFalse(more.complete)
        assertTrue(last.complete)
        assertTrue(last.copy(page = last.page.copy(loading = true, refreshing = true)).complete)
        assertFalse(last.copy(page = last.page.copy(loading = true)).complete)
    }

    private fun post(id: Long, publishedAt: String) = socialPost(id, publishedAt, SocialPostKind.REVIEW)
}
