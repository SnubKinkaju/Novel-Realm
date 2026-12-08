// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.ui.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.preferencescreen.PreferenceScreen

/** A screen of settings: its bar, then [items] as Mihon lists them, on the setting a search opened it on. */
@Composable
internal fun PreferenceScaffold(bar: NrTopBarSpec, items: List<Preference>, modifier: Modifier = Modifier,
    feedback: NrScreenFeedback = NrScreenFeedback.Ready) {
    val target = preferenceTarget()
    PreferencePage(bar, modifier, feedback) { padding ->
        PreferenceScreen(items, Modifier.fillMaxSize(), padding, target)
    }
}
