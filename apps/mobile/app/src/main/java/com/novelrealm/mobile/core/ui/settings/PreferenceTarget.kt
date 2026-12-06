package com.novelrealm.mobile.core.ui.settings

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import com.novelrealm.mobile.core.designsystem.preferencescreen.PreferenceHighlightTarget

/** The key, in the saved state of a back stack entry, of the key of the setting a search opened it on. */
internal const val PREFERENCE_TARGET = "preference-target"

/** The setting a search opened this destination on, forgotten once the list has shown it. */
@Composable
internal fun preferenceTarget(): PreferenceHighlightTarget {
    val handle = (LocalViewModelStoreOwner.current as? NavBackStackEntry)?.savedStateHandle
    val key = handle?.getStateFlow<String?>(PREFERENCE_TARGET, null)?.collectAsStateWithLifecycle()?.value

    return PreferenceHighlightTarget(key) { handle?.set<String?>(PREFERENCE_TARGET, null) }
}

/** The key, in the saved state of the settings' entry, of the category a tablet shows beside the list. */
internal const val PREFERENCE_PANE = "preference-pane"

/** The category shown beside the list of the settings on a tablet, by name, and the way to show another. */
internal data class PreferencePane(val name: String?, val select: (String) -> Unit)

@Composable
internal fun preferencePane(): PreferencePane {
    val handle = (LocalViewModelStoreOwner.current as? NavBackStackEntry)?.savedStateHandle
    val name = handle?.getStateFlow<String?>(PREFERENCE_PANE, null)?.collectAsStateWithLifecycle()?.value

    return PreferencePane(name) { handle?.set(PREFERENCE_PANE, it) }
}
