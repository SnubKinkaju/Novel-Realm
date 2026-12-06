package com.novelrealm.mobile.feature.profile.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.novelrealm.mobile.feature.profile.pager.ProfileTabArgs

/**
 * Follows the requests of the profile to a tab: back to its first item, and its first page loaded again. [refreshing]
 * goes back to the profile, whose pull indicator turns until the tab's first page has arrived too.
 */
@Composable
internal fun TabSignals(args: ProfileTabArgs, scrollToTop: suspend () -> Unit, refresh: () -> Unit,
    refreshing: Boolean = false) {
    val top by rememberUpdatedState(scrollToTop)
    val reload by rememberUpdatedState(refresh)

    LaunchedEffect(args.scrollToTop) { args.scrollToTop.collect { top() } }
    LaunchedEffect(args.refreshRequests) { args.refreshRequests.collect { reload() } }
    DisposableEffect(args.onRefreshing, refreshing) {
        args.onRefreshing(refreshing)

        onDispose { args.onRefreshing(false) }
    }
}
