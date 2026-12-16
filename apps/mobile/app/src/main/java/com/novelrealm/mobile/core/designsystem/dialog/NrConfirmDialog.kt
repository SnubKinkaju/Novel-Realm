package com.novelrealm.mobile.core.designsystem.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.window.Dialog
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.field.NrTextField
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/**
 * What a confirmation asks. [enabled] false keeps the confirm button off while the action cannot run, as a deletion
 * the server must carry out while the device is offline.
 */
data class NrConfirmation(val title: String, val message: String, val confirmLabel: String,
    val cancelLabel: String? = null, val destructive: Boolean = false, val requiredText: String? = null,
    val input: TextFieldValue = TextFieldValue(), val busy: Boolean = false, val error: String? = null,
    val enabled: Boolean = true) {
    internal val canConfirm get() = enabled && !busy && (requiredText == null || input.text == requiredText)
}

/** The answers of a confirmation; [onDismiss], a tap beside it or back, is [onCancel] unless the cancel does more. */
data class NrConfirmEvents(val onConfirm: () -> Unit, val onCancel: () -> Unit,
    val onInput: (TextFieldValue) -> Unit = {}, val onDismiss: () -> Unit = onCancel)

@Composable
fun NrConfirmDialog(prompt: NrConfirmation, events: NrConfirmEvents, modifier: Modifier = Modifier,
    owner: NrAppearance = materialAppearance()) {
    var sent by remember(prompt.busy, prompt.error, prompt.input) { mutableStateOf(false) }
    val submit = {
        if (prompt.canConfirm && !sent) {
            sent = true
            events.onConfirm()
        }
    }

    Dialog(onDismissRequest = { if (!prompt.busy) events.onDismiss() }) {
        val focus = remember { FocusRequester() }
        SideEffect(Unit) { focus.requestFocus() }
        NrSurface(NrSurfaceSpec(NrSurfaceRole.Raised, NrShape.hero, NrElevation.modal),
            modifier.semantics { paneTitle = prompt.title }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(NrSpace.xl),
                verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
                NrText(NrTextRole.Title, prompt.title)
                NrText(NrTextRole.Body, prompt.message)
                owner.ConfirmationInput(prompt, events.onInput, submit, focus)
                NrButton(prompt.submitButton(sent), submit, Modifier.fillMaxWidth(), owner = owner)
                owner.CancelButton(prompt, events.onCancel, focus)
            }
        }
    }
}


@Composable
private fun NrAppearance.ConfirmationInput(prompt: NrConfirmation, onInput: (TextFieldValue) -> Unit,
    submit: () -> Unit,
    focus: FocusRequester) {
    val token = prompt.requiredText

    if (token != null) {
        NrTextField(
            NrFieldModel(prompt.input, stringResource(R.string.kit_confirm_token_hint, token), error = prompt.error,
                readOnly = prompt.busy,
            imeAction = ImeAction.Done), NrFieldEvents(onInput, KeyboardActions(onDone = { submit() })),
            Modifier.focusRequester(focus), owner = this@ConfirmationInput)
    } else {
        prompt.error?.let {
            NrText(NrTextRole.Secondary, it, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Composable
private fun NrAppearance.CancelButton(prompt: NrConfirmation, cancel: () -> Unit, focus: FocusRequester) {
    val initial = if (prompt.requiredText == null) Modifier.focusRequester(focus) else Modifier
    val status = if (prompt.busy) NrButtonStatus.Disabled else NrButtonStatus.Ready
    NrButton(NrButtonSpec(prompt.cancelLabel ?: stringResource(R.string.common_cancel), NrButtonKind.Text, status),
        cancel, initial.fillMaxWidth(), owner =
        this@CancelButton)
}

private fun NrConfirmation.submitButton(sent: Boolean): NrButtonSpec {
    val state = when {
        busy -> NrButtonStatus.Loading
        !canConfirm || sent -> NrButtonStatus.Disabled
        else -> NrButtonStatus.Ready
    }

    val kind = if (destructive) NrButtonKind.Destructive else NrButtonKind.Primary

    return NrButtonSpec(confirmLabel, kind, state)
}
