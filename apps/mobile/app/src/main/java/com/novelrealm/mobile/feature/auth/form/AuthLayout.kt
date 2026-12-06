// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.auth.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmWordmark

private const val SUBTITLE_ALPHA = 0.7f
private val compactHeight = 480.dp

@Composable
internal fun AuthLayout(
    subtitle: String,
    actions: @Composable (showSwitch: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    fields: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val editing = WindowInsets.ime.getBottom(density) > 0
        val viewport = FormViewport(editing, maxHeight / density.fontScale)
        FormPage(viewport, subtitle, actions, fields)
    }
}

private class FormViewport(editing: Boolean, height: Dp) {
    val pinActions = editing && height > NrSize.touch * 2
    val compact = editing && height < compactHeight
    val inset = if (editing) NrSpace.sm else NrSpace.section
    val actionGap = if (compact) NrSpace.sm else NrSpace.xxl
}

@Composable
private fun FormPage(
    viewport: FormViewport,
    subtitle: String,
    actions: @Composable (Boolean) -> Unit,
    fields: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    val page = Modifier.fillMaxSize().padding(horizontal = NrSpace.xxl)

    Column(
        modifier = if (viewport.pinActions) page else page.verticalScroll(scroll),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val region = if (viewport.pinActions) Modifier.weight(1f).verticalScroll(scroll) else Modifier
        Column(
            region.fillMaxWidth().padding(top = viewport.inset),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (!viewport.compact) AuthHeading(subtitle)
            fields()
        }

        Spacer(Modifier.height(viewport.actionGap))
        actions(!viewport.compact)
        Spacer(Modifier.height(viewport.inset))
    }
}

@Composable
private fun AuthHeading(subtitle: String) {
    val scheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        NovelRealmWordmark()

        Spacer(Modifier.height(NrSpace.sm))
        Text(subtitle, style = MaterialTheme.typography.titleMedium,
            color = scheme.onBackground.copy(alpha = SUBTITLE_ALPHA))
        Spacer(Modifier.height(NrSpace.section))
    }
}

@Composable
internal fun AuthMessage(message: String) {
    Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
