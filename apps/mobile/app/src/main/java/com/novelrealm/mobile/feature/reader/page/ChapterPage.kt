package com.novelrealm.mobile.ui.reader.chapter.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import com.novelrealm.mobile.data.remote.dto.catalog.displayTitle
import com.novelrealm.mobile.data.remote.dto.passage.BlockActivityDto
import com.novelrealm.mobile.ui.reader.appearance.ReaderStyle
import com.novelrealm.mobile.ui.reader.chapter.controls.ReaderTopBarHeight
import com.novelrealm.mobile.ui.reader.comment.discussion.ChapterCommentsActions
import com.novelrealm.mobile.ui.reader.comment.discussion.ChapterCommentsUiState

/** Below this opacity a fading highlight is no longer drawn. */
private const val VISIBLE_HIGHLIGHT_ALPHA = 0.01f

data class PageDisplay(
    val style: ReaderStyle,
    val showInTextComments: Boolean,
    val showInTextReactions: Boolean,
)

/** The block highlighted after "go to passage", and how visible its fading highlight still is. */
data class BlockHighlight(val block: Int = NO_BLOCK, val alpha: Float = 0f) {

    /** The highlight opacity of a block, or null when the block is not highlighted. */
    fun alphaOf(index: Int): Float? = alpha.takeIf { index == block && alpha > VISIBLE_HIGHLIGHT_ALPHA }
}

data class ChapterPageContent(
    val chapter: ChapterDetailDto,
    val previous: ChapterDto?,
    val next: ChapterDto?,
    val comments: ChapterCommentsUiState,
    val activity: Map<Int, BlockActivityDto>,
    /** Passage messages whose anchor no longer finds its paragraph. */
    val orphanedComments: Long,
    val display: PageDisplay,
    val highlight: BlockHighlight,
)

data class ChapterPageActions(
    val onOpenPrevious: () -> Unit,
    val onOpenNext: () -> Unit,
    /** The tap of the page, which the paragraphs reproduce since they catch their own gestures. */
    val onSurfaceTap: () -> Unit,
    val onBlockOffset: (index: Int, y: Int) -> Unit,
    val onOpenThread: (index: Int) -> Unit,
    val onReactToBlock: (index: Int, emoji: String) -> Unit,
    val onReactionErrorShown: () -> Unit,
    val comments: ChapterCommentsActions,
)

@Composable
fun ChapterPage(
    content: ChapterPageContent,
    actions: ChapterPageActions,
    modifier: Modifier = Modifier,
) {
    val text = content.chapter.content
    val paragraphs = remember(text) { readerBlocks(text) }
    val words = remember(text) { wordCount(text) }

    Column(modifier = modifier.padding(horizontal = content.display.style.horizontalPadding)) {
        Spacer(Modifier.statusBarsPadding())
        Spacer(Modifier.height(ReaderTopBarHeight))
        ChapterHeading(chapter = content.chapter, wordCount = words, foreground = content.display.style.foreground)

        Spacer(Modifier.height(26.dp))
        ChapterParagraphs(paragraphs = paragraphs, content = content, actions = actions)

        Spacer(Modifier.height(44.dp))
        ChapterEnd(content = content, actions = actions)

        Spacer(Modifier.height(28.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

/**
 * The paragraphs sit directly in the scrolling column: the offset each one reports is then its scroll target, which
 * "go to passage" relies on.
 */
@Composable
private fun ColumnScope.ChapterParagraphs(
    paragraphs: List<String>,
    content: ChapterPageContent,
    actions: ChapterPageActions,
) {
    // Switching the reactions off closes the bar or picker left open, and switching them on starts closed.
    val reactions = remember(content.display.showInTextReactions) { ParagraphReactionsState() }

    paragraphs.forEachIndexed { index, text ->
        if (index > 0) Spacer(Modifier.height(content.display.style.paragraphSpacing))
        ChapterParagraph(
            paragraph = ParagraphContent(
                index = index,
                text = text,
                highlightAlpha = content.highlight.alphaOf(index),
                activity = content.activity[index],
            ),
            display = content.display,
            reactions = reactions,
            actions = actions,
        )
    }
}

/** A short gradient stroke parts the title from the text, without the stiffness of a full-width divider. */
@Composable
private fun ChapterHeading(
    chapter: ChapterDetailDto,
    wordCount: Int,
    foreground: Color,
) {
    Column {
        Text(
            text = "CHAPITRE ${chapter.chapterNumber}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            color = MaterialTheme.colorScheme.primary,
        )

        Spacer(Modifier.height(8.dp))
        Text(
            text = chapter.displayTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = foreground,
        )

        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0f),
                        ),
                    ),
                ),
        )

        if (wordCount > 0) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "$wordCount mots · ${readingMinutes(wordCount)} min de lecture",
                style = MaterialTheme.typography.labelMedium,
                color = foreground.copy(alpha = 0.5f),
            )
        }
    }
}
