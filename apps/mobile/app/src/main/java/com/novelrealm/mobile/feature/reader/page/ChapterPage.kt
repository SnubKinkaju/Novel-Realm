package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.novel.displayTitle
import com.novelrealm.mobile.core.ui.novel.titleNamesNumber
import com.novelrealm.mobile.core.ui.visibility.onContentVisible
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
    val next: ChapterResponse?,
    val display: PageDisplay,
    val isRead: Boolean = false,
    val opensAtTop: Boolean = false,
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

    val paragraphs = rememberComposedParagraphs(screen.blocks, content.opensAtTop, content.display.style)

    val chapterId = content.chapter.id
    val page = modifier.onContentVisible(chapterId) { onAction(ReaderAction.ChapterShown(chapterId)) }

    Column(modifier = page.padding(horizontal = content.display.style.horizontalPadding)) {
        Spacer(Modifier.height(NrSpace.xxl))
        content.display.style.appearance.ChapterHeading(chapter = content.chapter, wordCount = words, foreground =
            content.display.style.foreground)

        Spacer(Modifier.height(NrSpace.xxl + NrSpace.hair))
        ChapterTextPanel(screen = screen, display = content.display, paragraphs = paragraphs)

        // The end of the page waits for the whole text: placed after part of it, it would measure a wrong bottom.
        if (paragraphs == screen.blocks.size) {
            Spacer(Modifier.height(NrSpace.xxl + NrSpace.xl).onGloballyPositioned { screen.textBottom =
                it.positionInParent().y.toInt() })
            ChapterEndSection(content = content, screen = screen, onAction = onAction)

            Spacer(Modifier.height(NrSize.twoLineRow + NrSpace.md))
        }
    }
}

/**
 * The room the page leaves around itself, as Mihon's reader does: the system bars, or in full screen the camera alone,
 * the system bars coming and going there with the reader's. The reader's bars lay over the page, which never moves
 * when they show or hide.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun readerPageInsets(fullscreen: Boolean): WindowInsets =
    if (fullscreen) WindowInsets.displayCutout
    else WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)

/** A short gradient stroke parts the title from the text, without the stiffness of a full-width divider. */
@Composable
private fun NrAppearance.ChapterHeading(
    chapter: ChapterDetailResponse,
    wordCount: Int,
    foreground: Color,
) {
    val colors = this.colors
    val scheme = MaterialTheme.colorScheme
    val title = chapter.displayTitle
    Column {
        if (!titleNamesNumber(title, chapter.chapterNumber)) {
            BasicText(
                text = "CHAPITRE ${chapter.chapterNumber}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                    color = scheme.primary),
            )

            Spacer(Modifier.height(NrSpace.sm))
        }

        BasicText(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, color = foreground),
        )

        Spacer(Modifier.height(NrSpace.md + NrSpace.hair))
        Box(
            modifier = Modifier
                .width(NrSize.twoLineRow)
                .height(NrSpace.hair)
                .clip(NrShape.pill)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            colors.accentFill,
                            colors.accentFill.copy(alpha = 0f),
                        ),
                    ),
                ),
        )

        if (wordCount > 0) {
            Spacer(Modifier.height(NrSpace.md))
            CompositionLocalProvider(LocalContentColor provides foreground.copy(alpha = 0.74f)) {
                NrText(NrTextRole.Meta, "${readingMinutes(wordCount)} min de lecture")
            }
        }
    }
}
