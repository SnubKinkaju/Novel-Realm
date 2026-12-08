// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.scaffold

import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.appbar.LocalPageColor

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
data class ScaffoldBars(val topBar: @Composable (TopAppBarScrollBehavior) -> Unit = {},
    val bottomBar: @Composable () -> Unit = {}, val snackbarHost: @Composable () -> Unit = {},
    val floatingActionButton: @Composable () -> Unit = {})

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
data class ScaffoldOptions(val contentWindowInsets: WindowInsets? = null, val containerColor: Color = Color.Unspecified,
    val topBarScrollBehavior: TopAppBarScrollBehavior? = null, val contentColor: Color = Color.Unspecified)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun Scaffold(modifier: Modifier = Modifier, bars: ScaffoldBars = ScaffoldBars(), options: ScaffoldOptions =
    ScaffoldOptions(),
    content: @Composable (PaddingValues) -> Unit) {
    val (topBar, bottomBar, snackbarHost, floatingActionButton) = bars
    val topBarScrollBehavior = options.topBarScrollBehavior ?: TopAppBarDefaults.pinnedScrollBehavior(
        rememberTopAppBarState())
    val containerColor = options.containerColor.takeOrElse { MaterialTheme.colorScheme.background }
    // As NrScreen's frame: the bars' size even while the reader hides them, so a page under it stays still.
    val contentWindowInsets = options.contentWindowInsets ?:
        ScaffoldDefaults.contentWindowInsets.union(WindowInsets.systemBarsIgnoringVisibility)
    var fabHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    androidx.compose.material3.Scaffold(
        modifier = modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        topBar = { CompositionLocalProvider(LocalPageColor provides containerColor) { topBar(topBarScrollBehavior) } },
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        floatingActionButton = {
            Box(Modifier.onSizeChanged { fabHeight = it.height }) {
                floatingActionButton()
            }
        },
        floatingActionButtonPosition = FabPosition.End,
        containerColor = containerColor,
        contentColor = options.contentColor.takeOrElse { contentColorFor(containerColor) },
        contentWindowInsets = contentWindowInsets,
    ) { contentPadding ->
        val paddingValues = remember(contentPadding, density) {
            FabAwarePaddingValues(contentPadding) {
                if (fabHeight == 0) 0.dp else with(density) { fabHeight.toDp() } + FabSpacing
            }
        }

        CompositionLocalProvider(LocalPageColor provides containerColor) { content(paddingValues) }
    }
}

private class FabAwarePaddingValues(
    private val base: PaddingValues,
    private val extraBottom: () -> Dp,
) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
        base.calculateLeftPadding(layoutDirection)

    override fun calculateTopPadding(): Dp = base.calculateTopPadding()

    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
        base.calculateRightPadding(layoutDirection)

    override fun calculateBottomPadding(): Dp = base.calculateBottomPadding() + extraBottom()
}

private val FabSpacing = 16.dp
