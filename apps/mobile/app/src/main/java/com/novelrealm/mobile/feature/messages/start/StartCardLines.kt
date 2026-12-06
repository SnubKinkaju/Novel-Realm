package com.novelrealm.mobile.feature.messages.start

import com.novelrealm.client.model.CommonNovelsResponse
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.MemberRelationStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SinceFormat = DateTimeFormatter.ofPattern("MMM yyyy", Locale.FRANCE)

/** « Vous vous suivez », « Vous suit », « Dans vos abonnements », or nothing. */
internal fun relationLine(profile: MemberProfileResponse): String? {
    val following = profile.member.relation == MemberRelationStatus.FOLLOWING

    return when {
        following && profile.followsYou -> "Vous vous suivez"
        profile.followsYou -> "Vous suit"
        following -> "Dans vos abonnements"
        else -> null
    }
}

/** « Vous suit · 124 abonnés · depuis mars 2025 », each part only when the profile gives it. */
internal fun startContext(profile: MemberProfileResponse, zone: ZoneId): String {
    val followers = profile.followerCount?.let { if (it < 2L) "$it abonné" else "$it abonnés" }
    val since = profile.memberSince?.let { runCatching { Instant.parse(it) }.getOrNull() }
        ?.let { "depuis ${SinceFormat.format(it.atZone(zone))}" }

    return listOfNotNull(relationLine(profile), followers, since).joinToString(" · ")
}

internal fun commonCount(count: Long): String = if (count < 2L) "$count roman en commun" else "$count romans en commun"

/** « Shadow Slave », « Shadow Slave et Kill the Sun », « Shadow Slave, Kill the Sun et 3 autres ». */
internal fun commonTitles(common: CommonNovelsResponse): String {
    val titles = common.novels.map { it.title }
    val others = common.count - 2

    return when {
        titles.size <= 1 -> titles.firstOrNull().orEmpty()
        common.count == 2L -> "${titles[0]} et ${titles[1]}"
        others == 1L -> "${titles[0]}, ${titles[1]} et 1 autre"
        else -> "${titles[0]}, ${titles[1]} et $others autres"
    }
}
