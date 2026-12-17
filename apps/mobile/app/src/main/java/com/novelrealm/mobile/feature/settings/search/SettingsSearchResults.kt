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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

private val ResultVerticalPadding = NrLayout.resultPadding
private val BreadcrumbBaseline = NrSpace.lg

/** The settings found, each by its title over the path to it, as Mihon lists them. */
@Composable
internal fun SettingsSearchResults(results: List<SettingsSearchResult>, state: LazyListState,
    contentPadding: PaddingValues, onOpen: (SettingsSearchResult) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), state, contentPadding) {
        items(results, key = { "${it.page}/${it.key}" }) { result ->
            Column(Modifier.fillMaxWidth().clickable { onOpen(result) }
                .padding(horizontal = MaterialTheme.padding.large, vertical = ResultVerticalPadding)) {
                NrText(NrTextRole.Section, result.title,
                    options = NrTextOptions(maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Normal))
                NrText(NrTextRole.Detail, result.breadcrumbs, Modifier.paddingFromBaseline(top = BreadcrumbBaseline),
                    NrTextOptions(maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant))
            }
        }
    }
}
