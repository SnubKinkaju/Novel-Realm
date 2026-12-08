package com.novelrealm.mobile.core.designsystem.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Asks before leaving a form whose changes were not saved: their loss cannot be undone, the one place a confirmation
 * belongs. [onDiscard] leaves without them, [onKeep] goes back to the form.
 */
@Composable
fun NrDiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit, modifier: Modifier = Modifier) {
    NrConfirmDialog(NrConfirmation("Abandonner les modifications ?", "Vos modifications ne seront pas enregistrées.",
        "Abandonner", cancelLabel = "Continuer", destructive = true), NrConfirmEvents(onDiscard, onKeep), modifier)
}
