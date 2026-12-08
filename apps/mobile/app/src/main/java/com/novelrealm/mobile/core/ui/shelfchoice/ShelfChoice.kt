package com.novelrealm.mobile.core.ui.shelfchoice

import androidx.compose.ui.state.ToggleableState
import com.novelrealm.client.model.ShelfRowResponse

/**
 * What « Définir la catégorie » starts from: the categories every chosen novel is in ([initialIds]), those only some of
 * them are in ([partialIds], for several novels), and those ticked before the dialog opens ([added]).
 */
internal data class ShelfChoice(
    val shelves: List<ShelfRowResponse>,
    val initialIds: Set<Long>,
    val enabled: Boolean,
    val error: String? = null,
    val partialIds: Set<Long> = emptySet(),
    val added: Set<Long> = emptySet(),
) {
    fun original(id: Long): ToggleableState = when (id) {
        in partialIds -> ToggleableState.Indeterminate
        in initialIds -> ToggleableState.On
        else -> ToggleableState.Off
    }
}
