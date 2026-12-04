package com.novelrealm.mobile.core.ui.comment

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
internal fun CommentDialog(
    dialog: CommentDialogKind?,
    actions: CommentActions,
    onDialogChange: (CommentDialogKind?) -> Unit,
) {
    val close = { onDialogChange(null) }

    when (dialog) {
        CommentDialogKind.ActionMenu -> CommentActionMenu(
            onReply = {
                close()
                actions.onReply()
            },
            onEdit = actions.onEdit?.let { edit ->
                {
                    close()
                    edit()
                }
            },
            onDelete = actions.onDelete?.let { { onDialogChange(CommentDialogKind.DeleteConfirmation) } },
            onDismiss = close,
        )

        CommentDialogKind.DeleteConfirmation -> DeleteConfirmationDialog(
            onConfirm = {
                close()
                actions.onDelete?.invoke()
            },
            onDismiss = close,
        )

        null -> Unit
    }
}

/** The dialog a message may open: its action menu, or the confirmation of its deletion. */
internal enum class CommentDialogKind { ActionMenu, DeleteConfirmation }

/** A small floating panel, centred over a dimmed page so that the message aimed at stands apart. */
@Composable
private fun CommentActionMenu(
    onReply: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.width(220.dp),
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                MenuRow(Icons.AutoMirrored.Filled.Reply, "Répondre", MaterialTheme.colorScheme.onSurface, onReply)

                if (onEdit != null) {
                    MenuRow(Icons.Outlined.Edit, "Modifier", MaterialTheme.colorScheme.onSurface, onEdit)
                }

                if (onDelete != null) {
                    MenuRow(Icons.Outlined.Delete, "Supprimer", MaterialTheme.colorScheme.error, onDelete)
                }
            }
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )

        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = tint,
        )
    }
}

@Composable
private fun DeleteConfirmationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Supprimer ce message ?") },
        text = { Text("Il ne sera plus visible par les autres lecteurs. C'est définitif.") },
        confirmButton = {
            DialogTextButton(
                label = "Supprimer",
                onClick = onConfirm,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
            )
        },
        dismissButton = {
            DialogTextButton(label = "Annuler", onClick = onDismiss)
        },
    )
}

@Composable
private fun DialogTextButton(
    label: String,
    onClick: () -> Unit,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    Text(
        text = label,
        color = color,
        fontWeight = fontWeight,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}
