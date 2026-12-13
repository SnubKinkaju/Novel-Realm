// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.manage

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation

internal data class ShelfRowModel(val shelf: ShelfRowResponse, val index: Int, val size: Int,
    val lifted: Boolean = false)

internal sealed interface ShelfRowCommand {
    data object Rename : ShelfRowCommand
    data object Delete : ShelfRowCommand
    data class Move(val by: Int) : ShelfRowCommand
}

@Composable
internal fun ShelfRow(model: ShelfRowModel, onCommand: (ShelfRowCommand) -> Unit, modifier: Modifier = Modifier,
    handleModifier: Modifier = Modifier) {
    val moveUpLabel = stringResource(R.string.library_shelf_move_up_description)
    val moveDownLabel = stringResource(R.string.library_shelf_move_down_description)
    val reorder = buildList {
        if (model.index > 0) add(CustomAccessibilityAction(moveUpLabel) {
            onCommand(ShelfRowCommand.Move(-1)); true
        })

        if (model.index + 1 < model.size) add(CustomAccessibilityAction(moveDownLabel) { onCommand(ShelfRowCommand
            .Move(1)); true })
    }

    val lift = if (model.lifted) NrElevation.modal else NrElevation.raised
    val elevation by animateDpAsState(lift, label = "shelf lift")

    ElevatedCard(modifier, elevation = CardDefaults.elevatedCardElevation(defaultElevation = elevation)) {
        Row(Modifier.fillMaxWidth().semantics { customActions = reorder }
            .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
            Box(handleModifier.size(56.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.DragHandle, null)
            }

            Text(model.shelf.name, Modifier.weight(1f))
            IconButton({ onCommand(ShelfRowCommand.Rename) }) {
                Icon(Icons.Rounded.Edit, stringResource(R.string.library_shelf_rename_description))
            }

            IconButton({ onCommand(ShelfRowCommand.Delete) }) { Icon(Icons.Rounded.Delete,
                stringResource(R.string.common_delete)) }
        }
    }
}
