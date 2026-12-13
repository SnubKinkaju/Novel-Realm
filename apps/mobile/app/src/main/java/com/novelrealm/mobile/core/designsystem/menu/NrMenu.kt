package com.novelrealm.mobile.core.designsystem.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

data class NrMenuItemSpec(val label: String, val onClick: () -> Unit, val icon: ImageVector? = null,
    val checked: Boolean? = null, val enabled: Boolean = true, val destructive: Boolean = false)

data class NrMenuSpec(val expanded: Boolean, val actions: List<NrMenuItemSpec>, val title: String? = null,
    val preview: (@Composable () -> Unit)? = null)

@Composable
fun NrMenu(menu: NrMenuSpec, onDismissRequest: () -> Unit, modifier: Modifier = Modifier,
    anchor: @Composable () -> Unit) =
    materialAppearance().NrMenu(menu, onDismissRequest, modifier, anchor)

@Composable
fun NrAppearance.NrMenu(menu: NrMenuSpec, onDismissRequest: () -> Unit, modifier: Modifier = Modifier,
    anchor: @Composable () -> Unit) {
    val focus = remember { FocusRequester() }
    var opened by remember { mutableStateOf(false) }
    SideEffect(menu.expanded) {
        if (!menu.expanded && opened) focus.requestFocus()
        opened = menu.expanded
    }

    Box(modifier) {
        Box(Modifier.focusRequester(focus)) { anchor() }

        if (menu.expanded) this@NrMenu.MenuWindow(menu, onDismissRequest)
    }
}

@Composable
private fun NrAppearance.MenuWindow(menu: NrMenuSpec, close: () -> Unit) {
    val appearance = this

    val height = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val density = LocalDensity.current
    val large = density.fontScale >= 1.8f || height < 360.dp

    if (large) {
        Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).safeDrawingPadding()) {
                Row(Modifier.padding(start = NrSpace.lg), verticalAlignment = Alignment.CenterVertically) {
                    NrText(NrTextRole.Title, menu.title ?: stringResource(R.string.kit_menu_options_title),
                        Modifier.weight(1f))
                    NrIconButton(NrIconButtonSpec(stringResource(R.string.common_close), Icons.Outlined.Close), close,
                        owner = appearance)
                }

                appearance.MenuItems(menu, close, Modifier.fillMaxWidth())
            }
        }
    } else {
        appearance.AnchoredMenu(menu, close)
    }
}

@Composable
private fun NrAppearance.MenuItems(menu: NrMenuSpec, close: () -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    val first = menu.actions.indexOfFirst { it.enabled }
    SideEffect(first) { if (first >= 0) focus.requestFocus() }

    val title = menu.title ?: stringResource(R.string.kit_menu_options_title)

    Column(modifier.semantics { paneTitle = title }.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) false else when (event.key) {
            Key.DirectionDown -> manager.moveFocus(FocusDirection.Next)
            Key.DirectionUp -> manager.moveFocus(FocusDirection.Previous)
            else -> false
        }
    }.verticalScroll(rememberScrollState()).padding(vertical = NrSpace.xs)) {
        menu.preview?.let {
            it()
            NrDivider()
        }

        menu.actions.forEachIndexed { index, action ->
            val initial = if (index == first) Modifier.focusRequester(focus) else Modifier
            this@MenuItems.NrMenuRow(action, close, initial)
        }
    }
}

@Deprecated("Use NrMenuItemSpec", ReplaceWith("NrMenuItemSpec"))
typealias NrMenuAction = NrMenuItemSpec

@Composable
private fun NrAppearance.AnchoredMenu(menu: NrMenuSpec, close: () -> Unit) {
    val appearance = this

    val height = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val density = LocalDensity.current
    val margin = with(density) { NrSpace.sm.roundToPx() }
    val position = remember(margin) { NrMenuPosition(margin) }
    Popup(position, onDismissRequest = close, properties = PopupProperties(focusable = true)) {
        appearance.NrMenuPanel {
            appearance.MenuItems(menu, close, Modifier.widthIn(min = 192.dp, max = 288.dp)
                .heightIn(max = (height - NrSpace.section).coerceAtLeast(0.dp)))
        }
    }
}
