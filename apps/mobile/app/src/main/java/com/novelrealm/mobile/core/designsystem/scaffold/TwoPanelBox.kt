// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val StartPanelMaxWidth = 450.dp

/** Mihon's split on a tablet: the start panel takes half the width, 450 dp at most, the end panel the rest. */
@Composable
fun TwoPanelBox(startContent: @Composable BoxScope.() -> Unit, endContent: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val startWidth = (maxWidth / 2).coerceAtMost(StartPanelMaxWidth)
        Box(Modifier.align(Alignment.TopStart).width(startWidth), content = startContent)
        Box(Modifier.align(Alignment.TopEnd).width(maxWidth - startWidth), content = endContent)
    }
}
