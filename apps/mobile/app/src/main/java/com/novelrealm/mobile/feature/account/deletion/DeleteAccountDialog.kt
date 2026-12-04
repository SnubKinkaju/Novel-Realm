package com.novelrealm.mobile.feature.account.deletion

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.AlertDialog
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

/** Typing the pseudo again guards an action that cannot be undone better than a plain "Yes", as on the website. */
internal fun confirmsDeletion(typed: String, pseudo: String): Boolean = pseudo.isNotBlank() && typed.trim() == pseudo

@Composable
internal fun DeleteAccountDialog(
    pseudo: String,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    val confirmed = confirmsDeletion(typed, pseudo)

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        icon = {
            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        },
        title = { Text("Supprimer le compte ?") },
        text = {
            DeleteAccountPrompt(pseudo = pseudo, typed = typed, confirmed = confirmed, onTypedChange = { typed = it })
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = confirmed && !isDeleting) {
                Text("Supprimer", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) { Text("Annuler") }
        },
    )
}

@Composable
private fun DeleteAccountPrompt(pseudo: String, typed: String, confirmed: Boolean, onTypedChange: (String) -> Unit) {
    Column {
        Text(
            text = "Cette action est irréversible. Toutes tes données seront effacées : " +
                "bibliothèque, progression, signets, avis et historique.",
            style = MaterialTheme.typography.bodyMedium,
        )

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Pour confirmer, saisis ton pseudo : $pseudo",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = typed,
            onValueChange = onTypedChange,
            singleLine = true,
            isError = typed.isNotEmpty() && !confirmed,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
