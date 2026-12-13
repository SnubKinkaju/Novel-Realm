package com.novelrealm.mobile.feature.messages.mailbox

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.UnreadResponse
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.chip.NrFilterPills
import com.novelrealm.mobile.core.designsystem.choice.NrChoice
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceGroup
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/** The filter shown, the scroll of its list, and the way to choose another. */
internal data class MailboxFilters(val current: MailboxFilter, val list: LazyListState,
    val choose: (MailboxFilter) -> Unit)

/** « Toutes · Non lues · Demandes · Archivées », the requests counted while some wait. */
@Composable
internal fun FilterPills(filters: MailboxFilters, unread: UnreadResponse) {
    val choices = MailboxFilter.entries.map { filter ->
        NrChoice(filter, stringResource(filter.label), unread.requestCount.takeIf { filter == MailboxFilter.Requests })
    }

    NrFilterPills(NrChoiceGroup(choices, filters.current), filters.choose, Modifier.fillMaxWidth()
        .horizontalScroll(rememberScrollState()).padding(start = NrSpace.lg, end = NrSpace.lg, bottom = NrSpace.xs))
}

/** The search of the list, in place of the bar and the pills while it is open. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchBar(query: String, search: (String?) -> Unit) {
    SearchToolbar(query, search, options = SearchToolbarOptions(
        placeholderText = stringResource(com.novelrealm.mobile.R.string.messages_mailbox_search_hint),
        windowInsets = WindowInsets(0)))
}

@Composable
internal fun MailboxActions(search: () -> Unit, settings: () -> Unit) {
    NrIconButton(NrIconButtonSpec(stringResource(com.novelrealm.mobile.R.string.messages_mailbox_search_description),
        Icons.Outlined.Search), search)
    NrIconButton(NrIconButtonSpec(stringResource(com.novelrealm.mobile.R.string.messages_mailbox_settings_description),
        Icons.Outlined.Settings), settings)
}
