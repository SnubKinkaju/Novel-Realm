package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.feature.reader.chapter.NO_COMMENT
import com.novelrealm.mobile.feature.reader.chapter.ReaderAction
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsPanel
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterDiscussion
import com.novelrealm.mobile.feature.reader.passage.text.OrphanedCommentsPanel

@Composable
internal fun ColumnScope.ChapterEndSection(
    content: ChapterPageContent,
    screen: ReaderScreenState,
    onAction: (ReaderAction) -> Unit,
) {
    val inset = (NrSpace.lg - content.display.style.horizontalPadding).coerceAtLeast(NrSpace.none)

    NrDivider(Modifier.fillMaxWidth())
    Spacer(Modifier.height(NrSpace.xl))
    ChapterNavigation(content, onAction, Modifier.padding(horizontal = inset), owner = content.display.style.appearance)
    Spacer(Modifier.height(NrSpace.xxl))
    OrphanedCommentsPanel(screen.chapterId, content.display.style.foreground, Modifier.padding(horizontal = inset))
    Box(Modifier.fillMaxWidth().padding(horizontal = inset).onGloballyPositioned {
        screen.discussionTop = it.positionInParent().y.toInt()
    }) {
        val revealed = screen.focus.requestedComment.takeIf { screen.focus.requestedBlock < 0 } ?: NO_COMMENT
        ChapterCommentsPanel(ChapterDiscussion(screen.chapterId, revealed), content.display.style,
            onOpenUser = { onAction(ReaderAction.OpenUser(it)) })
    }
}
