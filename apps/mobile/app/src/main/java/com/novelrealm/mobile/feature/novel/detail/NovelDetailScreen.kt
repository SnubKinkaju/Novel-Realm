package com.novelrealm.mobile.feature.novel.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.feature.novel.chapters.ChapterFastScrollBar
import com.novelrealm.mobile.feature.novel.chapters.ChapterListHeader
import com.novelrealm.mobile.feature.novel.chapters.ChapterRow
import com.novelrealm.mobile.feature.novel.header.FloatingBackButton
import com.novelrealm.mobile.feature.novel.header.NovelDescriptionSection
import com.novelrealm.mobile.feature.novel.header.NovelHeader
import com.novelrealm.mobile.feature.novel.library.NovelLibraryPanel
import com.novelrealm.mobile.feature.novel.library.NovelLibraryUiState
import com.novelrealm.mobile.feature.novel.library.NovelLibraryViewModel
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionBar
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange

private const val RETRY_LABEL = "Réessayer"
private const val START_LABEL = "Commencer"

private val ListBottomPadding = 120.dp

@Composable
fun NovelDetailScreen(
    navigation: NovelDetailNavigation,
    modifier: Modifier = Modifier,
    viewModel: NovelDetailViewModel = viewModel(factory = NovelDetailViewModel.Factory),
    libraryViewModel: NovelLibraryViewModel = viewModel(factory = NovelLibraryViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val library by libraryViewModel.uiState.collectAsStateWithLifecycle()

    LifecycleStartEffect(Unit) {
        viewModel.onAction(NovelDetailAction.RefreshProgress)
        onStopOrDispose {}
    }

    NovelDetailContent(
        uiState = uiState,
        library = library,
        onAction = { action ->
            when {
                action is NovelDetailAction.OpenChapter && uiState.selection.isActive -> viewModel.onAction(
                    NovelDetailAction.ChangeSelection(ChapterSelectionChange.Toggle(action.chapterId)),
                )
                action is NovelDetailAction.OpenChapter -> navigation.onOpenReader(uiState.novelId, action.chapterId)
                action == NovelDetailAction.OpenReviews -> navigation.onOpenReviews(uiState.novelId)
                action == NovelDetailAction.Back -> navigation.onBack()
                action is NovelDetailAction.Library -> libraryViewModel.onAction(action.action)
                else -> viewModel.onAction(action)
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun NovelDetailContent(
    uiState: NovelDetailUiState,
    library: NovelLibraryUiState,
    onAction: (NovelDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when {
            uiState.isLoading -> LoadingScreen()
            uiState.error != null -> EmptyScreen(
                message = uiState.error,
                actionLabel = RETRY_LABEL,
                onAction = { onAction(NovelDetailAction.Retry) },
            )

            uiState.novel != null -> NovelPage(
                novel = uiState.novel,
                uiState = uiState,
                library = library,
                onAction = onAction,
            )
        }

        if (uiState.selection.isActive) {
            ChapterSelectionBar(summary = uiState.selectionSummary, onAction = onAction)
        } else {
            FloatingBackButton(onBack = { onAction(NovelDetailAction.Back) })
        }
    }
}

@Composable
private fun NovelPage(
    novel: NovelDetailResponse,
    uiState: NovelDetailUiState,
    library: NovelLibraryUiState,
    onAction: (NovelDetailAction) -> Unit,
) {
    val listState = rememberLazyListState()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = ListBottomPadding),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") { NovelHeader(novel = novel, chapterCount = uiState.chapters.size) }
            item(key = "library") {
                NovelLibraryPanel(
                    uiState = library,
                    reviewCount = novel.ratingCount,
                    onAction = { action -> onAction(NovelDetailAction.Library(action)) },
                    onOpenReviews = { onAction(NovelDetailAction.OpenReviews) },
                )
            }

            item(key = "description") { NovelDescriptionSection(novel = novel) }
            item(key = "chapterHeader") {
                ChapterListHeader(count = uiState.chapters.size, ascending = uiState.ascending, onAction = onAction)
            }

            items(items = uiState.orderedChapters, key = { it.id }) { chapter ->
                ChapterRow(row = uiState.rowOf(chapter), onAction = onAction)
            }
        }

        // The chapters are the only items keyed by a number, the blocks above them having text keys.
        ChapterFastScrollBar(listState = listState, isChapterKey = { key -> key is Long })

        // Hidden in selection mode, where it would cover the actions.
        val resume = uiState.resumeChapter

        if (resume != null && !uiState.selection.isActive) {
            ResumeButton(
                label = if (uiState.readCount > 0) "Reprendre ch. ${resume.chapterNumber}" else START_LABEL,
                onClick = { onAction(NovelDetailAction.OpenChapter(resume.id)) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp),
            )
        }
    }
}

@Composable
private fun ResumeButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
        text = { Text(label) },
        modifier = modifier,
    )
}
