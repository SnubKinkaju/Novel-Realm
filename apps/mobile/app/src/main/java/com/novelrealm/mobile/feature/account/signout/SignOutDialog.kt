package com.novelrealm.mobile.feature.account.signout

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation

/**
 * The count of the changes a sign-out leaves on the phone: "37 changes not saved yet", then trying again or signing
 * out anyway; or, before removing this phone's data, how many would be lost.
 */
@Composable
internal fun SignOutDialog(state: SignOutUiState, onAction: (SignOutAction) -> Unit, modifier: Modifier = Modifier) {
    if (!state.asking) return

    val count = state.pending.toInt()
    val dismiss = { onAction(SignOutAction.Dismiss) }
    val prompt = if (state.removeData) {
        NrConfirmation(stringResource(R.string.account_sign_out_remove_title),
            if (count > 0) {
                pluralStringResource(R.plurals.account_sign_out_remove_message, count, count)
            } else {
                stringResource(R.string.account_sign_out_remove_empty_message)
            },
            stringResource(R.string.account_sign_out_remove_confirm), destructive = true)
    } else {
        NrConfirmation(stringResource(R.string.account_sign_out_pending_title),
            pluralStringResource(R.plurals.account_sign_out_pending_message, count, count),
            stringResource(R.string.account_sign_out_anyway), cancelLabel = stringResource(R.string.common_retry))
    }

    val retry = { onAction(SignOutAction.Retry) }
    val cancel = if (state.removeData) dismiss else retry

    NrConfirmDialog(prompt, NrConfirmEvents({ onAction(SignOutAction.Confirm) }, cancel, onDismiss = dismiss),
        modifier)
}
