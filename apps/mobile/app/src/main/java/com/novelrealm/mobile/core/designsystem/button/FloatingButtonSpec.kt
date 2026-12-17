// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.button

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

@Composable
fun LazyListState.shouldExpandFAB(): Boolean {
    var backward by remember(this) { mutableStateOf(false) }
    LaunchedEffect(this) {
        var index = firstVisibleItemIndex
        var offset = firstVisibleItemScrollOffset
        snapshotFlow { firstVisibleItemIndex to firstVisibleItemScrollOffset }.collect { (nextIndex, nextOffset) ->
            if (index != nextIndex || offset != nextOffset) {
                backward = nextIndex < index || nextIndex == index && nextOffset < offset
                index = nextIndex
                offset = nextOffset
            }
        }
    }

    return backward || !canScrollForward || !canScrollBackward
}

@Composable
fun ScrollFloatingActionButton(text: String, icon: ImageVector, onClick: () -> Unit, state: LazyListState) {
    ScrollFloatingActionButton(FloatingButtonSpec(text, icon, onClick), state)
}

data class FloatingButtonSpec(val text: String, val icon: ImageVector, val onClick: () -> Unit)

/** A persistent primary action for lists with no expanding text label. */
@Composable
fun NrFloatingButton(action: FloatingButtonSpec, modifier: Modifier = Modifier) {
    val colors = materialAppearance().colors

    FloatingActionButton(action.onClick, modifier.semantics { contentDescription = action.text },
        shape = NrShape.circle, containerColor = colors.accentFill, contentColor = colors.onAccentFill) {
        NrIcon(NrIconSpec(action.icon))
    }
}

@Composable
fun ScrollFloatingActionButton(action: FloatingButtonSpec, state: LazyListState, modifier: Modifier = Modifier) {
    val (text, icon, onClick) = action
    val expanded = state.shouldExpandFAB()
    ExtendedFloatingActionButton(onClick = onClick, modifier = modifier.semantics { contentDescription = text },
        expanded = expanded,
        text = { Text(text) }, icon = { Icon(icon, contentDescription = null) })
}
