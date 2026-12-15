// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.novelrealm.mobile.feature.library.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateScope
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.platformMotion
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldOptions
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.selection.TabSelectionEffect
import com.novelrealm.mobile.core.ui.startup.ReportStartDrawn
import com.novelrealm.mobile.feature.library.browse.LibraryPager
import com.novelrealm.mobile.feature.library.browse.LibraryPages
import com.novelrealm.mobile.feature.library.browse.PageEvent
import com.novelrealm.mobile.feature.library.browse.libraryFeedback
import com.novelrealm.mobile.feature.library.download.LibraryDownloadPanel
import com.novelrealm.mobile.feature.library.update.LibraryUpdateAction
import com.novelrealm.mobile.feature.library.update.LibraryUpdatePanel
import com.novelrealm.mobile.feature.library.update.updateScope
import com.novelrealm.mobile.feature.library.header.LibraryChromeState
import com.novelrealm.mobile.feature.library.header.LibraryHeader
import com.novelrealm.mobile.feature.library.header.LibraryHeaderActions
import com.novelrealm.mobile.feature.library.header.rememberLibraryChromeState
import com.novelrealm.mobile.feature.library.options.LibrarySettingsSheet
import com.novelrealm.mobile.feature.library.selection.LibrarySelectionAction
import com.novelrealm.mobile.feature.library.selection.LibrarySelectionBar
import com.novelrealm.mobile.feature.library.shelves.CategoryDialog
import com.novelrealm.mobile.feature.library.shelves.LibraryTask
import com.novelrealm.mobile.feature.library.shelves.LibraryTaskRoute
import com.novelrealm.mobile.feature.library.tabs.LibraryTab
import com.novelrealm.mobile.feature.library.tabs.libraryTabs
import com.novelrealm.mobile.feature.library.tabs.showsTabRow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private const val SEARCH_DELAY = 300L

@Composable
fun LibraryScreen(navigation: LibraryNavigation, unreadNotifications: Long, modifier: Modifier = Modifier) {
    platformMotion().LibraryScreen(navigation, unreadNotifications, modifier)
}

@Composable
internal fun NrMotion.LibraryScreen(navigation: LibraryNavigation, unreadNotifications: Long, modifier: Modifier =
    Modifier,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val unread by rememberUpdatedState(unreadNotifications)
    val routes by rememberUpdatedState(navigation)
    TabSelectionEffect(navigation.selection, { state.selecting }) { viewModel.onAction(LibraryAction.EndSelection) }
    ReloadEffect { viewModel.onAction(LibraryAction.Start(unread)) }

    val scope = rememberCoroutineScope()

    // The actions read the shelf shown when they run: a read here would recompose the whole screen at each new state.
    LibraryUpdatePanel({ viewModel.onAction(LibraryAction.Notify(it)) },
        { viewModel.onAction(LibraryAction.UpdateFinished) }) { update ->
        LibraryDownloadPanel { downloads, onDownload ->
            val dispatch: (LibraryAction) -> Unit = remember(viewModel, onDownload, scope, update) {
                { action ->
                    when (action) {
                        LibraryAction.OpenRandom -> {
                            scope.launch { viewModel.randomNovel()?.let(routes.onOpenNovel) }
                        }
                        is LibraryAction.OpenNovel -> routes.onOpenNovel(action.novelId)
                        is LibraryAction.OpenChapter -> routes.onOpenChapter(action.novelId, action.chapterId)
                        LibraryAction.OpenExplore -> routes.onOpenExplore()
                        is LibraryAction.OpenTask -> routes.onTask(LibraryTaskRoute(action.task))
                        is LibraryAction.Migrate -> {
                            viewModel.onAction(LibraryAction.EndSelection)
                            routes.onMigrate(action.novelIds)
                        }
                        is LibraryAction.Downloads -> onDownload(action.action)
                        LibraryAction.Pull -> {
                            viewModel.onAction(LibraryAction.Refresh)
                            update(LibraryUpdateAction.Update(state.criteria.updateScope()))
                        }
                        LibraryAction.UpdateLibrary -> update(LibraryUpdateAction.Update(LibraryUpdateScope.Library))
                        LibraryAction.UpdateShelf -> update(LibraryUpdateAction.Update(state.criteria.updateScope()))
                        else -> viewModel.onAction(action)
                    }
                }
            }

            // The view model selects among the novels its downloads show; until it holds these, the frame shows them.
            SideEffect(downloads) { viewModel.onAction(LibraryAction.ShowDownloads(downloads)) }

            val shown = remember(state, downloads) { state.withDownloads(downloads) }
            LibraryContent(shown, dispatch, navigation, modifier)
        }
    }
}

private enum class LibraryOverlay { Settings, Categories }

@Composable
private fun NrMotion.LibraryContent(state: LibraryUiState, onAction: (LibraryAction) -> Unit,
    navigation: LibraryNavigation, modifier: Modifier = Modifier) {
    var overlay by rememberSaveable { mutableStateOf<LibraryOverlay?>(null) }
    val chrome = rememberLibraryChromeState()
    val tabs = remember(state.summary) { libraryTabs(state.summary) }
    val target = tabs.indexOfFirst { it.matches(state.criteria) }.coerceAtLeast(0)
    // As in Mihon, the bar tints on scroll only with no tab row under it, since the row itself never tints.
    val tabRow = showsTabRow(tabs, state.display.categoryTabs)
    val choose: (Int) -> Unit = { index ->
        state.changeTab(tabs.getOrNull(index))?.let(onAction)
    }

    val latest by rememberUpdatedState(state)
    val onPage: (PageEvent) -> Unit = remember(chrome, onAction) { { event -> chrome.onPage(event, latest, onAction) } }

    SearchSync(chrome, state, onAction)

    BackHandler(enabled = state.selecting || chrome.searching) {
        if (state.selecting) onAction(LibraryAction.EndSelection) else chrome.closeSearch(state, onAction)
    }

    Scaffold(modifier, bars = ScaffoldBars(topBar = { scroll ->
        LibraryHeader(state, chrome.query.takeIf { chrome.searching }, LibraryHeaderActions({ value ->
            if (value == null) chrome.closeSearch(state, onAction) else {
                chrome.searching = true
                chrome.query = value
            }
        }, { overlay = LibraryOverlay.Settings }, onAction, navigation.bell), scroll.takeUnless { tabRow })
    }, bottomBar = {
        LibrarySelectionBar(state, { overlay = LibraryOverlay.Categories },
            {
                val targets = state.selectedItems.map { SelectedEntryRequest(it.membershipVersion, it.novel.id) }
                onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Remove(targets)))
            }, onAction)
    }), options = ScaffoldOptions(contentWindowInsets = WindowInsets(0))) { outer ->
        val feedback = libraryFeedback(state, !networkAvailable(), onAction)
        ReportStartDrawn(ready = feedback.phase !is NrPhase.Loading)

        if (feedback.phase is NrPhase.Loading) {
            LoadingScreen(Modifier.fillMaxSize().padding(outer))
        } else NrScreen(NrFrame.Tab(), feedback, Modifier.padding(outer)) { padding ->
            // Created on the remembered tab, as Mihon's pager is: a cold start never slides in from the first tab.
            val pager = rememberPagerState(initialPage = target, pageCount = { tabs.size })
            SyncPages(pager, tabs, target, choose)
            LibraryPager(LibraryPages(tabs, state, choose, navigation.scrollToTop), pager, onPage,
                Modifier.fillMaxSize().padding(padding))
        }
    }

    val close = { overlay = null }

    when (overlay) {
        LibraryOverlay.Settings -> LibrarySettingsSheet(state, close, onAction)
        LibraryOverlay.Categories -> CategoryDialog(state, close, {
            close()
            onAction(LibraryAction.OpenTask(LibraryTask.Manage))
        }, onAction)
        null -> Unit
    }
}

@Composable
private fun NrMotion.SyncPages(pager: PagerState, tabs: List<LibraryTab>, target: Int, onSelect: (Int) -> Unit) {
    val select by rememberUpdatedState(onSelect)
    val keys = tabs.map { it.key }

    LaunchedEffect(target, keys, this) {
        if (pager.settledPage != target) {
            if (this@SyncPages == NrMotion.Full) pager.animateScrollToPage(target) else pager.scrollToPage(target)
        }
    }

    LaunchedEffect(pager, keys) { snapshotFlow { pager.settledPage }.drop(1).collect { select(it) } }
}

@Composable
private fun SearchSync(chrome: LibraryChromeState, state: LibraryUiState, onAction: (LibraryAction) -> Unit) {
    val criteria by rememberUpdatedState(state.criteria)
    val send by rememberUpdatedState(onAction)

    val query = chrome.query
    LaunchedEffect(query, chrome.searching) {
        if (chrome.searching && query != criteria.query) {
            delay(SEARCH_DELAY)
            send(LibraryAction.Browse(criteria.copy(query = query)))
        }
    }
}


private fun LibraryUiState.changeTab(tab: LibraryTab?): LibraryAction.Browse? {
    if (tab == null || selecting || tab.matches(criteria)) return null

    return LibraryAction.Browse(criteria.copy(scope = tab.scope, categoryId = tab.id))
}
