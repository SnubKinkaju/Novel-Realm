package com.novelrealm.mobile.core.designsystem.text

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import com.novelrealm.mobile.core.designsystem.theme.header

@Composable
fun NrText(role: NrTextRole, text: CharSequence, modifier: Modifier = Modifier,
    options: NrTextOptions = NrTextOptions()) {
    val target = if (role.isHeading) modifier.semantics { heading() } else modifier
    val type = MaterialTheme.typography
    val style = options.style ?: when (role) {
        NrTextRole.Header -> type.header
        else -> role.style?.invoke(type) ?: LocalTextStyle.current
    }

    if (text is AnnotatedString) {
        Text(text, target, color = options.color, style = style, maxLines = options.maxLines,
            minLines = options.minLines, overflow = options.overflow, fontWeight = options.fontWeight,
            fontStyle = options.fontStyle, textAlign = options.textAlign,
            onTextLayout = options.onTextLayout ?: {})
    } else {
        Text(text.toString(), target, color = options.color, style = style, maxLines = options.maxLines,
            minLines = options.minLines, overflow = options.overflow, fontWeight = options.fontWeight,
            fontStyle = options.fontStyle, textAlign = options.textAlign, onTextLayout = options.onTextLayout)
    }
}
