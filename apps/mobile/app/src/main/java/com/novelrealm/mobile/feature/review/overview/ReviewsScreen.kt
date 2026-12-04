package com.novelrealm.mobile.feature.review.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.ui.paging.LoadMoreEffect
import com.novelrealm.mobile.feature.review.rating.ReviewRow
import com.novelrealm.mobile.feature.review.rating.ReviewSummarySection

private const val TITLE = "Avis"
private const val BACK_LABEL = "Retour"
private const val RETRY_LABEL = "Réessayer"
private const val NO_REVIEW_MESSAGE = "Aucun avis pour l'instant — sois le premier !"

private const val DIVIDER_ALPHA = 0.4f

private val TopBarHeight = 56.dp

@Composable
fun ReviewsScreen(
    navigation: ReviewsNavigation,
    modifier: Modifier = Modifier,
    viewModel: ReviewsViewModel = viewModel(factory = ReviewsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ReviewsContent(
        uiState = uiState,
        onAction = { action ->
            if (action == ReviewsAction.Back) navigation.onBack() else viewModel.onAction(action)
        },
        modifier = modifier,
    )
}

@Composable
internal fun ReviewsContent(
    uiState: ReviewsUiState,
    onAction: (ReviewsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    LoadMoreEffect(listState = listState, onLoadMore = { onAction(ReviewsAction.LoadMore) })

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        ReviewsTopBar(onBack = { onAction(ReviewsAction.Back) })

        when {
            uiState.isLoading -> LoadingScreen()
            uiState.error != null && uiState.reviews.isEmpty() -> EmptyScreen(
                message = uiState.error,
                actionLabel = RETRY_LABEL,
                onAction = { onAction(ReviewsAction.Retry) },
            )
            else -> ReviewList(uiState = uiState, listState = listState, onAction = onAction)
        }
    }
}

@Composable
private fun ReviewsTopBar(onBack: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .statusBarsPadding()
                .height(TopBarHeight)
                .fillMaxWidth(),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = BACK_LABEL)
            }

            Text(text = TITLE, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ReviewList(uiState: ReviewsUiState, listState: LazyListState, onAction: (ReviewsAction) -> Unit) {
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item(key = "summary") {
            uiState.summary?.let { ReviewSummarySection(summary = it) }
        }

        item(key = "mine") { MyReviewCard(form = uiState.myReviewForm, onAction = onAction) }

        if (uiState.reviews.isEmpty()) {
            item {
                Text(
                    text = NO_REVIEW_MESSAGE,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }

        items(items = uiState.reviews, key = { it.id }) { review ->
            ReviewRow(review = review)
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = DIVIDER_ALPHA),
            )
        }

        if (uiState.isLoadingMore) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }
        }
    }
}
