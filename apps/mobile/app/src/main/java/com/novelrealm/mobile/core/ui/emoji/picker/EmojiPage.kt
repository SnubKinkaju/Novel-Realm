package com.novelrealm.mobile.core.ui.emoji.picker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.NrEmojiGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.ui.emoji.palette.EmojiChoice

/** 9 columns on a 411 dp phone, 8 on a 360 dp one. */
private val CellMinSize = NrEmojiGeometry.cell

/** What a cell of the picker does: pick an emoji, or pick a skin tone and remember it for its base emoji. */
@Immutable
internal data class EmojiGridActions(
    val selected: Set<String>,
    val onPick: (emoji: String) -> Unit,
    val onTone: (base: String, variant: String) -> Unit,
)

/** One page of the picker: no title inside, the tab names it. */
@Composable
internal fun EmojiGrid(choices: List<EmojiChoice>, actions: EmojiGridActions, modifier: Modifier = Modifier) {
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(CellMinSize),
        contentPadding = PaddingValues(start = NrSpace.sm, end = NrSpace.sm, top = NrSpace.xs, bottom = bottom),
        modifier = modifier.fillMaxSize(),
    ) {
        items(choices, key = { it.base }, contentType = { 0 }) { choice -> EmojiCell(choice, actions) }
    }
}

/** The results of a query across every category; null while the search runs. */
@Composable
internal fun EmojiSearchGrid(query: String, choices: List<EmojiChoice>?, actions: EmojiGridActions) {
    when {
        choices == null -> Unit
        choices.isEmpty() -> Box(Modifier.fillMaxWidth().padding(NrSpace.xxl), contentAlignment = Alignment.Center) {
            NrText(NrTextRole.Secondary, stringResource(R.string.ui_emoji_search_empty, query.trim()),
                options = NrTextOptions(color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center))
        }
        else -> EmojiGrid(choices, actions, Modifier.padding(top = NrSpace.sm))
    }
}
