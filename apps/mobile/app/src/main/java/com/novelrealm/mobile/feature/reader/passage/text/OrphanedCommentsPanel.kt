package com.novelrealm.mobile.ui.reader.chapter.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.ui.reader.comment.discussion.ChapterCommentsSection

/** The side inset the end-of-chapter buttons keep even when the text runs to the screen edge. */
private val ButtonMinimumInset = 14.dp

/**
 * The end of the chapter: its label, the way to the neighbouring chapters, then the discussion. The discussion comes
 * after the navigation, since "next chapter" is the action expected at the end of a reading.
 */
@Composable
internal fun ColumnScope.ChapterEnd(
    content: ChapterPageContent,
    actions: ChapterPageActions,
) {
    val foreground = content.display.style.foreground
    val buttonInset = (ButtonMinimumInset - content.display.style.horizontalPadding).coerceAtLeast(0.dp)

    EndOfChapterLabel(foreground = foreground)
    ChapterNavigation(content = content, actions = actions, inset = buttonInset)

    Spacer(Modifier.height(34.dp))

    // The orphaned messages sit right before the discussion: they are messages, and they can no longer sit in the
    // text, which is precisely what they lost.
    if (content.orphanedComments > 0) {
        OrphanedCommentsNote(
            count = content.orphanedComments,
            foreground = foreground,
            modifier = Modifier.padding(horizontal = buttonInset),
        )

        Spacer(Modifier.height(18.dp))
    }

    ChapterCommentsSection(
        state = content.comments,
        foreground = foreground,
        actions = actions.comments,
        modifier = Modifier.padding(horizontal = buttonInset),
    )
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

/**
 * A passage message hangs on the fingerprint of the text it comments: once a chapter is ingested again with that text
 * changed, the server sets the message aside. Counting them is the minimum, since silence would suggest they were
 * deleted; showing them would require saying what they are about, which is exactly what was lost.
 */
@Composable
private fun OrphanedCommentsNote(
    count: Long,
    foreground: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = Icons.Outlined.LinkOff,
            contentDescription = null,
            tint = foreground.copy(alpha = 0.35f),
            // The padding comes before the size: the other way round would crop the icon instead of shifting it.
            modifier = Modifier.padding(top = 1.dp).size(15.dp),
        )

        Spacer(Modifier.width(9.dp))
        Column {
            Text(
                text = if (count > 1) "$count messages ont perdu leur passage" else "1 message a perdu son passage",
                style = MaterialTheme.typography.bodySmall,
                color = foreground.copy(alpha = 0.5f),
            )

            Spacer(Modifier.height(2.dp))
            Text(
                text = "Le texte qu'ils commentaient n'est plus dans ce chapitre.",
                style = MaterialTheme.typography.bodySmall,
                color = foreground.copy(alpha = 0.32f),
            )
        }
    }
}
