package com.novelrealm.mobile.core.designsystem.placeholder

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/** One loading block the size of what it stands for, such as a card being drawn; it pulses like [NrSkeleton]. */
@Composable
fun NrSkeletonBlock(modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    val pulse = rememberSkeletonPulse(owner)
    val color = MaterialTheme.colorScheme.surfaceVariant

    val loading = stringResource(R.string.kit_loading_state)

    Box(modifier.clearAndSetSemantics { contentDescription = loading }.drawBehind {
        drawRect(color, alpha = pulse.value)
    })
}
