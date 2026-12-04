package com.novelrealm.mobile.ui.quotes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.placeholder.EmptyScreen
import com.novelrealm.mobile.ui.placeholder.LoadingScreen
import com.novelrealm.mobile.ui.settings.SettingsScaffold
import com.novelrealm.mobile.ui.settings.SettingsTopBar
import kotlinx.coroutines.delay

private const val ACTION_BANNER_MILLISECONDS = 3500L
private const val EMPTY_COLLECTION_MESSAGE = "Ta collection est vide.\n\n" +
    "Pendant ta lecture, garde le doigt appuyé sur un paragraphe pour en citer un passage."

@Composable
fun MyQuotesScreen(
    onBack: () -> Unit,
    onOpenPassage: (novelId: Long, chapterId: Long, blockIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MyQuotesViewModel = viewModel { MyQuotesViewModel(ServiceLocator.quoteRepository) },
) {
    val state by viewModel.state.collectAsState()
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val currentOnOpenPassage by rememberUpdatedState(onOpenPassage)

    val target = state.navigateTo
    LaunchedEffect(target) {
        if (target != null) {
            currentOnOpenPassage(target.novelId, target.chapterId, target.blockIndex)
            viewModel.navigationHandled()
        }
    }

    // The system back closes the panel first: leaving the screen when only the filters were open would lose the place.
    BackHandler(enabled = filtersOpen) { filtersOpen = false }

    Box(modifier = modifier.fillMaxSize()) {
        SettingsScaffold(topBar = SettingsTopBar(title = "Mes citations", onBack = onBack)) {
            SearchField(value = state.search, onValueChange = viewModel::setSearch)

            QuoteFilterBar(state = state, onOpen = { filtersOpen = true })

            state.actionError?.let { message ->
                ActionBanner(message = message, onDismiss = viewModel::actionErrorShown)
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.isLoading -> LoadingScreen()

                    state.error != null -> EmptyScreen(
                        message = state.error.orEmpty(),
                        actionLabel = "Réessayer",
                        onAction = viewModel::load,
                    )

                    state.quotes.isEmpty() && state.isFiltered -> EmptyScreen(
                        message = "Aucune citation ne correspond.",
                        actionLabel = "Tout afficher",
                        onAction = viewModel::clearAll,
                    )

                    state.quotes.isEmpty() -> EmptyScreen(message = EMPTY_COLLECTION_MESSAGE)

                    else -> QuoteList(
                        state = state,
                        onOpenPassage = viewModel::openPassage,
                        onDelete = viewModel::delete,
                        onLoadMore = viewModel::loadMore,
                    )
                }
            }
        }

        QuoteFilterSheet(
            visible = filtersOpen,
            state = state,
            onFiltersChange = viewModel::setFilters,
            onClose = { filtersOpen = false },
        )
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text("Chercher dans mes citations…") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun ActionBanner(message: String, onDismiss: () -> Unit) {
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(message) {
        delay(ACTION_BANNER_MILLISECONDS)
        currentOnDismiss()
    }

    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}
