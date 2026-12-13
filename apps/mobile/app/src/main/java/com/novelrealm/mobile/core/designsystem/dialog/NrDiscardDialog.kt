package com.novelrealm.mobile.core.designsystem.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R

/**
 * Asks before leaving a form whose changes were not saved: their loss cannot be undone, the one place a confirmation
 * belongs. [onDiscard] leaves without them, [onKeep] goes back to the form.
 */
@Composable
fun NrDiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit, modifier: Modifier = Modifier) {
    NrConfirmDialog(
        NrConfirmation(stringResource(R.string.kit_discard_confirm), stringResource(R.string.kit_discard_message),
        stringResource(R.string.kit_discard_label), cancelLabel = stringResource(R.string.kit_discard_continue_label),
            destructive = true), NrConfirmEvents(onDiscard, onKeep), modifier)
}
