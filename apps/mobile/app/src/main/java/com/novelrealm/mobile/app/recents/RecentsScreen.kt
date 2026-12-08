package com.novelrealm.mobile.app.recents

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldOptions
import com.novelrealm.mobile.feature.history.overview.HistoryScreen
import com.novelrealm.mobile.feature.updates.overview.UpdatesScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter

/**
 * « Récents » gathers « Nouveautés » and « Historique » under one tab, as TachiyomiJ2K's Recents does, and opens on
 * « Nouveautés ».
 * A swipe or a tab moves between them under one bar that stays still, as Mihon's library moves between categories;
 * each page hands that bar its actions and its mode. Both pages stay composed, so each keeps its data, scroll,
 * selection and search, and neither loads again when it comes back into view. « Historique » draws the page it kept on
 * disk at once, and asks the server only once it is first shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentsScreen(navigation: RecentsNavigation, modifier: Modifier = Modifier) {
    val pager = rememberPagerState { RecentsTab.entries.size }
    val bars = remember { mutableStateMapOf<RecentsTab, NrPageBar>() }
    val mode = RecentsTab.entries.firstNotNullOfOrNull { bars[it]?.mode }
    val updates = remember(navigation, pager) {
        navigation.updates.copy(scrollToTop = navigation.scrollToTop.whileShown(RecentsTab.Updates) {
            pager.currentPage
        }, onBar = { bars[RecentsTab.Updates] = it })
    }

    val history = remember(navigation, pager) {
        navigation.history.copy(scrollToTop = navigation.scrollToTop.whileShown(RecentsTab.History) {
            pager.currentPage
        }, onBar = { bars[RecentsTab.History] = it }, shown = { pager.settledPage == RecentsTab.History.ordinal })
    }

    Scaffold(modifier, bars = ScaffoldBars(topBar = { RecentsBar(RecentsBarSpec(pager, bars, mode, navigation.bell)) }),
        options = ScaffoldOptions(contentWindowInsets = NoInsets)) { padding ->
        RecentsPages(pager, mode == null, Modifier.padding(padding)) { tab ->
            when (tab) {
                RecentsTab.Updates -> UpdatesScreen(updates)
                RecentsTab.History -> HistoryScreen(history)
            }
        }
    }
}

/** The shell's request to bring a list to its top, kept for [tab] while it is the page [shown]. */
internal fun Flow<Unit>.whileShown(tab: RecentsTab, shown: () -> Int): Flow<Unit> = filter { shown() == tab.ordinal }

/**
 * The pager stays still while a page holds a mode. The page beside the shown one stays composed, so a swipe slides
 * a list already laid out, and its screen does not load again.
 */
@Composable
private fun RecentsPages(pager: PagerState, swipeable: Boolean, modifier: Modifier = Modifier,
    page: @Composable (RecentsTab) -> Unit) {
    HorizontalPager(pager, modifier.fillMaxSize(), beyondViewportPageCount = RecentsTab.entries.lastIndex,
        verticalAlignment = Alignment.Top, userScrollEnabled = swipeable,
        key = { RecentsTab.entries[it].name }) { index ->
        page(RecentsTab.entries[index])
    }
}
