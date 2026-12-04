package com.novelrealm.mobile.feature.review.rating

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.ReviewSummaryResponse
import kotlin.math.roundToInt
import java.util.Locale

private val SummaryStarSize = 16.dp
private val BarHeight = 8.dp

@Composable
fun ReviewSummarySection(summary: ReviewSummaryResponse, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "%.1f".format(Locale.getDefault(), summary.average),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )

            RatingBar(rating = summary.average.roundToInt(), size = SummaryStarSize)
            Text(
                text = "${summary.count} avis",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.width(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            for (star in RatingRange.reversed()) {
                val count = summary.distribution[star.toString()] ?: 0L
                DistributionBar(
                    star = star,
                    count = count,
                    fraction = if (summary.count > 0) count.toFloat() / summary.count else 0f,
                )

                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun DistributionBar(star: Int, count: Long, fraction: Float) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = "$star", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(BarHeight)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(BarHeight)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }

        Spacer(Modifier.width(8.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
