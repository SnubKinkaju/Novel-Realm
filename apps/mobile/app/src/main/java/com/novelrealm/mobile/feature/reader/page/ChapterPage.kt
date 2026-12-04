package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.ui.novel.displayTitle
import com.novelrealm.mobile.feature.reader.chapter.ReaderAction
import com.novelrealm.mobile.feature.reader.passage.text.ChapterTextPanel
import com.novelrealm.mobile.feature.reader.passage.text.readingMinutes
import com.novelrealm.mobile.feature.reader.passage.text.wordCount
import com.novelrealm.mobile.feature.reader.style.ReaderStyle

data class PageDisplay(
    val style: ReaderStyle,
    val showInTextComments: Boolean,
    val showInTextReactions: Boolean,
)

data class ChapterPageContent(
    val chapter: ChapterDetailResponse,
    val previous: ChapterResponse?,
    val next: ChapterResponse?,
    val display: PageDisplay,
)

@Composable
fun ChapterPage(
    content: ChapterPageContent,
    screen: ReaderScreenState,
    onAction: (ReaderAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = content.chapter.content
    val words = remember(text) { wordCount(text) }

    Column(modifier = modifier.padding(horizontal = content.display.style.horizontalPadding)) {
        Spacer(Modifier.statusBarsPadding())
        Spacer(Modifier.height(ReaderTopBarHeight))
        ChapterHeading(chapter = content.chapter, wordCount = words, foreground = content.display.style.foreground)

        Spacer(Modifier.height(26.dp))
        ChapterTextPanel(screen = screen, display = content.display)

        Spacer(Modifier.height(44.dp))
        ChapterEndSection(content = content, chapterId = screen.chapterId, onAction = onAction)

        Spacer(Modifier.height(28.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

/** A short gradient stroke parts the title from the text, without the stiffness of a full-width divider. */
@Composable
private fun ChapterHeading(
    chapter: ChapterDetailResponse,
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
