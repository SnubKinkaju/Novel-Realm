// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.placeholder

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val STATIC_ARC = 0.75f

@Composable
fun LoadingScreen(modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val loading = stringResource(R.string.kit_loading_state)

        val status = Modifier.clearAndSetSemantics {
            contentDescription = loading
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        }

        if (owner.motion == NrMotion.Full) {
            CircularProgressIndicator(status)
        } else {
            CircularProgressIndicator(progress = { STATIC_ARC }, modifier = status)
        }
    }
}
