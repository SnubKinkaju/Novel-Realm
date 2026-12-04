package com.novelrealm.mobile.ui.library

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
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto

private const val CANCEL_LABEL = "Annuler"

/** The dialog the library may show. [CreateShelfFor] creates a shelf that the novel of the quick actions joins. */
internal sealed interface LibraryDialog {

    data object CreateShelf : LibraryDialog

    data class CreateShelfFor(val novel: NovelDto) : LibraryDialog

    data class RenameShelf(val shelf: CategoryDto) : LibraryDialog

    data class DeleteShelf(val shelf: CategoryDto) : LibraryDialog
}

internal data class ShelfDialogActions(
    val onCreate: (name: String) -> Unit,
    val onCreateFor: (novel: NovelDto, name: String) -> Unit,
    val onRename: (shelf: CategoryDto, name: String) -> Unit,
    val onDelete: (CategoryDto) -> Unit,
    val onDismiss: () -> Unit,
)

@Composable
internal fun ShelfDialog(dialog: LibraryDialog, actions: ShelfDialogActions) {
    when (dialog) {
        LibraryDialog.CreateShelf -> ShelfNameDialog(
            title = "Nouvelle étagère",
            initialValue = "",
            onConfirm = actions.onCreate,
            onDismiss = actions.onDismiss,
        )
        is LibraryDialog.CreateShelfFor -> ShelfNameDialog(
            title = "Ranger « ${dialog.novel.title} »",
            initialValue = "",
            onConfirm = { name -> actions.onCreateFor(dialog.novel, name) },
            onDismiss = actions.onDismiss,
        )
        is LibraryDialog.RenameShelf -> ShelfNameDialog(
            title = "Renommer l'étagère",
            initialValue = dialog.shelf.name,
            onConfirm = { name -> actions.onRename(dialog.shelf, name) },
            onDismiss = actions.onDismiss,
        )
        is LibraryDialog.DeleteShelf -> DeleteShelfDialog(
            shelf = dialog.shelf,
            onConfirm = { actions.onDelete(dialog.shelf) },
            onDismiss = actions.onDismiss,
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
private fun DeleteShelfDialog(shelf: CategoryDto, onConfirm: () -> Unit, onDismiss: () -> Unit) {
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
