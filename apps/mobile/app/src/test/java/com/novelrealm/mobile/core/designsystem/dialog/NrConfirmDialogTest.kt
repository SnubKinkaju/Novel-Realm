package com.novelrealm.mobile.core.designsystem.dialog

import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NrConfirmDialogTest {
    @Test
    fun theExactConfirmationTextIsRequiredAndAnOutstandingRequestCannotBeRepeated() {
        val prompt = NrConfirmation("Effacer", "Brouillons", "Supprimer", requiredText = "Alix")
        assertFalse(prompt.canConfirm)
        assertFalse(prompt.copy(input = TextFieldValue("alix")).canConfirm)
        assertTrue(prompt.copy(input = TextFieldValue("Alix")).canConfirm)
        assertFalse(prompt.copy(input = TextFieldValue("Alix"), busy = true).canConfirm)
    }

    @Test
    fun aConfirmationThatCannotRunNowKeepsItsButtonOff() {
        val prompt = NrConfirmation("Tout retirer", "Historique", "Valider", destructive = true)

        assertTrue(prompt.canConfirm)
        assertFalse(prompt.copy(enabled = false).canConfirm)
    }
}
