// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.placeholder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import com.novelrealm.mobile.core.designsystem.button.ActionButton
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha

@Composable
fun EmptyScreen(
    message: String,
    modifier: Modifier = Modifier,
    actions: List<EmptyScreenCommand>? = null,
) {
    val scroll = rememberScrollState()

    // A lazy item measures with an unbounded height, where verticalScroll throws: there the content only wraps.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = if (constraints.hasBoundedHeight) Modifier.fillMaxSize().verticalScroll(scroll)
        else Modifier.fillMaxWidth()

        EmptyContent(message, frame, actions)
    }
}

@Composable
fun EmptyContent(message: String, modifier: Modifier = Modifier, actions: List<EmptyScreenCommand>? = null,
    decoration: (@Composable () -> Unit)? = null) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (decoration != null) decoration() else CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = errorFace(message),
                modifier = Modifier.alpha(ContentAlpha.SECONDARY).clearAndSetSemantics {},
                style = MaterialTheme.typography.displayMedium,
            )
        }

        Text(
            text = message,
            modifier = Modifier
                .paddingFromBaseline(top = 24.dp)
                .alpha(ContentAlpha.SECONDARY),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )

        if (!actions.isNullOrEmpty()) {
            Row(
                modifier = Modifier
                    .padding(top = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                actions.fastForEach {
                    ActionButton(
                        modifier = Modifier.weight(1f),
                        title = it.title,
                        icon = it.icon,
                        onClick = it.onClick,
                    )
                }
            }
        }
    }
}

private val ErrorFaces = listOf(
    "(･o･;)",
    "Σ(ಠ_ಠ)",
    "ಥ_ಥ",
    "(˘･_･˘)",
    "(；￣Д￣)",
    "(･Д･。",
    "(╬ಠ益ಠ)",
    "(╥﹏╥)",
    "(⋟﹏⋞)",
    "Ò︵Ó",
    " ˙ᯅ˙)",
    "(¬_¬)",
)

/**
 * One of Mihon's faces, which Mihon draws at random: here the message picks it, so that each empty state keeps its face
 * from one run to the next, and its screenshot with it.
 */
internal fun errorFace(message: String): String = ErrorFaces[message.hashCode().mod(ErrorFaces.size)]

@Composable
fun EmptyScreen(message: String, modifier: Modifier = Modifier, actionLabel: String? = null,
    onAction: (() -> Unit)? = null) {
    val actions = if (actionLabel != null && onAction != null) {
        listOf(EmptyScreenCommand(actionLabel, Icons.Rounded.Refresh, onAction))
    } else null

    EmptyScreen(message, modifier, actions)
}

data class EmptyScreenCommand(val title: String, val icon: ImageVector, val onClick: () -> Unit)

@Deprecated("Use EmptyScreenCommand", ReplaceWith("EmptyScreenCommand"))
typealias EmptyScreenAction = EmptyScreenCommand
