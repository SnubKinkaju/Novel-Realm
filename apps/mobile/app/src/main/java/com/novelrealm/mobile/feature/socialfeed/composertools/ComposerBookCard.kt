package com.novelrealm.mobile.feature.socialfeed.composertools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.network.resolveImageUrl
import com.novelrealm.mobile.core.ui.bookcard.BookCardFrame
import com.novelrealm.mobile.core.ui.bookcard.BookCardSize

/** The novel a post names, as its card shows it: the title, the cover, and « Ch. 9 · Le phare » or « Roman entier ». */
data class BookCardLine(val title: String, val cover: String?, val line: UiText)

/** What the card does: a tap on it changes the chapter, its cross removes the novel. */
data class BookCardEvents(val changeChapter: () -> Unit, val remove: () -> Unit)

/** Who will see the post, said quietly under it; in the accent when the member [declared] it a spoiler. */
data class AudienceLine(val text: UiText, val declared: Boolean = false)

/**
 * The novel under the words of the post, in the frame of the book cards of posts and messages: the cover, the title,
 * the chapter with a chevron that says a tap changes it, and a cross.
 */
@Composable
fun ComposerBookCard(card: BookCardLine, events: BookCardEvents, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    BookCardFrame(modifier.fillMaxWidth(), BookCardSize.Inline.inset, events.changeChapter) {
        Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.md), verticalAlignment = Alignment.CenterVertically) {
            BookThumb(card.cover)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NrSpace.hair)) {
                NrText(NrTextRole.Item, card.title,
                    options = NrTextOptions(color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NrText(NrTextRole.Secondary, card.line.resolve(), Modifier.weight(1f, fill = false),
                        NrTextOptions(color = colors.onSurfaceVariant, maxLines = 1,
                            overflow = TextOverflow.Ellipsis))
                    NrIcon(NrIconSpec(Icons.Outlined.ExpandMore, null), Modifier.size(NrSize.iconMeta),
                        tint = colors.onSurfaceVariant)
                }
            }

            NrIconButton(NrIconButtonSpec(
                stringResource(com.novelrealm.mobile.R.string.feed_remove_novel_description), Icons.Outlined.Close,
            ), events.remove)
        }
    }
}

/** A cover the size of a book in a list row, the book glyph while it loads or when the novel has none. */
@Composable
internal fun BookThumb(cover: String?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Box(modifier.width(BookCardSize.Inline.cover).aspectRatio(NrLayout.coverRatio).clip(NrShape.small)
        .background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
        NrIcon(NrIconSpec(Icons.AutoMirrored.Outlined.MenuBook, null), Modifier.size(NrSize.iconInline),
            tint = colors.onSurfaceVariant)
        cover?.let {
            AsyncImage(resolveImageUrl(it), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** The line under the post: the crossed eye and the accent while declared a spoiler, the muted words otherwise. */
@Composable
fun ComposerAudience(line: AudienceLine, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint = if (line.declared) colors.primary else colors.onSurfaceVariant

    Row(modifier, Arrangement.spacedBy(NrSpace.xs), Alignment.CenterVertically) {
        NrIcon(NrIconSpec(Icons.Outlined.VisibilityOff, null), Modifier.size(NrSize.iconMeta), tint = tint)
        NrText(NrTextRole.Detail, line.text.resolve(), options = NrTextOptions(color = tint))
    }
}
