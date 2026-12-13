// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.browse

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.runtime.Composable
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreenCommand
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.tabs.LibraryTab
import com.novelrealm.mobile.feature.library.tabs.emptyTabMessage
import com.novelrealm.mobile.core.designsystem.text.resolve
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R

@Composable
internal fun emptyShelf(state: LibraryUiState, tab: LibraryTab, onEvent: (PageEvent) -> Unit): NrMessage {
    val title = emptyTabMessage(state.criteria).resolve()
    val action = when {
        state.filtered -> null
        tab.scope == ShelfScopeType.ALL -> NrMessageActionSpec(stringResource(R.string.common_explore_title),
            { onEvent(PageEvent.Explore) })
        else -> null
    }

    return NrMessage(title, "", action)
}

@Composable
internal fun EmptyShelf(message: NrMessage) {
    val actions = message.action?.let { listOf(EmptyScreenCommand(it.label, Icons.Rounded.Explore, it.onClick)) }
    EmptyScreen(message.title, actions = actions)
}
