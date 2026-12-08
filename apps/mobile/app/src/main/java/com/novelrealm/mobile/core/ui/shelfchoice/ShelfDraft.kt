// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.ui.shelfchoice

import androidx.compose.ui.state.ToggleableState

internal data class ShelfDraft(val present: List<Long>, val absent: List<Long>) {
    fun choiceFor(id: Long): Boolean? = when (id) {
        in present -> true
        in absent -> false
        else -> null
    }

    fun stateOf(id: Long, original: ToggleableState): ToggleableState =
        choiceFor(id)?.let(::ToggleableState) ?: original

    /** As in Mihon, a box some novels have goes on, then off, then back to its mixed state. */
    fun toggle(id: Long, original: ToggleableState): ShelfDraft {
        val next = stateOf(id, original) != ToggleableState.On
        val cleared = ShelfDraft(present - id, absent - id)

        return when {
            original == ToggleableState.Indeterminate && choiceFor(id) == false -> cleared
            ToggleableState(next) == original -> cleared
            next -> cleared.copy(present = cleared.present + id)
            else -> cleared.copy(absent = cleared.absent + id)
        }
    }

    fun applyTo(ids: Set<Long>): Set<Long> = ids - absent.toSet() + present
}
