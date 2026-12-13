package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.novel.displayTitle
import com.novelrealm.mobile.core.ui.novel.titleNamesNumber
import com.novelrealm.mobile.feature.reader.chapter.NO_COMMENT
import com.novelrealm.mobile.feature.reader.chapter.ReaderAction
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsPanel
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterDiscussion
import com.novelrealm.mobile.feature.reader.passage.text.OrphanedCommentsPanel
import com.novelrealm.mobile.feature.reader.passage.text.readingMinutes

/** A short gradient stroke parts the title from the text, without the stiffness of a full-width divider. */
@Composable
internal fun NrAppearance.ChapterHeading(
    chapter: ChapterDetailResponse,
    wordCount: Int,
    foreground: Color,
) {
    val colors = this.colors
    val scheme = MaterialTheme.colorScheme
    val title = chapter.displayTitle.resolve()
    val locale = LocalConfiguration.current.locales[0]
    Column {
        if (!titleNamesNumber(title, chapter.chapterNumber)) {
            BasicText(
                text = stringResource(R.string.reader_chapter_end_heading, chapter.chapterNumber).uppercase(locale),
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
                NrText(NrTextRole.Meta, pluralStringResource(R.plurals.reader_chapter_reading_time,
                    readingMinutes(wordCount), readingMinutes(wordCount)))
            }
        }
    }
}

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
    Box(Modifier.fillMaxWidth().padding(horizontal = inset).onPlaced {
        screen.discussionTop = it.positionInParent().y.toInt()
    }) {
        val revealed = screen.focus.requestedComment.takeIf { screen.focus.requestedBlock < 0 } ?: NO_COMMENT
        ChapterCommentsPanel(ChapterDiscussion(screen.chapterId, revealed), content.display.style,
            onOpenUser = { onAction(ReaderAction.OpenUser(it)) })
    }
}
