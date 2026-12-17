// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.selection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.platformMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import kotlinx.coroutines.delay

private const val NAVIGATION_EXIT_MILLIS = 300
private const val LABEL_DURATION_MILLIS = 1_000L

enum class SelectionPlacement { Standalone, Embedded, ReplacingNavigation }

@Composable
fun SelectionActionBar(visible: Boolean, actions: List<SelectionCommand>, modifier: Modifier = Modifier,
    placement: SelectionPlacement = SelectionPlacement.Standalone) {
    val windowInsets = if (placement == SelectionPlacement.Standalone) {
        WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
    } else WindowInsets(0)

    val replacesNavigation = placement == SelectionPlacement.ReplacingNavigation
    val motion = platformMotion()
    val enter = when {
        motion != NrMotion.Full -> EnterTransition.None
        replacesNavigation -> expandVertically(tween(delayMillis = NAVIGATION_EXIT_MILLIS))
        else -> expandVertically(expandFrom = Alignment.Bottom)
    }

    val exit = when {
        motion != NrMotion.Full -> ExitTransition.None
        replacesNavigation -> shrinkVertically(tween())
        else -> shrinkVertically(shrinkTowards = Alignment.Bottom)
    }

    AnimatedVisibility(visible, modifier, enter = enter, exit = exit) {
        var revealed by remember { mutableStateOf<SelectionHint?>(null) }
        val accessibility = LocalAccessibilityManager.current

        LaunchedEffect(revealed) {
            if (revealed == null) return@LaunchedEffect

            delay(accessibility?.calculateRecommendedTimeoutMillis(LABEL_DURATION_MILLIS, containsText = true)
                ?: LABEL_DURATION_MILLIS)
            revealed = null
        }

        val shape = NrShape.large.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
        NrSurface(NrSurfaceSpec(NrSurfaceRole.Raised, shape)) {
            Row(Modifier.fillMaxWidth().windowInsetsPadding(windowInsets).padding(horizontal = NrSpace.sm,
                vertical = NrSpace.md)) {
                actions.forEachIndexed { index, action ->
                    val showLabel = revealed?.matches(index, action.title) == true
                    SelectionItem(action, showLabel) { revealed = SelectionHint(index, action.title) }
                }
            }
        }
    }
}

/** A fresh instance restarts the timer even for a second hold on the same command. */
private class SelectionHint(private val index: Int, private val title: String) {
    fun matches(position: Int, label: String) = index == position && title == label
}

@Composable
private fun RowScope.SelectionItem(action: SelectionCommand, showLabel: Boolean, reveal: () -> Unit) {
    val weight by animateFloatAsState(if (showLabel) 2f else 1f, platformMotion().selectionSpring(),
        label = "selection action")

    if (action.menu.isEmpty()) {
        SelectionButton(action, showLabel, reveal, Modifier.weight(weight))
    } else {
        var open by remember(action.title) { mutableStateOf(false) }

        NrMenu(NrMenuSpec(open, action.menu, action.title), { open = false }, Modifier.weight(weight)) {
            SelectionButton(action.copy(onClick = { open = true }), showLabel, reveal, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SelectionButton(action: SelectionCommand, showLabel: Boolean, reveal: () -> Unit,
    modifier: Modifier = Modifier) {
    val motion = platformMotion()
    Column(modifier.heightIn(min = NrSize.touch).combinedClickable(interactionSource = null,
        indication = ripple(bounded = false), enabled = action.enabled, role = Role.Button,
        onClick = action.onClick, onLongClick = reveal),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(action.icon, action.title, tint = MaterialTheme.colorScheme.onSurface.copy(
            alpha = if (action.enabled) 1f else ContentAlpha.DISABLED))
        AnimatedVisibility(showLabel, enter = expandVertically(motion.effect(), expandFrom = Alignment.Top) +
            fadeIn(motion.effect()), exit = shrinkVertically(motion.effect(), shrinkTowards = Alignment.Top) +
            fadeOut(motion.effect())) {
            NrText(NrTextRole.Caption, action.title, Modifier.clearAndSetSemantics {},
                NrTextOptions(maxLines = 1, overflow = TextOverflow.Ellipsis))
        }
    }
}
