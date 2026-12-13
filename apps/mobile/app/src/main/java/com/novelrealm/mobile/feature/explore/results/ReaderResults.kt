package com.novelrealm.mobile.feature.explore.results

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.ui.person.PersonRow
import com.novelrealm.mobile.core.ui.person.PersonRowEvents
import com.novelrealm.mobile.core.ui.person.toCompactRow
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction
import com.novelrealm.mobile.feature.explore.catalog.ExploreUiState

@Composable
internal fun ReaderResults(state: ExploreUiState, scroll: LazyListState, send: (ExploreAction) -> Unit) {
    if (state.readers.isEmpty()) {
        val message = stringResource(
            if (state.filter.query.isBlank()) com.novelrealm.mobile.R.string.explore_reader_search_empty
            else com.novelrealm.mobile.R.string.explore_reader_empty,
        )

        if (state.isLoading) LoadingScreen()
        else ResultMessage(state.error, message) { send(ExploreAction.Retry) }

        return
    }

    LazyColumn(Modifier.fillMaxSize(), state = scroll) {
        items(state.readers, key = { it.id }) { reader ->
            PersonRow(reader.toCompactRow(), PersonRowEvents({ send(ExploreAction.OpenReader(reader.id)) }))
        }
    }
}

@Composable
internal fun RecentSearches(queries: List<String>, list: LazyListState, select: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), state = list) {
        items(queries, key = { it }) { query ->
            NrListRow(NrRowSpec(query, onClick = { select(query) }),
                leading = { NrIcon(NrIconSpec(Icons.Outlined.History)) })
        }
    }
}
