package com.novelrealm.mobile.core.ui.activity

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.novelrealm.client.model.PostBookResponse
import com.novelrealm.client.model.SocialPostKind
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.designsystem.theme.post
import com.novelrealm.mobile.core.designsystem.veil.veilOf
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.bookcard.BookCard
import com.novelrealm.mobile.core.ui.bookcard.BookCardContent
import com.novelrealm.mobile.core.ui.bookcard.BookCardSize
import com.novelrealm.mobile.core.ui.date.compactTimeLabel
import com.novelrealm.mobile.core.ui.date.rememberDatePatterns
import com.novelrealm.mobile.core.ui.novel.chapterLine

/**
 * A post of a timeline in X's skeleton: the avatar in its gutter, then one column of the name and the age, the words,
 * the media, the card of its book and the actions. The post itself has no card, no border and no divider: posts part
 * by the air under their actions. A tap opens the post at once, a long press anywhere opens its menu. A post beyond
 * the reader's progress, or marked as a spoiler by its author, keeps its author, its book and its actions, and shows
 * one line in place of the rest; the server is asked only for what it withheld.
 */
@Composable
fun ActivityArticle(post: SocialPostResponse, events: ArticleEvents, modifier: Modifier = Modifier) {
    val press = remember { MutableInteractionSource() }
    val words = Modifier.articleGestures(events, press, null)
    var unveiled by rememberSaveable(post.id) { mutableStateOf(false) }
    val veil = veilOf(post.spoilerHidden, post.spoiler, post.mine, unveiled)

    Column(modifier.fillMaxWidth().articleGestures(events, press, LocalIndication.current)
        .padding(start = NrSpace.lg, end = NrSpace.lg, top = NrSpace.md, bottom = NrSpace.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
            PostAvatar(post, AVATAR, events.author)
            Column(Modifier.weight(1f)) {
                NameLine(post, events.author, words)

                if (veil != null) {
                    PostVeil(veil, {
                        unveiled = true

                        if (post.spoilerHidden) events.reveal()
                    }, Modifier.padding(top = NrSpace.hair))
                } else {
                    Column(Modifier.padding(top = NrSpace.hair).then(words)) { PostBody(post, events) }
                }

                post.bookCard()?.let { book ->
                    PostBookCard(book, post.content?.rating, events.book, Modifier.padding(top = NrSpace.sm))
                }

                Box(Modifier.padding(top = NrSpace.xs)) { PostActionRow(post, events) }
            }
        }
    }
}

/**
 * What a post answers to: its author; its book, which opens the novel; its card or its images, which [media] opens in
 * the viewer at the one tapped, never in the reader; the veil; the heart; the post itself; [reply], which opens it
 * ready to answer; [send], which sends it in a message; [share], the system's sheet; and the long press that opens its
 * menu, absent where the post has none. [card] prints the card of a quote as La Forge draws it, so many pixels wide;
 * where it is absent or fails, its box says so.
 */
data class ArticleEvents(
    val author: () -> Unit,
    val book: () -> Unit,
    val media: (Int) -> Unit,
    val reveal: () -> Unit,
    val react: () -> Unit,
    val open: () -> Unit,
    val menu: (() -> Unit)? = null,
    val card: (suspend (Int) -> Bitmap?)? = null,
    val reply: () -> Unit = open,
    val share: (() -> Unit)? = null,
    val send: (() -> Unit)? = null,
)

/**
 * A tap opens the post, a long press its menu. The name line and the words answer too, with the ripple of the whole
 * row through [press]: Android widens a small target such as the pseudo to 48 dp, and without a target of their own
 * the first line of the words opened the profile.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
@ReadOnlyComposable
private fun Modifier.articleGestures(events: ArticleEvents, press: MutableInteractionSource,
    indication: Indication?): Modifier = combinedClickable(
    interactionSource = press,
    indication = indication,
    onClickLabel = stringResource(R.string.ui_post_open_description),
    onLongClickLabel = events.menu?.let { stringResource(R.string.ui_post_actions_description) },
    onLongClick = events.menu,
    onClick = events.open,
)

/** The author's face, which opens their profile. */
@Composable
fun PostAvatar(post: SocialPostResponse, size: Dp, open: () -> Unit, modifier: Modifier = Modifier) {
    val author = post.author

    UserAvatar(AvatarIdentity(author.id, author.pseudo, author.avatarUrl), size,
        modifier.clip(NrShape.circle).clickable(onClickLabel = stringResource(R.string.common_view_profile),
            onClick = open))
}

/** « LinaMoreau · 12 min » on one line: the pseudo, which opens the profile, cut before the age is. */
@Composable
private fun NameLine(post: SocialPostResponse, open: () -> Unit, modifier: Modifier = Modifier) {
    val colors = materialAppearance().colors

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        NrText(NrTextRole.PostName, post.author.pseudo, Modifier.weight(1f, fill = false).clip(NrShape.small)
            .clickable(onClickLabel = stringResource(R.string.common_view_profile), onClick = open),
            NrTextOptions(color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis))
        NrText(NrTextRole.Post, " · " + compactTimeLabel(post.publishedAt, rememberDatePatterns()).resolve(),
            options = NrTextOptions(color = colors.inkMuted, maxLines = 1))
    }
}

/** The book a post shows as a card: none for a quote, whose own card already names its novel and chapter. */
fun SocialPostResponse.bookCard(): PostBookResponse? = book.takeUnless { kind == SocialPostKind.QUOTE }

/**
 * The book of a post as a card under its words and media, as a message shares a novel: the cover, the title, then
 * « Chapitre 12 · L'éveil » for a chapter or the author for the whole novel, with the stars of a review. A veiled post
 * keeps it: the title and the chapter's number spoil nothing. A tap opens the novel, never the chapter.
 */
@Composable
fun PostBookCard(book: PostBookResponse, rating: Int?, open: () -> Unit, modifier: Modifier = Modifier) {
    BookCard(BookCardContent(book.coverImageUrl, book.title, bookCardLine(book).resolve(), rating),
        modifier.fillMaxWidth(),
        BookCardSize.Inline, open)
}

/** « Chapitre 12 · L'éveil » for a chapter, « Chapitre 12 » while veiled, else the novel's author, else « Roman ». */
internal fun bookCardLine(book: PostBookResponse): UiText =
    book.chapterNumber?.let { chapterLine(book.chapterTitle.orEmpty(), it) } ?: book.author?.let { UiText.Raw(it) }
        ?: UiText.Resource(R.string.common_novel_label)

/** The avatar of a post in a timeline, on its page and in the composer. */
internal val AVATAR = NrSocialGeometry.avatar
