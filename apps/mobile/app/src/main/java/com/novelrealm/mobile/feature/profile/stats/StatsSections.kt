package com.novelrealm.mobile.feature.profile.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.MemberStatsResponse
import com.novelrealm.client.model.StatsNovelResponse
import com.novelrealm.mobile.core.designsystem.chart.NrBarChart
import com.novelrealm.mobile.core.designsystem.chart.NrHeatmap
import com.novelrealm.mobile.core.designsystem.chart.NrShareBar
import com.novelrealm.mobile.core.designsystem.chart.NrStat
import com.novelrealm.mobile.core.designsystem.chart.NrStatFigure
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover

private val CoverWidth = 40.dp

/** A titled block of the stats, with the gutters of the page. */
@Composable
internal fun StatsSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

/** The figures of the period; the owner also sees the run of days they are on and their longest. */
@Composable
internal fun StatsOverview(stats: MemberStatsResponse) {
    val figures = listOfNotNull(
        NrStat(stats.chaptersRead.toString(), "Chapitres lus"),
        NrStat(stats.novelsCompleted.toString(), "Romans terminés"),
        NrStat(stats.readingDays.toString(), "Jours de lecture"),
        stats.currentStreak?.let {
            NrStat(days(it), "Série en cours", Icons.Outlined.LocalFireDepartment, MaterialTheme.colorScheme.tertiary)
        },
        stats.longestStreak?.let { NrStat(days(it), "Record", Icons.Outlined.EmojiEvents) },
    )

    Column(verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        figures.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
                pair.forEach { FigureTile(it, Modifier.weight(1f)) }

                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FigureTile(stat: NrStat, modifier: Modifier = Modifier) {
    NrSurface(NrSurfaceSpec(NrSurfaceRole.Subtle, NrShape.medium), modifier) {
        NrStatFigure(stat, Modifier.padding(horizontal = NrSpace.md, vertical = NrSpace.xs))
    }
}

@Composable
internal fun StatsMonths(stats: MemberStatsResponse) {
    StatsSection("Chaque mois") { NrBarChart(monthBars(stats), monthsSummary(stats)) }
}

/** The last six months day by day; only the owner sees it. */
@Composable
internal fun StatsCalendar(stats: MemberStatsResponse) {
    val days = stats.days ?: return
    val active = days.count { it.chapters > 0 }

    StatsSection("Calendrier") {
        NrHeatmap(calendar(days), "Lecture sur six mois : ${days(active.toLong())} sur ${days.size}")
    }
}

@Composable
internal fun StatsGenres(stats: MemberStatsResponse) {
    if (stats.genres.isEmpty()) return

    StatsSection("Genres") { NrShareBar(genreShares(stats)) }
}

@Composable
internal fun StatsNovels(stats: MemberStatsResponse, onNovel: (Long) -> Unit) {
    if (stats.topNovels.isEmpty()) return

    StatsSection("Romans les plus lus") {
        stats.topNovels.forEachIndexed { rank, novel -> TopNovel(rank + 1, novel) { onNovel(novel.novelId) } }
    }
}

@Composable
private fun TopNovel(rank: Int, novel: StatsNovelResponse, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = NrSize.touch).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        Text("$rank", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        NovelCover(novel.coverImageUrl, null, Modifier.width(CoverWidth),
            CoverFrame(shape = NrShape.tiny, fallbackTitle = novel.title))
        Column(Modifier.weight(1f)) {
            Text(novel.title, style = MaterialTheme.typography.titleSmall, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            NrText(NrTextRole.Meta, chapters(novel.chapters))
        }
    }
}

/** The hours the owner reads at, and the part of the day they read the most in. */
@Composable
internal fun StatsMoment(stats: MemberStatsResponse) {
    val hours = stats.hours ?: return
    val moment = readingMoment(hours) ?: return

    StatsSection("Moment de lecture") {
        NrText(NrTextRole.Body, moment.verdict)
        NrBarChart(hourBars(hours), "Chapitres lus par heure, ${moment.verdict.lowercase()}")
    }
}
