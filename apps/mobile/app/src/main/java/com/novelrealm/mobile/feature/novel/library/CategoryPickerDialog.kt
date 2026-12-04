package com.novelrealm.mobile.ui.detail.shelves

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto

private const val TITLE = "Définir la catégorie"
private const val CONFIRM_LABEL = "Valider"
private const val CANCEL_LABEL = "Annuler"
private const val NO_CATEGORY_HINT = "Tu n'as pas encore de catégorie. Crée-en une ci-dessous " +
    "(« Favoris », « À relire »…) pour organiser ta bibliothèque."

private const val NEW_CATEGORY_LABEL = "Nouvelle catégorie"
private const val CREATE_LABEL = "Créer"
private const val REMOVE_FROM_LIBRARY_LABEL = "Retirer de ma bibliothèque"

private val ListMaxHeight = 380.dp
private val RowShape = RoundedCornerShape(10.dp)

data class CategoryPickerState(
    val categories: List<CategoryDto>,
    /** The categories that hold the novel on the server. */
    val shelvedIds: Set<Long>,
    val inLibrary: Boolean,
)

data class CategoryPickerActions(
    val onConfirm: (selectedIds: Set<Long>) -> Unit,
    val onCreateCategory: (name: String) -> Unit,
    val onRemoveFromLibrary: () -> Unit,
)

/**
 * Nothing reaches the server before the confirmation, so that cancelling leaves everything in place.
 *
 * A box shows what the user checked, and otherwise whether the shelf holds the novel on the server: a category created
 * from this dialog receives the novel there, and appears checked.
 */
@Composable
fun CategoryPickerDialog(
    picker: CategoryPickerState,
    actions: CategoryPickerActions,
    onDismiss: () -> Unit,
) {
    var choices by remember { mutableStateOf(emptyMap<Long, Boolean>()) }
    val selectedIds = picker.categories
        .map { it.id }
        .filter { id -> choices[id] ?: (id in picker.shelvedIds) }
        .toSet()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(TITLE) },
        text = {
            CategoryList(
                picker = picker,
                selectedIds = selectedIds,
                onToggle = { id -> choices = choices + (id to (id !in selectedIds)) },
                actions = actions,
            )
        },
        confirmButton = {
            TextButton(onClick = { actions.onConfirm(selectedIds) }) {
                Text(CONFIRM_LABEL, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(CANCEL_LABEL) }
        },
    )
}

@Composable
private fun CategoryList(
    picker: CategoryPickerState,
    selectedIds: Set<Long>,
    onToggle: (categoryId: Long) -> Unit,
    actions: CategoryPickerActions,
) {
    Column(
        modifier = Modifier
            .heightIn(max = ListMaxHeight)
            .verticalScroll(rememberScrollState()),
    ) {
        if (picker.categories.isEmpty()) {
            Text(
                text = NO_CATEGORY_HINT,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
        }

        picker.categories.forEach { category ->
            CategoryCheckRow(name = category.name, checked = category.id in selectedIds) { onToggle(category.id) }
        }

        Spacer(Modifier.height(8.dp))
        NewCategoryField(onCreate = actions.onCreateCategory)

        if (picker.inLibrary) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            RemoveFromLibraryRow(onRemove = actions.onRemoveFromLibrary)
        }
    }
}

@Composable
private fun CategoryCheckRow(name: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(name, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun NewCategoryField(onCreate: (name: String) -> Unit) {
    var name by remember { mutableStateOf("") }

    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(NEW_CATEGORY_LABEL) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
        )

        TextButton(
            onClick = {
                onCreate(name)
                name = ""
            },
            enabled = name.isNotBlank(),
        ) { Text(CREATE_LABEL) }
    }
}

@Composable
private fun RemoveFromLibraryRow(onRemove: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .clickable(onClick = onRemove)
            .padding(vertical = 12.dp),
    ) {
        Icon(
            Icons.Filled.HeartBroken,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )

        Spacer(Modifier.width(12.dp))
        Text(
            text = REMOVE_FROM_LIBRARY_LABEL,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}
