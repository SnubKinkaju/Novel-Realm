package com.novelrealm.mobile.feature.auth.form

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldKind
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

private const val EXPIRY_NOTICE = "Votre session a expiré."

@Composable
internal fun AuthForm(
    mode: AuthFormMode,
    state: AuthFormState,
    events: AuthFormEvents,
    modifier: Modifier = Modifier,
) {
    val registering = mode == AuthFormMode.Register
    val pseudo = rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val email = rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val password = remember { mutableStateOf(TextFieldValue()) }
    val focus = remember { AuthField.entries.associateWith { FocusRequester() } }
    val send = {
        if (!state.isSubmitting) events.onSubmit(pseudo.value.text, email.value.text, password.value.text)
    }

    val complete = mode.canSubmit(pseudo.value.text, email.value.text, password.value.text)
    val username = if (registering) ContentType.NewUsername else ContentType.Username
    val passwordType = if (registering) ContentType.NewPassword else ContentType.Password
    AuthFieldFocus(state, focus)

    AuthLayout(mode.subtitle, modifier = modifier, actions = { showSwitch ->
        state.errorAt(null)?.let {
            AuthMessage(it)
            Spacer(Modifier.height(NrSpace.lg))
        }

        AuthButtons(mode, submitStatus(state.isSubmitting, complete), send, events.onSwitch.takeIf { showSwitch })
    }) {
        if (state.showsExpiryNotice) {
            AuthMessage(EXPIRY_NOTICE)
            Spacer(Modifier.height(NrSpace.lg))
        }

        if (registering) {
            CredentialField(
                NrFieldModel(pseudo.value, AuthField.Pseudo.label, error = state.errorAt(AuthField.Pseudo),
                    enabled = !state.isSubmitting, imeAction = ImeAction.Next, clearable = false),
                NrFieldEvents(pseudo.updateField(AuthField.Pseudo, events),
                    KeyboardActions(onNext = { focus.getValue(AuthField.Email).requestFocus() })),
                focus.getValue(AuthField.Pseudo),
            )

            Spacer(Modifier.height(NrSpace.lg))
        }

        CredentialField(
            NrFieldModel(email.value, AuthField.Email.label, NrFieldKind.Email, error = state.errorAt(AuthField.Email),
                enabled = !state.isSubmitting, imeAction = ImeAction.Next, clearable = false,
                autofill = ContentType.EmailAddress + username),
            NrFieldEvents(email.updateField(AuthField.Email, events),
                KeyboardActions(onNext = { focus.getValue(AuthField.Password).requestFocus() })),
            focus.getValue(AuthField.Email),
        )

        Spacer(Modifier.height(NrSpace.lg))
        CredentialField(
            NrFieldModel(password.value, mode.passwordLabel, NrFieldKind.Password,
                error = state.errorAt(AuthField.Password), enabled = !state.isSubmitting, imeAction = ImeAction.Send,
                clearable = false, autofill = passwordType),
            NrFieldEvents(password.updateField(AuthField.Password, events), KeyboardActions(onSend = { send() })),
            focus.getValue(AuthField.Password),
        )
    }
}

private fun AuthFormMode.canSubmit(pseudo: String, email: String, password: String) =
    email.isNotBlank() && password.isNotBlank() && (this != AuthFormMode.Register || pseudo.isNotBlank())

@Composable
private fun AuthFieldFocus(state: AuthFormState, focus: Map<AuthField, FocusRequester>) {
    val keyboard = LocalSoftwareKeyboardController.current

    SideEffect(state.error, state.errorField) {
        state.errorField?.let { focus.getValue(it).requestFocus() }
    }

    SideEffect(state.isSubmitting) {
        if (state.isSubmitting) keyboard?.hide()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CredentialField(model: NrFieldModel, events: NrFieldEvents, focus: FocusRequester) {
    val reveal = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)

    LaunchedEffect(focused, keyboardHeight, model.error) {
        if (focused) reveal.bringIntoView()
    }

    AuthTextField(model, events, Modifier.bringIntoViewRequester(reveal).onFocusChanged { focused = it.hasFocus }
        .focusRequester(focus))
}

private fun AuthFormState.errorAt(field: AuthField?) = error.takeIf { errorField == field }

private fun MutableState<TextFieldValue>.updateField(
    field: AuthField, events: AuthFormEvents,
): (TextFieldValue) -> Unit = { next ->
    if (next.text != value.text) events.onEdit(field)
    value = next
}

private fun submitStatus(busy: Boolean, complete: Boolean): NrButtonStatus = when {
    busy -> NrButtonStatus.Loading
    complete -> NrButtonStatus.Ready
    else -> NrButtonStatus.Disabled
}
