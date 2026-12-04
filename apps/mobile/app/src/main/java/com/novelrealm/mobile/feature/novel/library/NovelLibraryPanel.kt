package com.novelrealm.mobile.feature.novel.library

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.novelrealm.mobile.feature.novel.header.NovelActionRow

/**
 * The library button beside the reviews, the reading status, and the shelves dialog. Confirming the shelves or leaving
 * the library closes the dialog; creating a shelf keeps it open.
 */
@Composable
internal fun NovelLibraryPanel(
    uiState: NovelLibraryUiState,
    reviewCount: Long,
    onAction: (NovelLibraryAction) -> Unit,
    onOpenReviews: () -> Unit,
) {
    var showShelves by remember { mutableStateOf(false) }

    Column {
        NovelActionRow(
            summary = uiState.actionSummary(reviewCount),
            onOpenLibrary = { showShelves = true },
            onOpenReviews = onOpenReviews,
        )

        ReadingStatusRow(
            current = uiState.status,
            onSelect = { status -> onAction(NovelLibraryAction.SelectStatus(status)) },
        )

        if (showShelves) {
            CategoryPickerDialog(
                uiState = uiState,
                onAction = { action ->
                    onAction(action)

                    if (action !is NovelLibraryAction.CreateShelf) showShelves = false
                },
                onDismiss = { showShelves = false },
            )
        }
    }
}
