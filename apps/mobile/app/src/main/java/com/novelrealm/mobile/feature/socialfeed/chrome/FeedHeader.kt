package com.novelrealm.mobile.feature.socialfeed.chrome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.appbar.pageChromeColor
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.pager.NrPagerTabRow
import com.novelrealm.mobile.core.designsystem.pager.NrPagerTabs
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.tabs.CountedTab
import com.novelrealm.mobile.core.ui.notification.MessagesButton
import com.novelrealm.mobile.core.ui.notification.NotificationBell
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec

/** The height of the Fil's header: its bar, its tabs and the hairline under them. */
val FeedHeaderHeight = NrSize.bar + NrSize.touch + NrLayout.hairline

/**
 * What the header of the Fil shows and leads to: its tabs over [pager], the [search] for readers, « Messages » badged
 * with [unreadMessages], the shell's [bell], and a tap on the tab shown.
 */
data class FeedHeaderSpec(
    val tabs: List<String>,
    val pager: PagerState,
    val search: () -> Unit,
    val messages: () -> Unit,
    val unreadMessages: () -> Long,
    val bell: () -> NotificationBellSpec?,
    val onReselect: () -> Unit,
)

/**
 * « Fil » with the search for readers, « Messages » and the bell, then the two tabs, the label shown in ink and the
 * indicator alone in the accent. It sits on the colour of the list and slides away with it, never changing colour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedHeader(spec: FeedHeaderSpec, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(pageChromeColor())) {
        AppBar(stringResource(R.string.feed_title), options = AppBarOptions(
            windowInsets = WindowInsets(0), actions = {
            NrIconButton(NrIconButtonSpec(stringResource(R.string.feed_search_readers_description),
                Icons.Outlined.Search), spec.search)
            MessagesButton(spec.unreadMessages, spec.messages)

            NotificationBell(spec.bell)
        }))

        NrPagerTabRow(NrPagerTabs(spec.tabs.map { CountedTab(it) }, spec.pager, pinned = true, quiet = true,
            onReselect = { spec.onReselect() }))
    }
}
