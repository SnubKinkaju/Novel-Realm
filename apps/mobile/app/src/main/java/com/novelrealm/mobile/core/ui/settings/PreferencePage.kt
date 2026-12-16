// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.ui.settings

import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.preference.TextPreferenceWidget
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PreferencePage(
    bar: NrTopBarSpec,
    modifier: Modifier = Modifier,
    feedback: NrScreenFeedback = NrScreenFeedback.Ready,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(modifier, bars = ScaffoldBars(topBar = { scroll ->
        AppBar(bar.title, options = AppBarOptions(navigateUp = bar.onBack, scrollBehavior = scroll, actions = {
            bar.actions() }))
    })) { inset ->
        Column(Modifier.padding(top = inset.calculateTopPadding())) {
            PreferenceFeedback(feedback)

            val phase = feedback.phase

            val hasContent = phase is NrPhase.Offline && phase.hasContent || phase is NrPhase.Error && phase.hasContent

            if (phase == NrPhase.Content || hasContent) {
                content(PaddingValues(bottom = inset.calculateBottomPadding()))
            }
        }
    }
}

@Composable
private fun PreferenceFeedback(feedback: NrScreenFeedback) {
    val phase = feedback.phase
    val message = when (phase) {
        is NrPhase.Error -> phase.message
        is NrPhase.Offline -> phase.message.takeUnless { phase.hasContent }
        is NrPhase.Empty -> phase.message
        else -> feedback.banner
    }

    if (message != null) {
        TextPreferenceWidget(message.title, options = PreferenceOptions(subtitle = message.detail))
        message.action?.let { action ->
            TextButton(onClick = action.onClick, enabled = action.enabled) { Text(action.label) }
        }
    }

    if (phase is NrPhase.Loading) LoadingScreen()
}
