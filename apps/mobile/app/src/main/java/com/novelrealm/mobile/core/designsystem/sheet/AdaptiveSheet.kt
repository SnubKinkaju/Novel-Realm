// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.novelrealm.mobile.core.designsystem.appbar.LocalPageColor
import com.novelrealm.mobile.core.designsystem.appbar.LocalStatusBarTint
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.spacing.isTabletLayout
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveSheet(onDismissRequest: () -> Unit, modifier: Modifier = Modifier, enableImplicitDismiss: Boolean = true,
    content: @Composable () -> Unit) =
    materialAppearance().AdaptiveSheet(onDismissRequest, modifier, enableImplicitDismiss, content)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NrAppearance.AdaptiveSheet(onDismissRequest: () -> Unit, modifier: Modifier = Modifier,
    enableImplicitDismiss: Boolean = true,
    content: @Composable () -> Unit) {
    this.AdaptiveSheetSurface(onDismissRequest, SheetAnchors(enableImplicitDismiss), modifier, content)
}

/**
 * A sheet without title that opens at half the height and expands to full on a drag, on a scroll of its content, or
 * when [expanded] turns true, as when a search field takes the focus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NrAppearance.PartialSheet(onDismissRequest: () -> Unit, expanded: Boolean, modifier: Modifier = Modifier,
    content: @Composable () -> Unit) {
    this.AdaptiveSheetSurface(onDismissRequest, SheetAnchors(dismissible = true, partial = true, expanded), modifier,
        content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdaptiveSheetSurface(onDismissRequest: () -> Unit, anchors: SheetAnchors, modifier: Modifier = Modifier,
    content: @Composable () -> Unit) =
    materialAppearance().AdaptiveSheetSurface(onDismissRequest, anchors, modifier, content)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NrAppearance.AdaptiveSheetSurface(onDismissRequest: () -> Unit, anchors: SheetAnchors,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit) {
    val dismiss by rememberUpdatedState(onDismissRequest)
    val dismissible by rememberUpdatedState(anchors.dismissible)
    val dismissSheet = remember { { if (dismissible) dismiss() } }
    val currentContent by rememberUpdatedState(content)
    val sheetContent = remember { movableContentOf {
        val sheet = MaterialTheme.colorScheme.surfaceContainerHigh

        DialogSystemBars(this@AdaptiveSheetSurface.dark, sheet.toArgb())
        CompositionLocalProvider(LocalPageColor provides sheet, LocalStatusBarTint provides null) { currentContent() }
    } }

    val width = NrLayout.sheetWidth
    val background = MaterialTheme.colorScheme.surfaceContainerHigh

    if (isTabletLayout()) {
        Dialog(dismissSheet, DialogProperties(dismissOnBackPress = anchors.dismissible,
            dismissOnClickOutside = anchors.dismissible, usePlatformDefaultWidth = false)) {
            Surface(modifier.widthIn(max = width).fillMaxWidth().padding(vertical = NrSpace.lg).imePadding(),
                shape = NrShape.hero, color = background, content = sheetContent)
        }
    } else {
        val state = rememberBottomSheetState(SheetValue.Hidden, anchors.stops,
            confirmValueChange = { dismissible || it != SheetValue.Hidden })
        LaunchedEffect(state, anchors.expanded) {
            if (anchors.partial && anchors.expanded) {
                snapshotFlow { state.currentValue }.first { it != SheetValue.Hidden }
                state.expand()
            }
        }

        // Fully expanded, Material's sheet reaches the top of the screen: the padding keeps it below the status bar.
        ModalBottomSheet(onDismissRequest = dismissSheet, modifier = modifier.statusBarsPadding(),
            sheetState = state, sheetMaxWidth = width,
            shape = NrShape.sheet,
            containerColor = background, dragHandle = null,
            properties = ModalBottomSheetProperties(shouldDismissOnBackPress = anchors.dismissible)) {
            Column(Modifier.fillMaxWidth()) { sheetContent() }
        }
    }
}

@Composable
internal fun DialogSystemBars(dark: Boolean, navigationColor: Int?) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    DisposableEffect(window, view, dark, navigationColor) {
        val bars = WindowCompat.getInsetsController(window, view)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        val color = window.navigationBarColor
        bars.isAppearanceLightStatusBars = !dark
        bars.isAppearanceLightNavigationBars = !dark
        navigationColor?.let { window.navigationBarColor = it }
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation

            if (navigationColor != null) window.navigationBarColor = color
        }
    }
}

internal data class SheetAnchors(val dismissible: Boolean, val partial: Boolean = false, val expanded: Boolean = true) {
    /** Where the sheet settles: a partial sheet stops at half the height on the way up and down, others open full. */
    @OptIn(ExperimentalMaterial3Api::class)
    val stops: Set<SheetValue>
        get() = if (partial) setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded)
            else setOf(SheetValue.Hidden, SheetValue.Expanded)
}
