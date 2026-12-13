package com.novelrealm.mobile.feature.review.rating

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.materialColors
import com.novelrealm.mobile.R

@Composable
internal fun ReviewSummarySection(average: Double?, count: Long, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val score = average?.let { "%.1f".format(locale, it) }
    val total = pluralStringResource(R.plurals.review_summary_count, count.toInt(), count)
    val description = if (score == null) total else stringResource(R.string.review_summary_description, score, total)
    val colors = materialColors()
    val scheme = MaterialTheme.colorScheme

    Row(modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.md)
        .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(NrSpace.sm), verticalAlignment = Alignment.CenterVertically) {
        if (score != null) {
            CompositionLocalProvider(LocalContentColor provides scheme.primary) {
                NrIcon(NrIconSpec(Icons.Filled.Star, size = NrSize.iconInline))
            }

            NrText(NrTextRole.Section, score)
        }

        CompositionLocalProvider(LocalContentColor provides colors.inkMuted) {
            NrText(NrTextRole.Secondary, total)
        }
    }
}
