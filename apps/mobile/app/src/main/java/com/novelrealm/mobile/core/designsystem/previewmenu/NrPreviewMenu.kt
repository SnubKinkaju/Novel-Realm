package com.novelrealm.mobile.core.designsystem.previewmenu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.gesture.NrPressActions
import com.novelrealm.mobile.core.designsystem.gesture.nrPress
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@Composable
fun NrPreviewMenu(menu: NrMenuSpec, events: NrPreviewEvents, modifier: Modifier = Modifier,
    anchor: @Composable () -> Unit) =
    materialAppearance().NrPreviewMenu(menu, events, modifier, anchor)

@Composable
fun NrAppearance.NrPreviewMenu(menu: NrMenuSpec, events: NrPreviewEvents, modifier: Modifier = Modifier,
    anchor: @Composable () -> Unit) {
    this.NrMenu(menu, events.onDismiss, modifier) {
        Box(
            Modifier.nrPress(
                NrPressActions(stringResource(R.string.common_open), events.onClick,
                    menu.title ?: stringResource(R.string.kit_menu_options_title), events.onOpenMenu))
            .sizeIn(minWidth = NrSize.touch, minHeight = NrSize.touch)) { anchor() }
    }
}
