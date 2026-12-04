package com.novelrealm.mobile.ui.reader.appearance

import androidx.lifecycle.ViewModel
import com.novelrealm.mobile.data.local.AppPreferences
import com.novelrealm.mobile.data.local.PreferencesStore
import com.novelrealm.mobile.data.local.ReaderPreferences
import kotlinx.coroutines.flow.StateFlow

/**
 * The reading comfort settings, tuned from the reader itself or from Profile › Reading. Both go through the same
 * store, so the two screens agree without effort and the account receives the change like any other preference.
 */
class ReaderPreferencesViewModel(private val store: PreferencesStore) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = store.state

    fun update(transform: (ReaderPreferences) -> ReaderPreferences) = store.updateReader(transform)

    fun reset() = store.resetReader()
}
