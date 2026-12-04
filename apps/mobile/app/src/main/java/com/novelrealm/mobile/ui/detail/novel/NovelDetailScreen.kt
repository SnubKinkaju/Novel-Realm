package com.novelrealm.mobile.ui.detail.novel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.detail.chapters.ChapterListActions
import com.novelrealm.mobile.ui.detail.chapters.ChapterRowActions
import com.novelrealm.mobile.ui.detail.header.FloatingBackButton
import com.novelrealm.mobile.ui.detail.selection.ChapterSelectionChange
import com.novelrealm.mobile.ui.detail.selection.ChapterSelectionChrome
import com.novelrealm.mobile.ui.detail.selection.SelectionBarActions
import com.novelrealm.mobile.ui.detail.shelves.CategoryPickerActions
import com.novelrealm.mobile.ui.placeholder.EmptyScreen
import com.novelrealm.mobile.ui.placeholder.LoadingScreen

private const val RETRY_LABEL = "Réessayer"

data class NovelDetailNavigation(
    val onBack: () -> Unit,
    val onOpenReader: (novelId: Long, chapterId: Long) -> Unit,
    val onOpenReviews: (novelId: Long) -> Unit,
)

@Composable
fun NovelDetailScreen(
    novelId: Long,
    navigation: NovelDetailNavigation,
    modifier: Modifier = Modifier,
    viewModel: NovelDetailViewModel = viewModel { novelDetailViewModel(novelId) },
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(Unit) { viewModel.refreshOnReturn() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when {
            state.isLoading -> LoadingScreen()
            state.error != null -> EmptyScreen(
                message = state.error.orEmpty(),
                actionLabel = RETRY_LABEL,
                onAction = viewModel::load,
            )
            state.novel != null -> NovelDetailContent(
                state = state,
                actions = viewModel.pageActions(novelId, navigation),
            )
        }

        if (state.selection.isActive) {
            ChapterSelectionChrome(summary = state.selectionSummary, actions = viewModel.selectionBarActions())
        } else {
            FloatingBackButton(onBack = navigation.onBack)
        }
    }
}

private fun novelDetailViewModel(novelId: Long): NovelDetailViewModel = NovelDetailViewModel(
    novelId = novelId,
    repositories = NovelDetailRepositories(
        novel = ServiceLocator.novelRepository,
        chapter = ServiceLocator.chapterRepository,
        reading = ReadingRepositories(
            progress = ServiceLocator.progressRepository,
            favorite = ServiceLocator.favoriteRepository,
            comment = ServiceLocator.commentRepository,
        ),
        library = LibraryRepositories(
            library = ServiceLocator.libraryRepository,
            category = ServiceLocator.categoryRepository,
        ),
    ),
)

private fun NovelDetailViewModel.pageActions(novelId: Long, navigation: NovelDetailNavigation) = NovelDetailActions(
    onOpenReviews = { navigation.onOpenReviews(novelId) },
    onOpenChapter = { chapterId -> navigation.onOpenReader(novelId, chapterId) },
    onSelectStatus = library::setLibraryStatus,
    chapterList = ChapterListActions(
        onToggleOrder = ::toggleSortOrder,
        onMarkAllRead = reading::markAllChapters,
        onSelectAll = { changeSelection(ChapterSelectionChange.SelectAll) },
    ),
    chapterRow = ChapterRowActions(
        onClick = { chapterId ->
            if (state.value.selection.isActive) {
                changeSelection(ChapterSelectionChange.Toggle(chapterId))
            } else {
                navigation.onOpenReader(novelId, chapterId)
            }
        },
        onLongClick = { chapterId -> changeSelection(ChapterSelectionChange.ExtendTo(chapterId)) },
        onToggleRead = reading::markChapterRead,
        onToggleBookmark = reading::toggleChapterFavorite,
        onMarkUpToHere = reading::markUpToRead,
    ),
    categoryPicker = CategoryPickerActions(
        onConfirm = library::applyShelves,
        onCreateCategory = library::createShelfAndAdd,
        onRemoveFromLibrary = library::removeFromLibrary,
    ),
)

private fun NovelDetailViewModel.selectionBarActions() = SelectionBarActions(
    onClose = { changeSelection(ChapterSelectionChange.Clear) },
    onSelectAll = { changeSelection(ChapterSelectionChange.SelectAll) },
    onInvert = { changeSelection(ChapterSelectionChange.Invert) },
    onMarkRead = reading::markSelected,
    onMarkUpToHere = reading::markUpToSelection,
    onSetBookmark = reading::setSelectedFavorite,
)
