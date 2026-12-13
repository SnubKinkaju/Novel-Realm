package com.novelrealm.mobile.feature.socialfeed.post

import com.novelrealm.mobile.core.designsystem.text.resolve
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.designsystem.theme.postFocusName
import com.novelrealm.mobile.core.designsystem.veil.veilOf
import com.novelrealm.mobile.core.ui.activity.AVATAR
import com.novelrealm.mobile.core.ui.activity.ArticleEvents
import com.novelrealm.mobile.core.ui.activity.PostActionRow
import com.novelrealm.mobile.core.ui.activity.PostActionScale
import com.novelrealm.mobile.core.ui.activity.PostAvatar
import com.novelrealm.mobile.core.ui.activity.PostBody
import com.novelrealm.mobile.core.ui.activity.PostBookCard
import com.novelrealm.mobile.core.ui.activity.bookCard
import com.novelrealm.mobile.core.ui.activity.PostVeil
import com.novelrealm.mobile.core.ui.date.fullTimeLabel
import com.novelrealm.mobile.core.ui.date.rememberDatePatterns

/**
 * The post a page is about, as X shows a post on its own: the author, the words in the larger size, never cut and
 * selectable, the media across the page, the card of its book, the full date, the actions, and the one line that parts
 * it from the replies. A veiled post keeps its author, its book and its actions, and says its replies are veiled with
 * it.
 */
@Composable
internal fun FocusedPost(post: SocialPostResponse, events: ArticleEvents) {
    var unveiled by rememberSaveable(post.id) { mutableStateOf(false) }
    val veil = veilOf(post.spoilerHidden, post.spoiler, post.mine, unveiled)
    val reveal = {
        unveiled = true

        if (post.spoilerHidden) events.reveal()
    }

    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = NrSpace.lg, end = NrSpace.lg, top = NrSpace.md)) {
            FocusedHeader(post, events)

            if (veil != null) {
                PostVeil(veil, reveal, Modifier.padding(top = NrSpace.md))

                if (post.spoilerHidden) NrText(NrTextRole.Meta,
                    stringResource(com.novelrealm.mobile.R.string.feed_hidden_replies_message),
                    Modifier.padding(top = NrSpace.xs))
            } else {
                SelectionContainer(Modifier.padding(top = NrSpace.md)) {
                    Column { PostBody(post, events, focused = true) }
                }
            }

            post.bookCard()?.let { book ->
                PostBookCard(book, post.content?.rating, events.book, Modifier.padding(top = NrSpace.md))
            }

            fullTimeLabel(post.publishedAt, rememberDatePatterns()).resolve().takeIf { it.isNotEmpty() }?.let {
                NrText(NrTextRole.Meta, it, Modifier.padding(top = NrSpace.md))
            }

            Box(Modifier.padding(top = NrSpace.sm)) { PostActionRow(post, events, scale = PostActionScale.Focused) }
        }

        HorizontalDivider(thickness = NrLayout.hairline, color = materialAppearance().colors.outline)
    }
}

@Composable
private fun FocusedHeader(post: SocialPostResponse, events: ArticleEvents) {
    val colors = materialAppearance().colors

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        PostAvatar(post, AVATAR, events.author)
        Text(post.author.pseudo, Modifier.weight(1f, fill = false).clip(NrShape.small)
            .clickable(onClickLabel = stringResource(com.novelrealm.mobile.R.string.feed_view_profile_description),
                onClick = events.author), colors.ink,
            style = MaterialTheme.typography.postFocusName, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
