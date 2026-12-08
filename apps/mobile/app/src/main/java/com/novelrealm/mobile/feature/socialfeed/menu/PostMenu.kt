package com.novelrealm.mobile.feature.socialfeed.menu

import android.content.ClipData
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import com.novelrealm.client.model.SocialPostKind
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.sheet.NrSheet
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import kotlinx.coroutines.launch

private data class MenuRow(val label: String, val icon: ImageVector, val action: () -> Unit,
    val destructive: Boolean = false)

/**
 * The sheet a long press opens on a post, in place of a « … » on every row; a swipe down or a tap outside closes it.
 * One's own post: « Épingler au profil » for a card, « Télécharger », « Copier le texte », « Supprimer »; someone
 * else's: « Télécharger », « Copier le texte », « Masquer », « Mettre en sourdine », « Signaler », « Bloquer ».
 */
@Composable
internal fun PostMenuSheet(post: SocialPostResponse, events: PostMenuEvents, onDismiss: () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copy = post.copyableText()?.let { text ->
        MenuRow("Copier le texte", Icons.Outlined.ContentCopy, {
            scope.launch { clipboard.setClipEntry(ClipData.newPlainText("Publication", text).toClipEntry()) }
        })
    }

    val download = events.download?.takeIf { post.downloadable }
        ?.let { MenuRow("Télécharger", Icons.Outlined.Download, it) }

    NrSheet(NrSheetSpec("Actions de la publication", titled = false), onDismiss) {
        Spacer(Modifier.height(NrSpace.sm))
        menuRows(post, events, download, copy).forEach { row ->
            NrListRow(NrRowSpec(row.label, onClick = {
                onDismiss()
                row.action()
            }, destructive = row.destructive), leading = { Icon(row.icon, null, Modifier.size(NrSize.iconAction)) })
        }

        Spacer(Modifier.navigationBarsPadding().height(NrSpace.sm))
    }
}

/** What the menu of a post does; an absent action is not offered. */
internal data class PostMenuEvents(
    val delete: () -> Unit,
    val hide: () -> Unit,
    val mute: () -> Unit,
    val report: () -> Unit,
    val block: () -> Unit,
    val pin: (() -> Unit)? = null,
    val download: (() -> Unit)? = null,
)

private fun menuRows(post: SocialPostResponse, events: PostMenuEvents, download: MenuRow?, copy: MenuRow?):
    List<MenuRow> {
    val pseudo = post.author.pseudo

    val pin = events.pin?.takeIf { post.kind == SocialPostKind.QUOTE }

    return if (post.mine) listOfNotNull(
        pin?.let { MenuRow("Épingler au profil", Icons.Outlined.PushPin, it) },
        download,
        copy,
        MenuRow("Supprimer", Icons.Outlined.Delete, events.delete, destructive = true),
    ) else listOfNotNull(
        download,
        copy,
        MenuRow("Masquer", Icons.Outlined.VisibilityOff, events.hide),
        MenuRow("Mettre en sourdine $pseudo", Icons.AutoMirrored.Outlined.VolumeOff, events.mute),
        MenuRow("Signaler", Icons.Outlined.Flag, events.report),
        MenuRow("Bloquer $pseudo", Icons.Outlined.Block, events.block, destructive = true),
    )
}

/** « Bloquer », the only dialog of the Fil: it ends the follows both ways. */
@Composable
internal fun BlockDialog(post: SocialPostResponse, busy: Boolean, confirm: () -> Unit, cancel: () -> Unit) {
    NrConfirmDialog(NrConfirmation("Bloquer ${post.author.pseudo} ?", "Vos abonnements réciproques seront supprimés.",
        "Bloquer", destructive = true, busy = busy), NrConfirmEvents(confirm, cancel))
}

/** A post whose card or images can be saved: one not veiled that carries them. */
internal val SocialPostResponse.downloadable: Boolean
    get() = !spoilerHidden && (kind == SocialPostKind.QUOTE || content?.media.orEmpty().isNotEmpty())

/** The words a copy takes: the author's, else the quoted passage; nothing while the post is veiled. */
private fun SocialPostResponse.copyableText(): String? =
    content?.let { it.text ?: it.quotedText ?: it.reviewText }?.takeIf { it.isNotBlank() }
