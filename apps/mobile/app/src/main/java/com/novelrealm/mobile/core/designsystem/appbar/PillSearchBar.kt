package com.novelrealm.mobile.core.designsystem.appbar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/**
 * A bar that is a search, as Instagram opens one: the way back, then a filled pill with a loupe and the field, which
 * takes the focus while it is empty, and a cross once something is typed.
 */
@Composable
fun PillSearchBar(query: String, onChange: (String) -> Unit, options: PillSearchOptions,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }

    Row(modifier.fillMaxWidth().background(colors.background).heightIn(min = NrSize.bar)
        .padding(start = NrSpace.xs, end = NrSpace.md), horizontalArrangement = Arrangement.spacedBy(NrSpace.xs),
        verticalAlignment = Alignment.CenterVertically) {
        NrIconButton(NrIconButtonSpec("Retour", Icons.AutoMirrored.Outlined.ArrowBack), options.onBack)

        Row(Modifier.weight(1f).heightIn(min = NrSize.touch - NrSpace.xs).clip(NrShape.pill)
            .background(colors.surfaceVariant).padding(start = NrSpace.md + NrSpace.hair),
            horizontalArrangement = Arrangement.spacedBy(NrSpace.sm + NrSpace.hair),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, null, Modifier.size(NrSize.iconInline), colors.onSurfaceVariant)
            SearchText(query, onChange, focus, options)

            if (query.isNotEmpty()) {
                NrIconButton(NrIconButtonSpec("Effacer la recherche", Icons.Outlined.Close), {
                    onChange("")
                    focus.requestFocus()
                })
            } else {
                Box(Modifier.size(NrSpace.md))
            }
        }
    }
}

/** What a pill search bar says and does: its [placeholder], the way back, and what the keyboard's search key does. */
data class PillSearchOptions(val placeholder: String, val onBack: () -> Unit, val onSearch: (String) -> Unit = {})

/** The field of the bar, which takes the width the loupe and the cross leave. */
@Composable
private fun RowScope.SearchText(query: String, onChange: (String) -> Unit, focus: FocusRequester,
    options: PillSearchOptions) {
    val colors = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val manager = LocalFocusManager.current
    val style = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface)

    BasicTextField(query, onChange, Modifier.weight(1f).focusRequester(focus).semantics {
        contentDescription = options.placeholder
    }, textStyle = style, singleLine = true, cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            options.onSearch(query)
            manager.clearFocus()
            keyboard?.hide()
        }), decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(options.placeholder, style = style.copy(color = colors.onSurfaceVariant), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }

                inner()
            }
        })

    LaunchedEffect(Unit) {
        if (query.isEmpty()) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
}
