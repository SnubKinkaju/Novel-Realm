// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.spacing.padding

private val ResultVerticalPadding = 14.dp
private val BreadcrumbBaseline = 16.dp

/** The settings found, each by its title over the path to it, as Mihon lists them. */
@Composable
internal fun SettingsSearchResults(results: List<SettingsSearchResult>, state: LazyListState,
    contentPadding: PaddingValues, onOpen: (SettingsSearchResult) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), state, contentPadding) {
        items(results, key = { "${it.page}/${it.key}" }) { result ->
            Column(Modifier.fillMaxWidth().clickable { onOpen(result) }
                .padding(horizontal = MaterialTheme.padding.large, vertical = ResultVerticalPadding)) {
                Text(result.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Normal,
                    style = MaterialTheme.typography.titleMedium)
                Text(result.breadcrumbs, Modifier.paddingFromBaseline(top = BreadcrumbBaseline), maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
