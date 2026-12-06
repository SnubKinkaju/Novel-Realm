package com.novelrealm.mobile.feature.profile.stats

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.client.model.MemberStatsResponse
import com.novelrealm.client.model.StatsPeriod
import com.novelrealm.mobile.core.data.account.memberMessage
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.chip.NrFilterPills
import com.novelrealm.mobile.core.designsystem.choice.NrChoice
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceGroup
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeleton
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.feature.profile.content.TabPlaceholder

private val Periods = listOf(NrChoice(StatsPeriod.YEAR, "Cette année"), NrChoice(StatsPeriod.ALL, "Depuis le début"))

/**
 * The reading stats of a profile: the figures of the period, then its charts. [list] is hoisted so that the panel can
 * bring it back to the top.
 */
@Composable
internal fun ProfileStatsTab(state: ProfileStatsUiState, onAction: (ProfileStatsAction) -> Unit,
    contentPadding: PaddingValues, list: LazyListState = rememberLazyListState()) {
    val stats = state.stats

    LazyColumn(Modifier.fillMaxSize(), list,
        PaddingValues(top = NrSpace.sm, bottom = NrSpace.hero + contentPadding.calculateBottomPadding())) {
        item(key = "period") {
            NrFilterPills(NrChoiceGroup(Periods, state.period), { onAction(ProfileStatsAction.SelectPeriod(it)) },
                Modifier.padding(horizontal = NrSpace.lg))
        }

        when {
            stats != null && state.empty -> item(key = "empty") {
                TabPlaceholder(Icons.Outlined.BarChart, "Aucune lecture sur cette période")
            }

            stats != null -> sections(stats) { onAction(ProfileStatsAction.OpenNovel(it)) }
            state.error != null -> item(key = "error") {
                TabPlaceholder(Icons.Outlined.BarChart, state.error.memberMessage())
                NrButton(NrButtonSpec("Réessayer", NrButtonKind.Text), { onAction(ProfileStatsAction.Refresh) })
            }
            else -> item(key = "loading") { NrSkeleton(NrSkeletonPattern.Text) }
        }
    }
}

private fun LazyListScope.sections(stats: MemberStatsResponse, onNovel: (Long) -> Unit) {
    item(key = "overview") { StatsSection("Vue d’ensemble") { StatsOverview(stats) } }
    item(key = "months") { StatsMonths(stats) }
    item(key = "calendar") { StatsCalendar(stats) }
    item(key = "genres") { StatsGenres(stats) }
    item(key = "novels") { StatsNovels(stats, onNovel) }
    item(key = "moment") { StatsMoment(stats) }
}
