package com.novelrealm.mobile.feature.profile.activity

import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.ui.date.parseInstant
import com.novelrealm.mobile.feature.profile.paging.ProfilePage
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** The publications of one month, under the month's name. */
data class ActivityMonth(val label: String, val posts: List<SocialPostResponse>)

/** [memberSince], such as "mars 2026", closes the timeline once its last page is loaded. */
data class ProfileActivityUiState(
    val page: ProfilePage<SocialPostResponse> = ProfilePage(),
    val memberSince: String? = null,
) {
    val months: List<ActivityMonth> get() = activityMonths(page.items)

    val complete: Boolean get() = (!page.loading || page.refreshing) && page.error == null && page.cursor == null
}

sealed interface ProfileActivityAction {
    data class Load(val first: Boolean) : ProfileActivityAction
    data class Reveal(val id: Long) : ProfileActivityAction
    data class Open(val post: SocialPostResponse) : ProfileActivityAction
    data class OpenNovel(val novelId: Long) : ProfileActivityAction
}

private val french = Locale.FRENCH

/** The publications grouped by the month they were published in, in the zone of the reader, the newest first. */
internal fun activityMonths(posts: List<SocialPostResponse>,
    zone: ZoneId = ZoneId.systemDefault()): List<ActivityMonth> =
    posts.groupBy { monthLabel(it.publishedAt, zone) }.map { (label, month) -> ActivityMonth(label, month) }

private fun monthLabel(iso: String, zone: ZoneId): String {
    val date = parseInstant(iso)?.atZone(zone)?.toLocalDate() ?: return ""
    val month = date.month.getDisplayName(TextStyle.FULL_STANDALONE, french).replaceFirstChar { it.titlecase(french) }

    return "$month ${date.year}"
}
