package com.novelrealm.mobile.ui.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.ui.banner.ErrorBanner
import com.novelrealm.mobile.ui.settings.IconTile

private const val DANGER_ZONE_ALPHA = 0.35f

/** Typing the pseudo again guards an action that cannot be undone better than a plain "Yes", as on the website. */
internal fun confirmsDeletion(typed: String, pseudo: String): Boolean = pseudo.isNotBlank() && typed.trim() == pseudo

@Composable
internal fun DangerZone(isDeleting: Boolean, error: String?, onDeleteRequest: () -> Unit) {
    Column {
        Text(
            text = "ZONE DE DANGER",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(start = 24.dp, bottom = 8.dp),
        )

        Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = DANGER_ZONE_ALPHA),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                DeletionWarning()

                if (error != null) {
                    Spacer(Modifier.height(12.dp))
                    ErrorBanner(error)
                }

                Spacer(Modifier.height(16.dp))
                DeleteAccountButton(isDeleting = isDeleting, onClick = onDeleteRequest)
            }
        }
    }
}

@Composable
private fun DeletionWarning() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon = Icons.Filled.DeleteForever, tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.size(16.dp))
        Column {
            Text(
                text = "Supprimer mon compte",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
            )

            Text(
                text = "Définitif : profil, bibliothèque, historique et avis seront effacés.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DeleteAccountButton(isDeleting: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !isDeleting,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        if (isDeleting) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onError,
            )
        } else {
            Text("Supprimer définitivement")
        }
    }
}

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
