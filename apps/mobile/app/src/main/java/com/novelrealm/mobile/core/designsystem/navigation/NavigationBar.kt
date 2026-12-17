// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

private const val FIT_ATTEMPTS = 4

@Composable
fun <T> NavigationBar(items: NavigationItems<T>, modifier: Modifier = Modifier, rail: Boolean = false,
    windowInsets: WindowInsets = NavigationBarDefaults.windowInsets) {
    val (destinations, selected, onSelect) = items

    if (rail) {
        NavigationRail(modifier, containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(NrElevation.bar),
            windowInsets = windowInsets) {
            Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                destinations.forEach { item ->
                    NavigationRailItem(selected == item.key, { onSelect(item.key) },
                        icon = { DestinationIcon(item, selected) }, modifier = Modifier.announcement(item),
                        label = { DestinationLabel(item.title) })
                }
            }
        }
    } else {
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val cell = navigationLabelWidth(maxWidth, destinations.size)
            val fitted = rememberFittedLabel(destinations.map { it.title }, cell)

            androidx.compose.material3.NavigationBar(windowInsets = windowInsets) {
                destinations.forEach { item ->
                    NavigationBarItem(selected == item.key, { onSelect(item.key) },
                        icon = { DestinationIcon(item, selected) }, modifier = Modifier.announcement(item),
                        label = { DestinationLabel(item.title, Modifier.requiredWidth(cell), fitted) })
                }
            }
        }
    }
}

private data class FitKey(val titles: List<String>, val style: TextStyle, val width: Int, val density: Float,
    val fontScale: Float)

/**
 * The fitted label styles of the process. The bar of the tabs is composed afresh at each return from a full-screen
 * screen, and measuring its five labels again cost a few milliseconds of that frame. Composition runs on the main
 * thread only, and the keys are a handful: one per width and font scale the bar was shown at.
 */
private val fittedLabels = HashMap<FitKey, TextStyle>()

/** The label style of the bar, measured once per process for each width and font scale. */
@Composable
private fun rememberFittedLabel(titles: List<String>, cell: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge

    return remember(titles, measurer, cell, style, density) {
        val width = with(density) { cell.toPx() }.toInt().coerceAtLeast(1)

        fittedLabels.getOrPut(FitKey(titles, style, width, density.density, density.fontScale)) {
            measurer.fit(titles, style, width, density)
        }
    }
}

/**
 * The largest [style] at which every title fits [width] on one line, at the user's font scale. The letter spacing
 * shrinks with the size, or « Bibliothèque » still overflows a fifth of 360 dp at a large font scale.
 */
private fun TextMeasurer.fit(titles: List<String>, style: TextStyle, width: Int, density: Density): TextStyle {
    var fitted = style

    repeat(FIT_ATTEMPTS) {
        val widest = titles.maxOfOrNull { title -> measure(title, fitted, maxLines = 1, density = density).size.width }
            ?: 0

        if (widest <= width) return fitted

        val ratio = width.toFloat() / widest
        val spacing = fitted.letterSpacing.takeIf { letters -> letters.isSpecified }?.times(ratio)
            ?: fitted.letterSpacing

        fitted = fitted.copy(fontSize = fitted.fontSize * ratio, letterSpacing = spacing)
    }

    return fitted
}

@Composable
private fun DestinationLabel(title: String, modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelLarge) {
    Text(title, modifier, maxLines = 1, overflow = TextOverflow.Ellipsis, style = style, textAlign = TextAlign.Center)
}

internal fun navigationLabelWidth(width: Dp, destinations: Int): Dp =
    (width / destinations.coerceAtLeast(1) - NrSpace.xs).coerceAtLeast(NrSpace.none)

@Composable
private fun Modifier.announcement(item: NavigationDestination<*>): Modifier {
    val value = item.badgeDescription ?: item.countLabel
        ?: if (item.dot) stringResource(R.string.common_unread_state) else return this

    return semantics { stateDescription = value }
}

@Composable
private fun <T> DestinationIcon(item: NavigationDestination<T>, selected: T) {
    BadgedBox(badge = { DestinationBadge(item) }) {
        val shown = selected == item.key

        if (item.picture != null) item.picture(shown) else Icon(if (shown) item.activeIcon else item.icon, null)
    }
}

/** Hidden from a screen reader, which hears the destination's announcement instead. */
@Composable
private fun <T> DestinationBadge(item: NavigationDestination<T>) {
    val label = item.countLabel

    when {
        label != null -> Badge(Modifier.clearAndSetSemantics {}) { Text(label) }
        item.dot -> Badge(Modifier.clearAndSetSemantics {})
    }
}
