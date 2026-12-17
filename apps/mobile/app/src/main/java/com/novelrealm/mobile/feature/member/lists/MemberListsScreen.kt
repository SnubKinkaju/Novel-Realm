package com.novelrealm.mobile.feature.member.lists

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.account.MemberListTab
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.pager.NrPagerTabRow
import com.novelrealm.mobile.core.designsystem.pager.NrPagerTabs
import com.novelrealm.mobile.core.designsystem.tabs.CountedTab
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

/** The page a route opens on, whose ViewModel also names the owner and counts the requests received. */
internal val MemberListsRoute.lead: MemberListPage
    get() = MemberListPage(memberId, tabs.firstOrNull { it == tab } ?: tabs.first(), owner)

/**
 * The lists of a member, one tab per list under a pinned tab row: swipe or tap from one to the other. The loupe of the
 * bar opens a field that filters the tab shown; back or the cross closes it and clears the filter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberListsScreen(route: MemberListsRoute, navigation: MemberListsNavigation, modifier: Modifier = Modifier,
    lead: MemberListViewModel = viewModel(key = route.lead.key, factory = MemberListViewModel.factory(route.lead))) {
    val leading by lead.uiState.collectAsStateWithLifecycle()
    val tabs = route.tabs
    val pager = rememberPagerState(tabs.indexOf(route.lead.tab)) { tabs.size }
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val requests = tabs.first() == MemberListTab.Received
    val title = when {
        requests -> stringResource(R.string.member_requests_title)
        route.pseudo.isNotBlank() -> route.pseudo
        else -> leading.ownerPseudo ?: stringResource(R.string.member_followers_tab_label)
    }

    val received = leading.receivedCount.toInt().takeIf { it > 0 }
    val counted = tabs.map {
        CountedTab(stringResource(it.label), received.takeIf { _ -> it == MemberListTab.Received })
    }

    val options = SearchToolbarOptions(titleContent = { NrText(NrTextRole.Inherit, title,
        options = NrTextOptions(maxLines = 1, overflow = TextOverflow.Ellipsis)) },
        navigateUp = navigation.onBack, placeholderText = stringResource(tabs[pager.currentPage].placeholder),
        onClickCloseSearch = { query = null }, windowInsets = WindowInsets(0))

    NrScreen(NrFrame.Detail(), modifier = modifier) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SearchToolbar(query, { query = it }, options = options)
            NrPagerTabRow(NrPagerTabs(counted, pager, pinned = true))
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { tabs[it].name }, verticalAlignment = Alignment.Top) {
                val tab = tabs[it]
                val fresh = if (tab == MemberListTab.Followers) route.fresh else 0

                MemberListPanel(MemberListPage(route.memberId, tab, route.owner),
                    MemberListArgs(query.orEmpty(), fresh, title, navigation))
            }
        }
    }
}
