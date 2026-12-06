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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 * press offers to copy the words. Replies carry no heart.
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

/** The one action of a reply, as a sheet: « Copier le texte ». */
@Composable
internal fun ReplyMenu(reply: SocialReplyResponse, onDismiss: () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    NrSheet(NrSheetSpec("Actions de la réponse", titled = false), onDismiss) {
        Spacer(Modifier.height(NrSpace.sm))
        NrListRow(NrRowSpec("Copier le texte", onClick = {
            onDismiss()
            scope.launch { clipboard.setClipEntry(ClipData.newPlainText("Réponse", reply.body).toClipEntry()) }
        }), leading = { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(NrSize.iconAction)) })

        Spacer(Modifier.navigationBarsPadding().height(NrSpace.sm))
    }
}
