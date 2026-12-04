package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.feature.reader.chapter.ReaderAction
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsPanel
import com.novelrealm.mobile.feature.reader.passage.text.OrphanedCommentsPanel

/** The side inset the end-of-chapter buttons keep even when the text runs to the screen edge. */
private val ButtonMinimumInset = 14.dp

/**
 * The end of the chapter: its label, the way to the neighbouring chapters, then the discussion. The discussion comes
 * after the navigation, since "next chapter" is the action expected at the end of a reading.
 */
@Composable
internal fun ColumnScope.ChapterEndSection(
    content: ChapterPageContent,
    chapterId: Long,
    onAction: (ReaderAction) -> Unit,
) {
    val foreground = content.display.style.foreground
    val buttonInset = (ButtonMinimumInset - content.display.style.horizontalPadding).coerceAtLeast(0.dp)

    EndOfChapterLabel(foreground = foreground)
    ChapterNavigation(content = content, onAction = onAction, inset = buttonInset)

    Spacer(Modifier.height(34.dp))
    OrphanedCommentsPanel(
        chapterId = chapterId,
        foreground = foreground,
        modifier = Modifier.padding(horizontal = buttonInset),
    )

    Box(modifier = Modifier.padding(horizontal = buttonInset)) {
        ChapterCommentsPanel(
            chapterId = chapterId,
            foreground = foreground,
            onOpenUser = { userId -> onAction(ReaderAction.OpenUser(userId)) },
        )
    }
}

@Composable
private fun EndOfChapterLabel(foreground: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        DividerLine(color = foreground.copy(alpha = 0.18f), modifier = Modifier.weight(1f))
        Text(
            text = "FIN DU CHAPITRE",
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.5.sp,
            color = foreground.copy(alpha = 0.45f),
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        DividerLine(color = foreground.copy(alpha = 0.18f), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DividerLine(color: Color, modifier: Modifier = Modifier) {
    Box(modifier = modifier.height(1.dp).background(color))
}
