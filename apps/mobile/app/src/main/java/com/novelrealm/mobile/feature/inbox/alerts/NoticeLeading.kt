package com.novelrealm.mobile.feature.inbox.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSize
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Accents
import com.novelrealm.mobile.core.designsystem.theme.materialColors
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_SQUARE
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover

private val NoticeLeadingSize = NrAvatarSize.list
private val StackedSize = 28.dp
private val BadgeSize = 18.dp
private val BadgeIconSize = 11.dp
private val BadgeRing = 2.dp

/**
 * The leading slot of a row: who acted, or the cover of the novel, with the kind of the event on its corner. The
 * overlapping pieces are cut out of each other by a [ring] of the row's own background, which changes as it is read.
 */
@Composable
internal fun NoticeLeading(group: NoticeGroup, cover: String?, events: NoticeEvents, ring: Color) {
    Box(Modifier.size(NoticeLeadingSize)) {
        when {
            group.lead.kind == KIND_CHAPTER -> ChapterCover(group, cover, events.openNovel)
            group.actors.size > 1 -> AvatarStack(group.actors, ring)
            else -> ActorAvatar(group.actors.firstOrNull(), events.openMember)
        }

        KindBadge(group.lead.kind, ring)
    }
}

@Composable
private fun ChapterCover(group: NoticeGroup, cover: String?, openNovel: (Long) -> Unit) {
    val novel = group.lead.novelId
    val openNovelLabel = stringResource(R.string.inbox_notice_open_novel_description)
    val open = if (novel == null) Modifier else
        Modifier.clickable(role = Role.Button, onClickLabel = openNovelLabel) { openNovel(novel) }

    NovelCover(cover, group.lead.novelTitle, open.size(NoticeLeadingSize), CoverFrame(COVER_RATIO_SQUARE, NrShape.tiny,
        fallbackTitle = group.lead.novelTitle, artworkKey = novel?.toString()))
}

@Composable
private fun ActorAvatar(actor: AvatarIdentity?, openMember: (Long) -> Unit) {
    val member = actor?.userId
    val viewProfileLabel = stringResource(R.string.inbox_notice_open_profile_description)
    val open = if (member == null) Modifier else
        Modifier.clickable(role = Role.Button, onClickLabel = viewProfileLabel) { openMember(member) }

    UserAvatar(actor ?: AvatarIdentity(null, null, null), NoticeLeadingSize, open)
}

/** Two of the people, the latest in front, as Instagram stacks the likes of a post. */
@Composable
private fun BoxScope.AvatarStack(actors: List<AvatarIdentity>, ring: Color) {
    UserAvatar(actors[1], StackedSize, Modifier.align(Alignment.TopStart))
    UserAvatar(actors[0], StackedSize, Modifier.align(Alignment.BottomEnd).border(BadgeRing, ring, NrShape.circle))
}

@Composable
private fun BoxScope.KindBadge(kind: String, ring: Color) {
    val (icon, fill) = badgeOf(kind)

    Box(Modifier.align(Alignment.BottomEnd).offset(NrSpace.xs, NrSpace.xs).size(BadgeSize)
        .border(BadgeRing, ring, NrShape.circle)
        .background(fill, NrShape.circle), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(BadgeIconSize), tint = materialColors().onMedia)
    }
}

private fun badgeOf(kind: String): Pair<ImageVector, Color> = when (kind) {
    KIND_REPLY -> Icons.Filled.ChatBubble to Accents.violet.base
    KIND_MENTION -> Icons.Filled.AlternateEmail to Accents.violet.base
    KIND_REACTION -> Icons.Filled.Favorite to Accents.crimson.base
    KIND_FOLLOWER, KIND_REQUEST -> Icons.Filled.PersonAdd to Accents.azure.base
    KIND_ACCEPTED -> Icons.Filled.HowToReg to Accents.azure.base
    KIND_CHAPTER -> Icons.AutoMirrored.Filled.MenuBook to Accents.emerald.base
    else -> Icons.Filled.Notifications to Accents.amber.base
}
