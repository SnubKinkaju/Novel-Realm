package com.novelrealm.mobile.feature.review.overview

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
import com.novelrealm.mobile.feature.review.rating.RatingBar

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

@Composable
internal fun MyReviewCard(form: MyReviewForm, onAction: (ReviewsAction) -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = TITLE, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            RatingBar(rating = form.rating, size = RatingPickerSize, onRate = { onAction(ReviewsAction.Rate(it)) })
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = form.body,
                onValueChange = { onAction(ReviewsAction.ChangeBody(it)) },
                label = { Text(BODY_LABEL) },
                minLines = BODY_MIN_LINES,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))
            ReviewButtons(form = form, onAction = onAction)
        }
    }
}

@Composable
private fun ReviewButtons(form: MyReviewForm, onAction: (ReviewsAction) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.weight(1f))

        if (form.published) {
            TextButton(onClick = { onAction(ReviewsAction.Delete) }) {
                Text(DELETE_LABEL, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.width(8.dp))
        }

        Button(onClick = { onAction(ReviewsAction.Save) }, enabled = form.canSave) {
            Text(if (form.published) UPDATE_LABEL else PUBLISH_LABEL)
        }
    }
}
