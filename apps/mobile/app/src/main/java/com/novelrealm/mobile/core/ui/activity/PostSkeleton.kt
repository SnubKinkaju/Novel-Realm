package com.novelrealm.mobile.core.ui.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonBlock
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/**
 * Posts on their way, drawn in the anatomy of a post so that nothing moves when they come: the avatar, the name and
 * the age, two lines of words, a picture every third post, and the room of the actions. The blocks pulse, as the kit's
 * skeletons do.
 */
@Composable
fun PostSkeleton(modifier: Modifier = Modifier, rows: Int = ROWS) {
    val loading = stringResource(R.string.kit_loading_state)

    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = loading }) {
        repeat(rows) { index -> SkeletonRow(withMedia = index % MEDIA_EVERY == MEDIA_EVERY - 1) }
    }
}

@Composable
private fun SkeletonRow(withMedia: Boolean) {
    val bar = Modifier.height(BAR).clip(NrShape.tiny)

    Row(Modifier.fillMaxWidth().padding(start = NrSpace.lg, end = NrSpace.lg, top = NrSpace.md, bottom = NrSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        NrSkeletonBlock(Modifier.size(AVATAR).clip(NrShape.circle))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TEXT_GAP)) {
            Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
                NrSkeletonBlock(bar.size(NAME, BAR))
                NrSkeletonBlock(bar.size(TIME, BAR))
            }

            NrSkeletonBlock(bar.fillMaxWidth())
            NrSkeletonBlock(bar.fillMaxWidth(SHORT_LINE))

            if (withMedia) {
                NrSkeletonBlock(Modifier.padding(top = NrSpace.xs).fillMaxWidth().aspectRatio(MEDIA_RATIO)
                    .clip(NrShape.medium))
            }

            Spacer(Modifier.height(NrSize.iconState))
        }
    }
}

private const val ROWS = 6
private const val MEDIA_EVERY = 3
private const val SHORT_LINE = 0.72f
private const val MEDIA_RATIO = 16f / 9f
private val BAR = NrSpace.md
private val NAME = NrSocialGeometry.nameWidth
private val TIME = NrSpace.section
private val TEXT_GAP = NrSocialGeometry.lineGap
