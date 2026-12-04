package com.novelrealm.mobile.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.novel.NovelGridActions
import com.novelrealm.mobile.ui.novel.NovelGridCard
import com.novelrealm.mobile.ui.novel.NovelGridItem
import com.novelrealm.mobile.ui.placeholder.EmptyScreen
import com.novelrealm.mobile.ui.placeholder.LoadingScreen
import com.novelrealm.mobile.ui.sheet.SheetScrim
import kotlinx.coroutines.launch

private const val RETRY_LABEL = "Réessayer"

private val CoverMinWidth = 118.dp

/** The bell of the header. Its count belongs to the shell, which shows the same one on the Profile tab. */
data class LibraryBell(val unreadCount: Long, val onOpen: () -> Unit)

/**
 * The library tab, laid out like Mihon's: scrollable tabs over a pager, so that a swipe moves from one shelf to the
 * next and the underline follows it. The tabs are "Tous" and the shelves of the user; the reading status is a filter of
 * the header. A long press on a cover opens the quick actions, so that filing a novel never requires its page.
 */
@Composable
fun LibraryScreen(
    onNovelClick: (Long) -> Unit,
    bell: LibraryBell,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = viewModel {
        LibraryViewModel(
            libraryRepository = ServiceLocator.libraryRepository,
            progressRepository = ServiceLocator.progressRepository,
            categoryRepository = ServiceLocator.categoryRepository,
            chapterRepository = ServiceLocator.chapterRepository,
        )
    },
) {
    val state by viewModel.state.collectAsState()
    var statusFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val pages = rememberLibraryPages(state, statusFilter)
    val overlays = remember { LibraryOverlays() }
    val scope = rememberCoroutineScope()

    // The library changes from the novel page: it reloads each time the tab comes back.
    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LibraryHeader(
                total = state.entries.size,
                filter = StatusFilter(selected = statusFilter, onChange = { statusFilter = it }),
                bell = bell,
                onCreateShelf = { overlays.dialog = LibraryDialog.CreateShelf },
            )
            LibraryTabBar(tabs = pages.tabs, pagerState = pages.pagerState, onOpenDialog = { overlays.dialog = it })
            LibraryBody(
                state = state,
                pages = pages,
                actions = LibraryGridActions(onOpen = onNovelClick, onLongPress = overlays::openSheet),
                onRetry = viewModel::refresh,
            )
        }
        NovelActionsOverlay(
            visible = overlays.sheetOpen,
            sheet = overlays.sheetNovel?.let { novel -> state.sheetOf(novel) },
            actions = novelSheetActions(viewModel, overlays, onNovelClick),
            onDismiss = overlays::closeSheet,
        )
        overlays.dialog?.let { dialog ->
            val onShelfDeleted: () -> Unit = { scope.launch { pages.pagerState.animateScrollToPage(0) } }
            ShelfDialog(dialog = dialog, actions = shelfDialogActions(viewModel, overlays, onShelfDeleted))
        }
    }
}

/**
 * The dialog shown, and the sheet of quick actions. [sheetNovel] stays set while the sheet closes, so that it slides
 * away with its content rather than emptying on the first frame of the exit.
 */
@Stable
private class LibraryOverlays {

    var dialog by mutableStateOf<LibraryDialog?>(null)

    var sheetOpen by mutableStateOf(false)
        private set

    var sheetNovel by mutableStateOf<NovelDto?>(null)
        private set

    fun openSheet(novel: NovelDto) {
        sheetNovel = novel
        sheetOpen = true
    }

    fun closeSheet() {
        sheetOpen = false
    }
}

/** The sheet closes after each action but filing, and the novel waits for the shelf created for it. */
private fun novelSheetActions(
    viewModel: LibraryViewModel,
    overlays: LibraryOverlays,
    onNovelClick: (Long) -> Unit,
) = NovelSheetActions(
    onToggleShelf = { novel, shelfId -> viewModel.toggleShelf(novel.id, shelfId) },
    onCreateShelf = { novel ->
        overlays.closeSheet()
        overlays.dialog = LibraryDialog.CreateShelfFor(novel)
    },
    onMarkAllRead = { novel ->
        viewModel.markAllRead(novel.id)
        overlays.closeSheet()
    },
    onOpen = { novel ->
        overlays.closeSheet()
        onNovelClick(novel.id)
    },
    onRemove = { novel ->
        viewModel.removeFromLibrary(novel.id)
        overlays.closeSheet()
    },
)

private fun shelfDialogActions(
    viewModel: LibraryViewModel,
    overlays: LibraryOverlays,
    onShelfDeleted: () -> Unit,
): ShelfDialogActions {
    val close = { overlays.dialog = null }
    return ShelfDialogActions(
        onCreate = { name ->
            viewModel.createShelf(name)
            close()
        },
        onCreateFor = { novel, name ->
            viewModel.createShelfAndAdd(novel.id, name)
            close()
        },
        onRename = { shelf, name ->
            viewModel.renameShelf(shelf.id, name)
            close()
        },
        onDelete = { shelf ->
            viewModel.deleteShelf(shelf.id)
            onShelfDeleted()
            close()
        },
        onDismiss = close,
    )
}

private data class LibraryPages(val tabs: List<LibraryTab>, val pagerState: PagerState, val statusFilter: String?)

@Composable
private fun rememberLibraryPages(state: LibraryUiState, statusFilter: String?): LibraryPages {
    val tabs = remember(state, statusFilter) { libraryTabs(state, statusFilter) }
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    return LibraryPages(tabs = tabs, pagerState = pagerState, statusFilter = statusFilter)
}

private fun LibraryUiState.sheetOf(novel: NovelDto) =
    NovelSheet(novel = novel, unreadCount = unreadByNovel[novel.id] ?: 0L, shelves = categories)

private data class LibraryGridActions(val onOpen: (Long) -> Unit, val onLongPress: (NovelDto) -> Unit)

@Composable
private fun LibraryBody(
    state: LibraryUiState,
    pages: LibraryPages,
    actions: LibraryGridActions,
    onRetry: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.isLoading && state.entries.isEmpty() -> LoadingScreen()
            state.error != null && state.entries.isEmpty() -> {
                EmptyScreen(message = state.error, actionLabel = RETRY_LABEL, onAction = onRetry)
            }
            else -> LibraryPager(state = state, pages = pages, actions = actions)
        }
    }
}

@Composable
private fun LibraryPager(state: LibraryUiState, pages: LibraryPages, actions: LibraryGridActions) {
    HorizontalPager(state = pages.pagerState, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
        val tab = pages.tabs.getOrNull(page) ?: return@HorizontalPager
        if (tab.novels.isEmpty()) {
            EmptyScreen(message = emptyTabMessage(tab, state.entries.isEmpty(), pages.statusFilter))
        } else {
            LibraryGrid(novels = tab.novels, state = state, actions = actions)
        }
    }
}

@Composable
private fun LibraryGrid(novels: List<NovelDto>, state: LibraryUiState, actions: LibraryGridActions) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = CoverMinWidth),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items = novels, key = { it.id }) { novel ->
            NovelGridItem(
                card = NovelGridCard(
                    title = novel.title,
                    coverUrl = novel.coverImageUrl,
                    unreadCount = state.unreadByNovel[novel.id] ?: 0L,
                    readFraction = state.readFractionByNovel[novel.id],
                ),
                actions = NovelGridActions(
                    onClick = { actions.onOpen(novel.id) },
                    onLongClick = { actions.onLongPress(novel) },
                ),
            )
        }
    }
}

/** A sheet rather than a centred dialog: it rises under the thumb and has room for every shelf. */
@Composable
private fun NovelActionsOverlay(
    visible: Boolean,
    sheet: NovelSheet?,
    actions: NovelSheetActions,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(visible = visible, enter = EnterTransition.None, exit = ExitTransition.None) {
        Box(modifier = Modifier.fillMaxSize()) {
            SheetScrim(
                onDismiss = onDismiss,
                modifier = Modifier
                    .fillMaxSize()
                    .animateEnterExit(enter = fadeIn(), exit = fadeOut()),
            )
            if (sheet != null) {
                NovelActionsSheet(
                    sheet = sheet,
                    actions = actions,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .animateEnterExit(
                            enter = fadeIn() + slideInVertically { it },
                            exit = fadeOut() + slideOutVertically { it },
                        ),
                )
            }
        }
    }
}
