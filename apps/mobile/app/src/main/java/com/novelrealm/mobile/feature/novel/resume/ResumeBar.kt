package com.novelrealm.mobile.feature.novel.resume

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider

@Composable
internal fun ResumeBar(target: ResumeTarget, actions: ResumeActions, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))) {
            NrDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.sm),
                horizontalArrangement = Arrangement.spacedBy(NrSpace.sm),
                verticalAlignment = Alignment.CenterVertically) {
                NrButton(NrButtonSpec(target.label.resolve(), icon = Icons.Filled.PlayArrow), actions.onResume,
                    Modifier.weight(1f))

                actions.onLocate?.let { locate ->
                    NrIconButton(NrIconButtonSpec(stringResource(R.string.novel_locate_chapter_description,
                        target.chapter.chapterNumber),
                        Icons.Outlined.MyLocation), locate)
                }
            }
        }
    }
}

/** [onLocate] is null when the filters hide the chapter, which leaves nothing to scroll to. */
data class ResumeActions(val onResume: () -> Unit, val onLocate: (() -> Unit)?)
