// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.designsystem.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NrSheet(sheet: NrSheetSpec, onDismiss: () -> Unit, modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit) =
    materialAppearance().NrSheet(sheet, onDismiss, modifier, content)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NrAppearance.NrSheet(sheet: NrSheetSpec, onDismiss: () -> Unit, modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit) {
    val anchors = SheetAnchors(sheet.dismissible, sheet.allowPartial, sheet.initiallyExpanded)
    this.AdaptiveSheetSurface(onDismiss, anchors, modifier) {
        Column(Modifier.fillMaxWidth().semantics { paneTitle = sheet.title }) {
            if (sheet.titled) {
                AppBar(sheet.title, options = AppBarOptions(actions = {
                    if (sheet.dismissible) NrIconButton(
                        NrIconButtonSpec(stringResource(R.string.common_close), Icons.Rounded.Close), onDismiss)
                }, windowInsets = WindowInsets(0)))
            }

            content()
        }
    }
}

/** The bar at the top of a sheet without title, which says it drags down to close. */
@Composable
fun ColumnScope.NrSheetHandle(modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = NrSharedTokens.Opacity.disabledInk)

    Box(modifier.align(Alignment.CenterHorizontally).padding(vertical = NrSpace.md)
        .size(NrSize.iconState, NrSpace.xs).background(ink, NrShape.pill))
}
