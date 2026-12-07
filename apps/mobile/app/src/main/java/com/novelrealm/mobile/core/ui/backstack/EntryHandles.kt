package com.novelrealm.mobile.core.ui.backstack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedState
import androidx.savedstate.read
import androidx.savedstate.savedState

/**
 * The saved state of the entries of a back stack, by content key, and the ViewModels of those composed. A handle holds
 * only what a Bundle holds, and leaves with its entry.
 */
@Stable
class EntryHandles internal constructor(saved: Map<String, Map<String, Any?>> = emptyMap()) {
    private val handles = saved.mapValuesTo(mutableMapOf()) { (_, values) -> SavedStateHandle(values) }
    private val owners = mutableMapOf<String, ViewModelStoreOwner>()

    fun handleOf(contentKey: String): SavedStateHandle = handles.getOrPut(contentKey) { SavedStateHandle() }

    internal fun ownerOf(contentKey: String): ViewModelStoreOwner? = owners[contentKey]

    internal fun attach(contentKey: String, owner: ViewModelStoreOwner) {
        owners[contentKey] = owner
    }

    internal fun detach(contentKey: String, owner: ViewModelStoreOwner) {
        if (owners[contentKey] === owner) owners.remove(contentKey)
    }

    internal fun forget(contentKey: String) {
        handles.remove(contentKey)
        owners.remove(contentKey)
    }

    internal fun save(): SavedState = savedState(handles.mapValues { (_, handle) ->
        savedState(handle.keys().associateWith { handle.get<Any?>(it) })
    })

    internal companion object {
        val Saver = Saver<EntryHandles, SavedState>(save = { it.save() }, restore = { state ->
            EntryHandles(state.read { toMap().keys.associateWith { key -> getSavedState(key).read { toMap() } } })
        })
    }
}

@Composable
internal fun rememberEntryHandles(): EntryHandles = rememberSaveable(saver = EntryHandles.Saver) { EntryHandles() }

/** The ViewModels of a back stack entry, which hold its handle too, as Navigation 2's entries did. */
interface EntryHandleOwner {
    val entryHandle: SavedStateHandle
}

/** The saved state of the back stack entry the content belongs to; none outside a back stack. */
val ViewModelStoreOwner?.entryHandle: SavedStateHandle? get() = (this as? EntryHandleOwner)?.entryHandle
