package com.novelrealm.mobile.feature.library.shelf

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.CategoryDetailResponse
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.feature.library.overview.LibraryAction

private const val CANCEL_LABEL = "Annuler"

/** The dialog the library may show. [CreateShelfFor] creates a shelf that the novel of the quick actions joins. */
internal sealed interface LibraryDialog {

    data object CreateShelf : LibraryDialog

    data class CreateShelfFor(val novel: NovelResponse) : LibraryDialog

    data class RenameShelf(val shelf: CategoryDetailResponse) : LibraryDialog

    data class DeleteShelf(val shelf: CategoryDetailResponse) : LibraryDialog
}

/** Each confirmation goes up as a [LibraryAction]; the caller closes the dialog after it, as on [onDismiss]. */
@Composable
internal fun ShelfDialog(dialog: LibraryDialog, onAction: (LibraryAction) -> Unit, onDismiss: () -> Unit) {
    when (dialog) {
        LibraryDialog.CreateShelf -> ShelfNameDialog(
            title = "Nouvelle étagère",
            initialValue = "",
            onConfirm = { name -> onAction(LibraryAction.CreateShelf(name)) },
            onDismiss = onDismiss,
        )
        is LibraryDialog.CreateShelfFor -> ShelfNameDialog(
            title = "Ranger « ${dialog.novel.title} »",
            initialValue = "",
            onConfirm = { name -> onAction(LibraryAction.CreateShelfFor(dialog.novel.id, name)) },
            onDismiss = onDismiss,
        )
        is LibraryDialog.RenameShelf -> ShelfNameDialog(
            title = "Renommer l'étagère",
            initialValue = dialog.shelf.name,
            onConfirm = { name -> onAction(LibraryAction.RenameShelf(dialog.shelf.id, name)) },
            onDismiss = onDismiss,
        )
        is LibraryDialog.DeleteShelf -> DeleteShelfDialog(
            shelf = dialog.shelf,
            onConfirm = { onAction(LibraryAction.DeleteShelf(dialog.shelf.id)) },
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun ShelfNameDialog(
    title: String,
    initialValue: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nom") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text("Valider") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(CANCEL_LABEL) }
        },
    )
}

@Composable
private fun DeleteShelfDialog(shelf: CategoryDetailResponse, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
        title = { Text("Supprimer « ${shelf.name} » ?") },
        text = { Text("Les romans resteront dans ta bibliothèque, seule l'étagère disparaît.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(CANCEL_LABEL) }
        },
    )
}
