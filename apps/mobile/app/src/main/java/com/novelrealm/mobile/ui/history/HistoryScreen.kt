package com.novelrealm.mobile.ui.history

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.data.remote.dto.library.HistoryEntryDto
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.placeholder.EmptyScreen
import com.novelrealm.mobile.ui.placeholder.LoadingScreen

@Composable
fun HistoryScreen(
    onOpenReader: (novelId: Long, chapterId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = viewModel { HistoryViewModel(ServiceLocator.historyRepository) },
) {
    val state by viewModel.state.collectAsState()
    var confirmingClearAll by remember { mutableStateOf(false) }
    var pendingClearNovel by remember { mutableStateOf<HistoryEntryDto?>(null) }

    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(modifier = modifier.fillMaxSize()) {
        HistoryTitleBar(showClearAll = state.entries.isNotEmpty(), onClearAll = { confirmingClearAll = true })
        HistoryBody(
            state = state,
            actions = HistoryActions(
                onOpenReader = onOpenReader,
                onDelete = { pendingClearNovel = it },
                onRetry = viewModel::refresh,
                onLoadMore = viewModel::loadMore,
            ),
        )
    }

    if (confirmingClearAll) {
        ClearAllDialog(
            onConfirm = {
                viewModel.clearAll()
                confirmingClearAll = false
            },
            onDismiss = { confirmingClearAll = false },
        )
    }

    pendingClearNovel?.let { entry ->
        ClearNovelDialog(
            novelTitle = entry.novelTitle,
            onConfirm = {
                viewModel.clearNovel(entry.novelId)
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
private fun HistoryBody(state: HistoryUiState, actions: HistoryActions) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.isLoading -> LoadingScreen()
            state.error != null && state.entries.isEmpty() -> EmptyScreen(
                message = state.error,
                actionLabel = "Réessayer",
                onAction = actions.onRetry,
            )
            state.entries.isEmpty() -> EmptyScreen(
                message = "Rien dans l'historique pour l'instant.\nCommence un chapitre pour le voir ici !",
            )
            else -> HistoryList(
                entries = state.entries,
                isLoadingMore = state.isLoadingMore,
                actions = actions,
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
