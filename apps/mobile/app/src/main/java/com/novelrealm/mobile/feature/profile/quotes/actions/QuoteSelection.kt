package com.novelrealm.mobile.feature.profile.quotes.actions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PublicOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.appbar.AppBarTitle
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/** The quotes picked: how many, whether any is published, and what the bar does with them. */
data class QuoteSelection(
    val count: Int,
    val published: Boolean,
    val onWithdraw: () -> Unit,
    val onDelete: () -> Unit,
    val onClear: () -> Unit,
)

/**
 * The bar of a selection, over the profile's own at the top of the screen, as Mihon's library swaps its bar: close,
 * the count, then « Retirer du profil » when a quote picked is published, and « Supprimer ». It floats in a window of
 * its own, which lets touches through to the grid, because the tab does not own the profile's bar. The count stays
 * while the bar fades out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteSelectionBar(selection: QuoteSelection, visible: Boolean) {
    val shown = remember { MutableTransitionState(false) }
    val motion = materialAppearance().motion
    val statusBar = WindowInsets.statusBars.getTop(LocalDensity.current)
    var count by remember { mutableIntStateOf(1) }

    shown.targetState = visible

    if (selection.count > 0) count = selection.count

    if (!shown.currentState && !shown.targetState && shown.isIdle) return

    Popup(WindowTop, properties = PopupProperties(clippingEnabled = false)) {
        AnimatedVisibility(shown, enter = fadeIn(motion.effect()), exit = fadeOut(motion.effect())) {
            val label = if (count > 1) "$count sélectionnées" else "1 sélectionnée"

            AppBar(titleContent = { AppBarTitle(label, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) },
                options = AppBarOptions(navigateUp = selection.onClear, isActionMode = true,
                    windowInsets = WindowInsets(top = statusBar), actions = {
                        if (selection.published) {
                            NrIconButton(NrIconButtonSpec("Retirer du profil", Icons.Outlined.PublicOff),
                                selection.onWithdraw)
                        }

                        NrIconButton(NrIconButtonSpec("Supprimer", Icons.Outlined.Delete), selection.onDelete)
                    }))
        }
    }
}

private object WindowTop : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection,
        popupContentSize: IntSize): IntOffset = IntOffset.Zero
}
