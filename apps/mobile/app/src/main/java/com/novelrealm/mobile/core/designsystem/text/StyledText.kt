package com.novelrealm.mobile.core.designsystem.text

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

private val positional = Regex("""%(?:(\d+)\$([sd])|(%))""")

/** Formats positional text and integer arguments, styling each occurrence by its zero-based argument index. */
@Composable
internal fun styledStringResource(@StringRes id: Int, vararg args: Any, style: (Int) -> SpanStyle): AnnotatedString {
    val template = stringResource(id)
    val locale = LocalConfiguration.current.locales[0]

    return buildAnnotatedString {
        var offset = 0

        for (match in positional.findAll(template)) {
            append(template.substring(offset, match.range.first))

            if (match.value == "%%") append("%") else {
                val index = match.groupValues[1].toInt() - 1
                val value = String.format(locale, "%" + match.groupValues[2], args[index])
                withStyle(style(index)) { append(value) }
            }

            offset = match.range.last + 1
        }

        append(template.substring(offset))
    }
}
