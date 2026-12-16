package com.novelrealm.mobile.feature.profile.stats

import com.novelrealm.client.model.MemberStatsResponse
import com.novelrealm.client.model.StatsPeriod
import com.novelrealm.mobile.core.data.communitybook.CommunityNovel
import com.novelrealm.mobile.core.network.ApiResult

/** The stats of each period once loaded, so that switching back shows them at once. */
data class ProfileStatsUiState(
    val owner: Boolean = false,
    val period: StatsPeriod = StatsPeriod.YEAR,
    val loaded: Map<StatsPeriod, MemberStatsResponse> = emptyMap(),
    val loading: Boolean = true,
    val error: ApiResult.Error? = null,
) {
    val stats: MemberStatsResponse? get() = loaded[period]

    val empty: Boolean get() = stats?.chaptersRead == 0L
}

sealed interface ProfileStatsAction {
    data class SelectPeriod(val period: StatsPeriod) : ProfileStatsAction
    data object Refresh : ProfileStatsAction
    data class OpenNovel(val novel: CommunityNovel) : ProfileStatsAction
}
