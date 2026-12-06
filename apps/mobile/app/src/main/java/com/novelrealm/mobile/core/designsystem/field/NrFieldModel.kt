package com.novelrealm.mobile.core.designsystem.field

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue

enum class NrFieldKind { Text, Email, Password, Multiline }

data class NrFieldModel(
    val value: TextFieldValue,
    val label: String,
    val kind: NrFieldKind = NrFieldKind.Text,
    val help: String? = null,
    val error: String? = null,
    val enabled: Boolean = true,
    val readOnly: Boolean = false,
    val imeAction: ImeAction = ImeAction.Default,
    val clearable: Boolean = true,
    val lines: IntRange = if (kind == NrFieldKind.Multiline) MULTILINE else 1..1,
    val autofill: ContentType? = when (kind) {
        NrFieldKind.Email -> ContentType.EmailAddress
        NrFieldKind.Password -> ContentType.Password
        else -> null
    },
) {
    internal val canClear get() = clearable && value.text.isNotEmpty()

    internal val keyboardOptions get() = KeyboardOptions(
        keyboardType = when (kind) {
            NrFieldKind.Email -> KeyboardType.Email
            NrFieldKind.Password -> KeyboardType.Password
            else -> KeyboardType.Text
        },
        imeAction = imeAction,
    )
}

private val MULTILINE = 3..Int.MAX_VALUE

data class NrFieldEvents(
    val onChange: (TextFieldValue) -> Unit,
    val keyboardActions: KeyboardActions = KeyboardActions.Default,
)

/** [pill] rounds the field's ends, as a search at the top of a sheet. */
data class NrSearchOptions(val enabled: Boolean = true, val readOnly: Boolean = false, val error: String? = null,
    val pill: Boolean = false) {
    internal val editable get() = enabled && !readOnly
}

data class NrSearchEvents(
    val label: String,
    val onChange: (TextFieldValue) -> Unit,
    val onSearch: (() -> Unit)? = null,
    val onClose: (() -> Unit)? = null,
)

@Deprecated("Use NrSearchOptions", ReplaceWith("NrSearchOptions"))
typealias NrSearchState = NrSearchOptions
