// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.grid

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ComfortableGridItem(art: GridArtwork, selection: GridSelection, modifier: Modifier = Modifier) {
    GridItemSelectable(
        modifier = modifier,
        selection = selection,
    ) {
        Column {
            GridCover(art, selection.selected)

            GridItemTitle(
                modifier = Modifier.padding(4.dp),
                title = art.title.orEmpty(),
                style = MaterialTheme.typography.titleSmall,
                lines = art.titleMaxLines.coerceIn(1, 2)..art.titleMaxLines.coerceAtLeast(1),
            )
        }
    }
}
