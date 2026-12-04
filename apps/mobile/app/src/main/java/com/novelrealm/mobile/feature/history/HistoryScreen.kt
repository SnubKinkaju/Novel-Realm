package com.novelrealm.mobile.feature.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen

@Composable
fun HistoryScreen(
    navigation: HistoryNavigation,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.onAction(HistoryAction.Refresh) }

    HistoryContent(
        uiState = uiState,
        onAction = { action ->
            if (action is HistoryAction.OpenReader) {
                navigation.onOpenReader(action.novelId, action.chapterId)
            } else {
                viewModel.onAction(action)
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun HistoryContent(
    uiState: HistoryUiState,
    onAction: (HistoryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmingClearAll by remember { mutableStateOf(false) }
    var pendingClearNovel by remember { mutableStateOf<HistoryEntryResponse?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        HistoryTitleBar(showClearAll = uiState.entries.isNotEmpty(), onClearAll = { confirmingClearAll = true })
        HistoryBody(uiState = uiState, onAction = onAction, onDelete = { pendingClearNovel = it })
    }

    if (confirmingClearAll) {
        ClearAllDialog(
            onConfirm = {
                onAction(HistoryAction.ClearAll)
                confirmingClearAll = false
            },
            onDismiss = { confirmingClearAll = false },
        )
    }

    pendingClearNovel?.let { entry ->
        ClearNovelDialog(
            novelTitle = entry.novelTitle,
            onConfirm = {
                onAction(HistoryAction.ClearNovel(entry.novelId))
                pendingClearNovel = null
            },
            onDismiss = { pendingClearNovel = null },
        )
    }
}

@Composable
private fun HistoryTitleBar(showClearAll: Boolean, onClearAll: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 8.dp),
    ) {
        Text(
            text = "Historique",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )

        if (showClearAll) {
            IconButton(onClick = onClearAll) {
                Icon(
                    Icons.Filled.DeleteSweep,
                    contentDescription = "Tout effacer",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HistoryBody(
    uiState: HistoryUiState,
    onAction: (HistoryAction) -> Unit,
    onDelete: (HistoryEntryResponse) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            uiState.isLoading -> LoadingScreen()
            uiState.error != null && uiState.entries.isEmpty() -> EmptyScreen(
                message = uiState.error,
                actionLabel = "Réessayer",
                onAction = { onAction(HistoryAction.Refresh) },
            )
            uiState.entries.isEmpty() -> EmptyScreen(
                message = "Rien dans l'historique pour l'instant.\nCommence un chapitre pour le voir ici !",
            )
            else -> HistoryList(
                entries = uiState.entries,
                isLoadingMore = uiState.isLoadingMore,
                onAction = onAction,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun ClearAllDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Effacer tout l'historique ?") },
        text = { Text("Cette action est définitive.") },
        confirmButton = { Button(onClick = onConfirm) { Text("Effacer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun ClearNovelDialog(novelTitle: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Retirer « $novelTitle » ?") },
        text = { Text("Tout l'historique de ce roman sera effacé.") },
        confirmButton = { Button(onClick = onConfirm) { Text("Retirer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
