package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.feature.reader.chapter.ReaderAction
import com.novelrealm.mobile.feature.reader.chapter.displayTitle

@Composable
internal fun ChapterNavigation(
    content: ChapterPageContent,
    onAction: (ReaderAction) -> Unit,
    modifier: Modifier = Modifier,
    owner: NrAppearance = materialAppearance(),
) {
    if (content.next != null) {
        owner.ChapterNavigationCard(content.next, onClick = {
            onAction(ReaderAction.Finish)
            onAction(ReaderAction.OpenNext)
        }, modifier = modifier)
    } else {
        val label = stringResource(if (content.isRead) R.string.reader_chapter_close_label
            else R.string.reader_chapter_finish_label)
        NrButton(NrButtonSpec(label), { onAction(if (content.isRead) ReaderAction.Back else ReaderAction.Finish) },
            modifier.fillMaxWidth(), owner = owner)
    }
}

@Composable
private fun NrAppearance.ChapterNavigationCard(chapter: Chapter, onClick: () -> Unit, modifier: Modifier =
    Modifier) {
    val colors = this.colors
    CompositionLocalProvider(LocalContentColor provides colors.onAccentFill) {
        Row(
            modifier.fillMaxWidth().clip(NrShape.large).background(colors.accentFill)
                .clickable(role = Role.Button,
                    onClickLabel = stringResource(R.string.reader_chapter_next_label), onClick = onClick)
                .heightIn(min = NrSize.twoLineRow).padding(NrSpace.lg, NrSpace.md),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.md),
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                NrText(NrTextRole.Meta, stringResource(R.string.reader_chapter_next_label))
                NrText(NrTextRole.Item, chapter.displayTitle.resolve())
            }

            NrIcon(NrIconSpec(Icons.AutoMirrored.Filled.KeyboardArrowRight))
        }
    }
}
