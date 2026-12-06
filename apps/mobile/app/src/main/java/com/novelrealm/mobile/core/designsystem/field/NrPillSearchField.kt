package com.novelrealm.mobile.core.designsystem.field

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/**
 * A filled pill with a loupe and the field, a cross once something is typed, as the search of a picker in a sheet. The
 * keyboard's search key puts the keyboard away, so that the results show whole.
 */
@Composable
fun NrPillSearchField(value: TextFieldValue, onChange: (TextFieldValue) -> Unit, spec: NrPillSearchSpec,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }

    Row(modifier.fillMaxWidth().heightIn(min = NrSize.touch - NrSpace.xs).clip(NrShape.pill)
        .background(colors.surfaceVariant).padding(start = NrSpace.md + NrSpace.hair),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.sm + NrSpace.hair),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Search, null, Modifier.size(NrSize.iconInline), colors.onSurfaceVariant)
        PillText(value, onChange, spec.placeholder, Modifier.weight(1f).focusRequester(focus))

        spec.mark?.let { mark ->
            Text(mark, Modifier.clearAndSetSemantics {}, colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }

        if (value.text.isNotEmpty()) {
            NrIconButton(NrIconButtonSpec("Effacer la recherche", Icons.Outlined.Close), {
                onChange(TextFieldValue())
                focus.requestFocus()
            })
        } else {
            Box(Modifier.size(NrSpace.md))
        }
    }
}

/**
 * What a pill search field says: its [placeholder], and a [mark] at its end, as the name of the source of the results,
 * or null for none.
 */
data class NrPillSearchSpec(val placeholder: String, val mark: String? = null)

@Composable
private fun PillText(value: TextFieldValue, onChange: (TextFieldValue) -> Unit, placeholder: String,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val style = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface)

    BasicTextField(value, onChange, modifier.semantics { contentDescription = placeholder }, textStyle = style,
        singleLine = true, cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            focusManager.clearFocus()
            keyboard?.hide()
        }), decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.text.isEmpty()) {
                    Text(placeholder, style = style.copy(color = colors.onSurfaceVariant), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }

                inner()
            }
        })
}
