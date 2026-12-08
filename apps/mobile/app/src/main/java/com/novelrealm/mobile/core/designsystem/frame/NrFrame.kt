// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.frame

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

sealed interface NrBarMode {
    data object Fixed : NrBarMode
    data object Collapsing : NrBarMode

    data class Hero(val visibleHeight: Dp) : NrBarMode
}

/** [closing] draws « Fermer » with a cross in place of the back arrow, for a screen dismissed as a composer is. */
data class NrTopBarSpec(
    val title: String,
    val onBack: (() -> Unit)? = null,
    val mode: NrBarMode? = null,
    val closing: Boolean = false,
    val actions: @Composable () -> Unit = {},
)

enum class NrSheetHeight { Content, Partial, Expanded }

sealed interface NrFrame {
    sealed interface Page : NrFrame {
        val topBar: NrTopBarSpec?
        val bottomBar: (@Composable () -> Unit)? get() = null
        val defaultMode: NrBarMode
    }

    data class Tab(
        override val topBar: NrTopBarSpec? = null,
        override val bottomBar: (@Composable () -> Unit)? = null,
    ) : Page {
        override val defaultMode = NrBarMode.Fixed
    }

    data class Detail(
        override val topBar: NrTopBarSpec? = null,
        override val bottomBar: (@Composable () -> Unit)? = null,
        val listRestorationKey: String? = null,
    ) : Page {
        override val defaultMode = NrBarMode.Fixed
    }

    data class Immersive(
        val background: Color,
        val chromeVisible: Boolean = true,
        val topBar: @Composable () -> Unit = {},
        val bottomBar: @Composable () -> Unit = {},
    ) : NrFrame

    data class Sheet(
        val title: String,
        val onDismiss: () -> Unit,
        val height: NrSheetHeight = NrSheetHeight.Content,
    ) : NrFrame
}
