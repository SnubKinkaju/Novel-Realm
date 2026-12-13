// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.search

import com.novelrealm.mobile.core.designsystem.menu.RadioMenuItem
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ViewCompact
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.novelrealm.mobile.R
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.tabs.CountedTab
import com.novelrealm.mobile.core.designsystem.appbar.pageChromeColor
import com.novelrealm.mobile.core.designsystem.tabs.ScrollableTabRow
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction
import com.novelrealm.mobile.feature.explore.catalog.BrowseLayout
import com.novelrealm.mobile.feature.explore.catalog.SearchTab
import com.novelrealm.mobile.feature.explore.catalog.ExploreUiState
import com.novelrealm.mobile.feature.explore.filters.ExploreListing
import com.novelrealm.mobile.core.designsystem.badge.NrBadge
import com.novelrealm.mobile.core.designsystem.badge.NrBadgeSpec
import androidx.compose.ui.graphics.vector.ImageVector

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchControls(state: ExploreUiState, send: (ExploreAction) -> Unit) {
    val tabLabels = listOf(stringResource(SearchTab.Novels.label), stringResource(SearchTab.Readers.label))

    if (state.searching) {
        ScrollableTabRow(tabLabels.map(::CountedTab), state.tab.ordinal,
            { send(ExploreAction.SelectTab(SearchTab.entries[it])) }, Modifier.fillMaxWidth())
    } else {
        Column(Modifier.background(pageChromeColor())) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ListingChip(stringResource(R.string.explore_listing_popular_label), Icons.Filled.Favorite,
                    state.filter.listing == ExploreListing.POPULAR) {
                    send(ExploreAction.SelectListing(ExploreListing.POPULAR))
                }

                ListingChip(stringResource(R.string.explore_listing_latest_label), Icons.Outlined.Verified,
                    state.filter.listing == ExploreListing.LATEST) {
                    send(ExploreAction.SelectListing(ExploreListing.LATEST))
                }

                FilterChip(selected = state.filter.listing == ExploreListing.FILTERED,
                    onClick = { send(ExploreAction.OpenFilters) },
                    label = { Text(stringResource(R.string.explore_filter_label)) },
                    leadingIcon = { Icon(Icons.Filled.FilterList, null, Modifier.size(FilterChipDefaults.IconSize)) },
                    trailingIcon = state.filter.activeFilters.takeIf { it > 0 }?.let { count ->
                        {
                            val description = pluralStringResource(
                                R.plurals.explore_active_filter_count, count, count,
                            )

                            NrBadge(NrBadgeSpec.Count(count.toLong(), description = description))
                        }
                    })
            }

            HorizontalDivider()
        }
    }
}

@Composable
private fun ListingChip(label: String, icon: ImageVector, selected: Boolean, select: () -> Unit) {
    FilterChip(selected = selected, onClick = select, label = { Text(label) },
        leadingIcon = { Icon(icon, null, Modifier.size(FilterChipDefaults.IconSize)) })
}

@Composable
internal fun DisplayMenu(layout: BrowseLayout, choose: (BrowseLayout) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val labels = listOf(stringResource(BrowseLayout.Comfortable.label), stringResource(BrowseLayout.Compact.label),
        stringResource(BrowseLayout.List.label))
    val icon = when (layout) {
        BrowseLayout.List -> Icons.AutoMirrored.Filled.ViewList
        BrowseLayout.Compact -> Icons.Filled.ViewCompact
        BrowseLayout.Comfortable -> Icons.Filled.ViewModule
    }

    Box {
        val description = stringResource(R.string.explore_display_mode_description)
        IconButton(onClick = { open = true }) { Icon(icon, description) }
        DropdownMenu(open, { open = false }) {
            BrowseLayout.entries.forEachIndexed { index, mode ->
                RadioMenuItem(labels[index], mode == layout, {
                    choose(mode)
                    open = false
                })
            }
        }
    }
}
