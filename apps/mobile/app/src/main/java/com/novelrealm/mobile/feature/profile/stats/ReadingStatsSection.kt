package com.novelrealm.mobile.feature.profile.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.UserStatsResponse
import com.novelrealm.mobile.core.designsystem.settings.SettingsSection

private const val LINE_ALPHA = 0.5f
private const val DEAD_STREAK_ALPHA = 0.5f
private const val NO_STREAK = "—"
private const val FIGURE_LABEL_MAX_LINES = 2

private fun dayCount(days: Long): String = if (days <= 1) "$days jour" else "$days jours"

/** The accent colour marks a single thing, the current streak while it is alive, so that it stands out. */
@Composable
internal fun ReadingStatsSection(stats: UserStatsResponse, modifier: Modifier = Modifier) {
    SettingsSection(title = "Statistiques", modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        ) {
            Figure(stats.chaptersRead, "Chapitres lus", Modifier.weight(1f))
            FigureSeparator()
            Figure(stats.novelsFollowed, "Romans suivis", Modifier.weight(1f))
            FigureSeparator()
            Figure(stats.novelsCompleted, "Terminés", Modifier.weight(1f))
        }

        StatsDivider()
        StreakRow(stats.currentStreak)
        StatsDivider()
        StatRow("Meilleure série", dayCount(stats.longestStreak))
        StatsDivider()
        StatRow("Jours de lecture", dayCount(stats.readingDays))
        StatsDivider()
        StatRow("Chapitres en signet", "${stats.chaptersFavorited}")
    }
}

@Composable
private fun Figure(value: Long, label: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(
            text = "$value",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = FIGURE_LABEL_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun FigureSeparator() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = LINE_ALPHA)),
    )
}

/** Full width, unlike `SettingsDivider`, whose inset lines it up under the icons of settings rows: these have none. */
@Composable
private fun StatsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = LINE_ALPHA),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun StreakRow(currentStreak: Long) {
    val alive = currentStreak > 0
    val tint = if (alive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DEAD_STREAK_ALPHA)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Icon(
            Icons.Filled.LocalFireDepartment,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )

        Spacer(Modifier.width(10.dp))
        Text(
            text = "Série en cours",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = if (alive) dayCount(currentStreak) else NO_STREAK,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = if (alive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}
