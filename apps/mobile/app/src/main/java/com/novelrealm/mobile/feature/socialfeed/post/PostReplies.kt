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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.client.model.SocialReplyResponse
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.sheet.NrSheet
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.designsystem.theme.post
import com.novelrealm.mobile.core.designsystem.theme.postName
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.date.compactTimeLabel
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
    val type = MaterialTheme.typography
    val profile = Modifier.clickable(onClickLabel = "Voir le profil") { member(author.id) }

    val press = Modifier.combinedClickable(onLongClickLabel = "Actions de la réponse", onLongClick = menu) {}

    Row(Modifier.fillMaxWidth().then(press).padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        UserAvatar(AvatarIdentity(author.id, author.pseudo, author.avatarUrl), NrSize.iconState,
            Modifier.clip(NrShape.circle).then(profile))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(author.pseudo, Modifier.weight(1f, fill = false).clip(NrShape.small).then(profile), colors.ink,
                    style = type.postName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(" · " + compactTimeLabel(reply.publishedAt), color = colors.inkMuted, style = type.post,
                    maxLines = 1)
            }

            Text(reply.body, Modifier.padding(top = NrSpace.hair), colors.ink, style = type.post)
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

    NrSheet(NrSheetSpec("Actions de la réponse", titled = false), onDismiss) {
        Spacer(Modifier.height(NrSpace.sm))
        NrListRow(NrRowSpec("Copier le texte", onClick = {
            onDismiss()
            scope.launch { clipboard.setClipEntry(ClipData.newPlainText("Réponse", reply.body).toClipEntry()) }
        }), leading = { MenuIcon(Icons.Outlined.ContentCopy) })

        if (!reply.mine) {
            NrListRow(NrRowSpec("Signaler", onClick = { events.report(reply) }),
                leading = { MenuIcon(Icons.Outlined.Flag) })
        }

        if (reply.removable) {
            NrListRow(NrRowSpec("Supprimer", onClick = {
                onDismiss()
                events.remove()
            }, destructive = true), leading = { MenuIcon(Icons.Outlined.Delete) })
        }

        Spacer(Modifier.navigationBarsPadding().height(NrSpace.sm))
    }
}

@Composable
private fun MenuIcon(icon: ImageVector) {
    Icon(icon, null, Modifier.size(NrSize.iconAction))
}
