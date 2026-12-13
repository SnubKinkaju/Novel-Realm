// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.catalog

import android.content.res.Configuration
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.appbar.AppBarTitle
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldOptions
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.notification.NotificationBell
import com.novelrealm.mobile.feature.explore.filters.FilterSheet
import com.novelrealm.mobile.feature.explore.search.DisplayMenu
import com.novelrealm.mobile.feature.explore.shelving.BrowseLibraryPanel
import com.novelrealm.mobile.feature.explore.shelving.BrowseMembership

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(navigation: ExploreNavigation, modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var filters by rememberSaveable { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    ReloadEffect { viewModel.onAction(ExploreAction.ReadColumns) }

    BrowseLibraryPanel(onEditShelves = navigation.onEditShelves) { membership ->
        val send: (ExploreAction) -> Unit = { action ->
            viewModel.onAction(action)
            navigation.follow(action, membership, keyboard) { filters = true }
        }

        Scaffold(modifier, bars = ScaffoldBars(snackbarHost = { NrSnackbarHost(membership.notices) }, topBar = {
                BrowseToolbar(state, send) {
                    if (!(state.searching && state.tab == SearchTab.Readers)) {
                        DisplayMenu(state.layout) { send(ExploreAction.SetLayout(it)) }
                    }

                    NotificationBell(navigation.bell)
                }
            }), options = ScaffoldOptions(contentWindowInsets = WindowInsets(0.dp))) { padding ->

            val display = BrowseDisplay(state.layout, membership.ids, state.columns.count(landscape),
                navigation.scrollToTop)
            ExploreGrid(state, display, send, Modifier.padding(padding))
        }

        if (filters) FilterSheet(state, send) { filters = false }
    }
}

private fun ExploreNavigation.follow(action: ExploreAction, membership: BrowseMembership,
    keyboard: SoftwareKeyboardController?, openFilters: () -> Unit) {
    when (action) {
        is ExploreAction.OpenNovel -> { keyboard?.hide(); onOpenNovel(action.novelId) }
        is ExploreAction.OpenReader -> { keyboard?.hide(); onOpenReader(action.readerId) }
        is ExploreAction.ToggleLibrary -> membership.toggle(action.novelId, action.title)
        is ExploreAction.Search -> if (!action.open) keyboard?.hide()
        ExploreAction.OpenFilters -> openFilters()
        else -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowseToolbar(state: ExploreUiState, send: (ExploreAction) -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    SearchToolbar(state.filter.query.takeIf { state.searching }, { query ->
            val action = when {
                query == null -> ExploreAction.Search(false)
                state.searching -> ExploreAction.ChangeQuery(query)
                else -> ExploreAction.Search(true)
            }

            send(action)
        }, options = SearchToolbarOptions(
            titleContent = { AppBarTitle(stringResource(com.novelrealm.mobile.R.string.common_explore_title)) },
            onSearch = { send(ExploreAction.CommitQuery) },
            onClickCloseSearch = { send(ExploreAction.Search(false)) },
            windowInsets = WindowInsets(0.dp),
            actions = actions,
        ))
}
