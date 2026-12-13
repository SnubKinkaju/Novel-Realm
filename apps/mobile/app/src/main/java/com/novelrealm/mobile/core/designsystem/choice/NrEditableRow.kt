package com.novelrealm.mobile.core.designsystem.choice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.field.NrTextField
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

data class NrEditableValue(val label: String, val value: String, val draft: TextFieldValue? = null,
    val error: String? = null, val busy: Boolean = false)

data class NrEditEvents(val onEdit: () -> Unit, val onChange: (TextFieldValue) -> Unit,
    val onCommit: () -> Unit, val onCancel: () -> Unit)

@Composable
fun NrEditableRow(value: NrEditableValue, events: NrEditEvents, modifier: Modifier = Modifier, owner: NrAppearance =
    materialAppearance()) {
    val draft = value.draft

    if (draft == null) {
        owner.NrListRow(NrRowSpec(value.value, overline = value.label, onClick = events.onEdit), modifier,
            trailing = { Icon(Icons.Outlined.Edit, null) })

        return
    }

    val focus = remember { FocusRequester() }
    var submitted by remember(value.busy, value.error, draft.text) { mutableStateOf(false) }
    val ready = !value.busy && draft.text.isNotBlank() && !submitted
    val commit = {
        if (ready && !submitted) {
            submitted = true
            events.onCommit()
        }
    }

    BackHandler { if (!value.busy) events.onCancel() }
    SideEffect(Unit) { focus.requestFocus() }

    Column(modifier.padding(NrSpace.lg)) {
        NrTextField(NrFieldModel(draft, value.label, error = value.error, readOnly = value.busy,
            imeAction = ImeAction.Done), NrFieldEvents(events.onChange, KeyboardActions(onDone = {
            commit()
        })), Modifier.focusRequester(focus), owner = owner)

        val state = when {
            value.busy -> NrButtonStatus.Loading
            ready -> NrButtonStatus.Ready
            else -> NrButtonStatus.Disabled
        }

        NrButton(NrButtonSpec(stringResource(R.string.common_save), state = state), commit, Modifier.fillMaxWidth(),
            owner = owner)
        NrButton(NrButtonSpec(stringResource(R.string.common_cancel), NrButtonKind.Text,
            if (value.busy) NrButtonStatus.Disabled else NrButtonStatus.Ready),
                events.onCancel, Modifier.fillMaxWidth(), owner = owner)
    }
}
