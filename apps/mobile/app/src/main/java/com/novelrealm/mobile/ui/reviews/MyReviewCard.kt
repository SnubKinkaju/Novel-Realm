package com.novelrealm.mobile.ui.reviews

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val TITLE = "Ton avis"
private const val BODY_LABEL = "Ton commentaire (optionnel)"
private const val DELETE_LABEL = "Supprimer"
private const val UPDATE_LABEL = "Mettre à jour"
private const val PUBLISH_LABEL = "Publier"

private const val BODY_MIN_LINES = 3

private val RatingPickerSize = 30.dp

data class MyReviewForm(
    val rating: Int,
    val body: String,
    val published: Boolean,
    val canSave: Boolean,
)

data class MyReviewActions(
    val onRate: (rating: Int) -> Unit,
    val onBodyChange: (body: String) -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
)

@Composable
fun MyReviewCard(form: MyReviewForm, actions: MyReviewActions, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = TITLE, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            RatingStars(rating = form.rating, size = RatingPickerSize, onRate = actions.onRate)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = form.body,
                onValueChange = actions.onBodyChange,
                label = { Text(BODY_LABEL) },
                minLines = BODY_MIN_LINES,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))
            ReviewButtons(form = form, actions = actions)
        }
    }
}

@Composable
private fun ReviewButtons(form: MyReviewForm, actions: MyReviewActions) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.weight(1f))

        if (form.published) {
            TextButton(onClick = actions.onDelete) {
                Text(DELETE_LABEL, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.width(8.dp))
        }

        Button(onClick = actions.onSave, enabled = form.canSave) {
            Text(if (form.published) UPDATE_LABEL else PUBLISH_LABEL)
        }
    }
}
