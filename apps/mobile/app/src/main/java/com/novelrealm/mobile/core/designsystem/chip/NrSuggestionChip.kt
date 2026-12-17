package com.novelrealm.mobile.core.designsystem.chip

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A short, actionable label with the platform touch target. */
@Composable
fun NrSuggestionChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SuggestionChip(onClick = onClick, modifier = modifier,
        label = { Text(label, style = MaterialTheme.typography.bodySmall) })
}
