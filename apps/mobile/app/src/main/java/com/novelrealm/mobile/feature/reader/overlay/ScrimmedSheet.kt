package com.novelrealm.mobile.feature.reader.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.sheet.SheetScrim

/**
 * A sheet that rises from the bottom of the reader over a scrim, which closes it when touched. The scrim covers the
 * whole reader, so that while a sheet is open no tap or swipe reaches the page beneath.
 */
@Composable
internal fun BoxScope.ScrimmedSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        SheetScrim(onDismiss = onDismiss, modifier = Modifier.fillMaxSize())
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        content()
    }
}
