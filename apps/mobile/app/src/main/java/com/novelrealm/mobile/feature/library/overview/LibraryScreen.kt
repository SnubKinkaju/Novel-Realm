package com.novelrealm.mobile.feature.library.overview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.core.designsystem.sheet.SheetScrim
import com.novelrealm.mobile.feature.library.header.LibraryHeader
import com.novelrealm.mobile.feature.library.novelactions.NovelActionsSheet
import com.novelrealm.mobile.feature.library.novelactions.NovelSheet
import com.novelrealm.mobile.feature.library.shelf.LibraryDialog
import com.novelrealm.mobile.feature.library.shelf.ShelfDialog
import com.novelrealm.mobile.feature.library.tabs.LibraryTabBar
import com.novelrealm.mobile.feature.library.tabs.libraryTabs
import kotlinx.coroutines.launch

/**
 * The library tab, laid out like Mihon's: scrollable tabs over a pager, so that a swipe moves from one shelf to the
 * next and the underline follows it. The tabs are "Tous" and the shelves of the user; the reading status is a filter of
 * the header. A long press on a cover opens the quick actions, so that filing a novel never requires its page.
 * [unreadNotifications] is the count of the bell, which the shell owns and also shows on the Profile tab.
 */
@Composable
fun LibraryScreen(
    navigation: LibraryNavigation,
    unreadNotifications: Long,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // The library changes from the novel page: it reloads each time the tab comes back.
    LaunchedEffect(Unit) {
        viewModel.onAction(LibraryAction.Refresh)
    }

    LibraryContent(
        uiState = uiState,
        unreadNotifications = unreadNotifications,
        onAction = { action ->
            when (action) {
                is LibraryAction.OpenNovel -> navigation.onOpenNovel(action.novelId)
                LibraryAction.OpenNotifications -> navigation.onOpenNotifications()
                else -> viewModel.onAction(action)
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun LibraryContent(
    uiState: LibraryUiState,
    unreadNotifications: Long,
    onAction: (LibraryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = remember(uiState) { libraryTabs(uiState.entries, uiState.categories, uiState.statusFilter) }
    val pages = LibraryPages(tabs = tabs, pagerState = rememberPagerState(pageCount = { tabs.size }))
    val overlays = rememberLibraryOverlayState()
    val scope = rememberCoroutineScope()

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LibraryHeader(
                uiState = uiState,
                unreadNotifications = unreadNotifications,
                onAction = onAction,
                onCreateShelf = { overlays.dialog = LibraryDialog.CreateShelf },
            )

            LibraryTabBar(tabs = pages.tabs, pagerState = pages.pagerState, onOpenDialog = { overlays.dialog = it })
            LibraryBody(uiState = uiState, pages = pages, onAction = onAction, onLongPress = overlays::openSheet)
        }

        NovelActionsOverlay(overlays = overlays, uiState = uiState, onAction = onAction)
        overlays.dialog?.let { dialog ->
            ShelfDialog(
                dialog = dialog,
                onAction = { action ->
                    onAction(action)

                    if (action is LibraryAction.DeleteShelf) scope.launch { pages.pagerState.animateScrollToPage(0) }
                    overlays.dialog = null
                },
                onDismiss = { overlays.dialog = null },
            )
        }
    }
}

/**
 * The dialog shown, and the sheet of quick actions. [sheetNovel] stays set while the sheet closes, so that it slides
 * away with its content rather than emptying on the first frame of the exit.
 */
@Stable
private class LibraryOverlayState {

    var dialog by mutableStateOf<LibraryDialog?>(null)

    var sheetOpen by mutableStateOf(false)
        private set

    var sheetNovel by mutableStateOf<NovelResponse?>(null)
        private set

    fun openSheet(novel: NovelResponse) {
        sheetNovel = novel
        sheetOpen = true
    }

    fun closeSheet() {
        sheetOpen = false
    }
}

@Composable
private fun rememberLibraryOverlayState(): LibraryOverlayState = remember { LibraryOverlayState() }

/**
 * A sheet rather than a centred dialog: it rises under the thumb and has room for every shelf. It closes after each
 * action but filing, and the novel waits for the shelf created for it.
 */
@Composable
private fun NovelActionsOverlay(
    overlays: LibraryOverlayState,
    uiState: LibraryUiState,
    onAction: (LibraryAction) -> Unit,
) {
    AnimatedVisibility(visible = overlays.sheetOpen, enter = EnterTransition.None, exit = ExitTransition.None) {
        Box(modifier = Modifier.fillMaxSize()) {
            SheetScrim(
                onDismiss = overlays::closeSheet,
                modifier = Modifier
                    .fillMaxSize()
                    .animateEnterExit(enter = fadeIn(), exit = fadeOut()),
            )

            overlays.sheetNovel?.let { novel ->
                NovelActionsSheet(
                    sheet = uiState.sheetOf(novel),
                    onAction = { action ->
                        if (action !is LibraryAction.ToggleShelf) overlays.closeSheet()
                        onAction(action)
                    },
                    onCreateShelf = {
                        overlays.closeSheet()
                        overlays.dialog = LibraryDialog.CreateShelfFor(novel)
                    },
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

private fun LibraryUiState.sheetOf(novel: NovelResponse) =
    NovelSheet(novel = novel, unreadCount = unreadByNovel[novel.id] ?: 0L, shelves = categories)
