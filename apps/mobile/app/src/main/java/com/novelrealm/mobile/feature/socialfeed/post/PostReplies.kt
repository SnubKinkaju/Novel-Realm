package com.novelrealm.mobile.feature.socialfeed.post

import android.content.ClipData
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.client.model.SocialReplyResponse
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.sheet.NrSheet
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.date.compactTimeLabel
import com.novelrealm.mobile.core.ui.date.rememberDatePatterns
import kotlinx.coroutines.launch

/**
 * A reply under the post: the face, « LinaMoreau · 3 h », the words. The face and the pseudo open the profile; a long
 * press opens its sheet. Replies carry no heart.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReplyRow(reply: SocialReplyResponse, member: (Long) -> Unit, menu: () -> Unit) {
    val author = reply.author
    val colors = materialAppearance().colors
    val profile = Modifier.clickable(
        onClickLabel = stringResource(com.novelrealm.mobile.R.string.feed_view_profile_description),
    ) { member(author.id) }

    val press = Modifier.combinedClickable(
        onLongClickLabel = stringResource(com.novelrealm.mobile.R.string.feed_reply_actions_description),
        onLongClick = menu,
    ) {}

    Row(Modifier.fillMaxWidth().then(press).padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        UserAvatar(AvatarIdentity(author.id, author.pseudo, author.avatarUrl), NrSize.iconState,
            Modifier.clip(NrShape.circle).then(profile))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NrText(NrTextRole.PostName, author.pseudo,
                    Modifier.weight(1f, fill = false).clip(NrShape.small).then(profile),
                    NrTextOptions(color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis))
                NrText(NrTextRole.Post,
                    " · " + compactTimeLabel(reply.publishedAt, rememberDatePatterns()).resolve(),
                    options = NrTextOptions(color = colors.inkMuted, maxLines = 1))
            }

            NrText(NrTextRole.Post, reply.body, Modifier.padding(top = NrSpace.hair),
                NrTextOptions(color = colors.ink))
        }
    }
}

/** What a reply's sheet does besides copying: [remove] takes it away, [report] opens the reasons of its report. */
internal data class ReplyMenuEvents(val remove: () -> Unit, val report: (SocialReplyResponse) -> Unit)

/**
 * The actions of a reply, as a sheet: « Copier le texte », « Signaler » for a reply of another member, and
 * « Supprimer » for its author, the post's author or a moderator, without a confirmation since its notice offers
 * « Annuler ».
 */
@Composable
internal fun ReplyMenu(reply: SocialReplyResponse, onDismiss: () -> Unit, events: ReplyMenuEvents) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val clipLabel = stringResource(com.novelrealm.mobile.R.string.feed_reply_clip_label)

    NrSheet(NrSheetSpec(
        stringResource(com.novelrealm.mobile.R.string.feed_reply_actions_description), titled = false,
    ), onDismiss) {
        Spacer(Modifier.height(NrSpace.sm))
        NrListRow(NrRowSpec(stringResource(com.novelrealm.mobile.R.string.feed_copy_text_label), onClick = {
            onDismiss()
            scope.launch { clipboard.setClipEntry(ClipData.newPlainText(clipLabel, reply.body).toClipEntry()) }
        }), leading = { MenuIcon(Icons.Outlined.ContentCopy) })

        if (!reply.mine) {
            NrListRow(NrRowSpec(stringResource(com.novelrealm.mobile.R.string.common_report),
                onClick = { events.report(reply) }),
                leading = { MenuIcon(Icons.Outlined.Flag) })
        }

        if (reply.removable) {
            NrListRow(NrRowSpec(stringResource(com.novelrealm.mobile.R.string.common_delete), onClick = {
                onDismiss()
                events.remove()
            }, destructive = true), leading = { MenuIcon(Icons.Outlined.Delete) })
        }

        Spacer(Modifier.navigationBarsPadding().height(NrSpace.sm))
    }
}

@Composable
private fun MenuIcon(icon: ImageVector) {
    NrIcon(NrIconSpec(icon, null), Modifier.size(NrSize.iconAction))
}
