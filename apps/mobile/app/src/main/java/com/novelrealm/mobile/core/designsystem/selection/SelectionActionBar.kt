// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.selection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import kotlinx.coroutines.delay

private const val LABEL_DURATION_MILLIS = 1_000L

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SelectionActionBar(visible: Boolean, actions: List<SelectionCommand>, modifier: Modifier = Modifier,
    windowInsets: WindowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)) {
    AnimatedVisibility(visible, modifier, enter = expandVertically(expandFrom = Alignment.Bottom),
        exit = shrinkVertically(shrinkTowards = Alignment.Bottom)) {
        var revealed by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(revealed) { if (revealed != null) { delay(LABEL_DURATION_MILLIS); revealed = null } }
        Surface(shape = MaterialTheme.shapes.large.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
            color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(Modifier.fillMaxWidth().windowInsetsPadding(windowInsets).padding(horizontal = 8.dp,
                vertical = 12.dp)) {
                actions.forEach { action ->
                    val showLabel = action.title == revealed
                    SelectionItem(action, showLabel) { revealed = action.title }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.SelectionItem(action: SelectionCommand, showLabel: Boolean, reveal: () -> Unit) {
    val weight by animateFloatAsState(if (showLabel) 2f else 1f, label = "selection action")
    Column(Modifier.weight(weight).heightIn(min = 48.dp).combinedClickable(enabled = action.enabled,
        role = Role.Button, onClick = action.onClick, onLongClick = reveal),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(action.icon, action.title, tint = MaterialTheme.colorScheme.onSurface.copy(
            alpha = if (action.enabled) 1f else ContentAlpha.DISABLED))
        AnimatedVisibility(showLabel) {
            Text(action.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Deprecated("Use SelectionCommand", ReplaceWith("SelectionCommand"))
typealias SelectionAction = SelectionCommand
