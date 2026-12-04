package com.novelrealm.mobile.feature.quote.myquotes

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.settings.SettingsScaffold
import com.novelrealm.mobile.core.designsystem.settings.SettingsTopBar
import com.novelrealm.mobile.feature.quote.filter.QuoteFilterBar
import com.novelrealm.mobile.feature.quote.filter.QuoteFilterSheet
import kotlinx.coroutines.delay

private const val ACTION_BANNER_MILLISECONDS = 3500L
private const val EMPTY_COLLECTION_MESSAGE = "Ta collection est vide.\n\n" +
    "Pendant ta lecture, garde le doigt appuyé sur un paragraphe pour en citer un passage."

@Composable
fun MyQuotesScreen(
    navigation: MyQuotesNavigation,
    modifier: Modifier = Modifier,
    viewModel: MyQuotesViewModel = viewModel(factory = MyQuotesViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentNavigation by rememberUpdatedState(navigation)

    val target = uiState.navigateTo
    LaunchedEffect(target) {
        if (target != null) {
            currentNavigation.onOpenPassage(target.novelId, target.chapterId, target.blockIndex)
            viewModel.onAction(MyQuotesAction.NavigationHandled)
        }
    }

    MyQuotesContent(
        uiState = uiState,
        onAction = { action ->
            if (action == MyQuotesAction.Back) navigation.onBack() else viewModel.onAction(action)
        },
        modifier = modifier,
    )
}

@Composable
internal fun MyQuotesContent(
    uiState: MyQuotesUiState,
    onAction: (MyQuotesAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filtersOpen by rememberSaveable { mutableStateOf(false) }

    // The system back closes the panel first: leaving the screen when only the filters were open would lose the place.
    BackHandler(enabled = filtersOpen) { filtersOpen = false }

    Box(modifier = modifier.fillMaxSize()) {
        SettingsScaffold(topBar = SettingsTopBar(title = "Mes citations", onBack = { onAction(MyQuotesAction.Back) })) {
            SearchField(value = uiState.search, onValueChange = { onAction(MyQuotesAction.Search(it)) })

            QuoteFilterBar(uiState = uiState, onOpen = { filtersOpen = true })

            uiState.actionError?.let { message ->
                ActionBanner(message = message, onDismiss = { onAction(MyQuotesAction.ActionErrorShown) })
            }

            Box(modifier = Modifier.weight(1f)) {
                QuotesBody(uiState = uiState, onAction = onAction)
            }
        }

        QuoteFilterSheet(
            visible = filtersOpen,
            uiState = uiState,
            onFiltersChange = { onAction(MyQuotesAction.ChangeFilters(it)) },
            onClose = { filtersOpen = false },
        )
    }
}

@Composable
private fun QuotesBody(uiState: MyQuotesUiState, onAction: (MyQuotesAction) -> Unit) {
    when {
        uiState.isLoading -> LoadingScreen()

        uiState.error != null -> EmptyScreen(
            message = uiState.error,
            actionLabel = "Réessayer",
            onAction = { onAction(MyQuotesAction.Retry) },
        )

        uiState.quotes.isEmpty() && uiState.isFiltered -> EmptyScreen(
            message = "Aucune citation ne correspond.",
            actionLabel = "Tout afficher",
            onAction = { onAction(MyQuotesAction.ClearAll) },
        )

        uiState.quotes.isEmpty() -> EmptyScreen(message = EMPTY_COLLECTION_MESSAGE)

        else -> QuoteList(uiState = uiState, onAction = onAction)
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
