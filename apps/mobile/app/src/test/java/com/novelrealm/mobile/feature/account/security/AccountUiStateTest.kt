package com.novelrealm.mobile.feature.account.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountUiStateTest {

    @Test
    fun aShortNewPasswordIsFlaggedOnlyOnceTyped() {
        assertFalse(PasswordForm().isNewPasswordTooShort)
        assertTrue(PasswordForm(newPassword = "court").isNewPasswordTooShort)
        assertFalse(PasswordForm(newPassword = "assez-long").isNewPasswordTooShort)
    }

    @Test
    fun aNewPasswordOverTheBytesTheServerHashesIsFlaggedAndNeverSent() {
        val accented = "é".repeat(40)

        assertFalse(PasswordForm(newPassword = "a".repeat(72)).isNewPasswordTooLong)
        assertTrue(PasswordForm(newPassword = accented).isNewPasswordTooLong)
        assertFalse(AccountUiState(passwordForm = PasswordForm("ancien", accented, accented)).canChangePassword)
    }

    @Test
    fun aMismatchedConfirmationIsFlaggedOnlyOnceTyped() {
        assertFalse(PasswordForm(newPassword = "assez-long").isConfirmationMismatched)
        assertTrue(PasswordForm(newPassword = "assez-long", confirmation = "assez").isConfirmationMismatched)
    }

    @Test
    fun theChangeIsSentOnlyWhenTheFormIsCompleteAndNoChangeIsUnderway() {
        val complete = PasswordForm("ancien", "assez-long", "assez-long")

        assertTrue(AccountUiState(passwordForm = complete).canChangePassword)
        assertFalse(AccountUiState(passwordForm = complete, isChangingPassword = true).canChangePassword)
        assertFalse(AccountUiState(passwordForm = complete.copy(currentPassword = " ")).canChangePassword)
        assertFalse(AccountUiState(passwordForm = complete.copy(confirmation = "assez-lon")).canChangePassword)
    }
}
