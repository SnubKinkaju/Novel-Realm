package com.novelrealm.mobile.feature.auth.login

import com.novelrealm.mobile.core.designsystem.text.UiText

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginUiStateTest {

    @Test
    fun theCredentialsAreSentOnlyOnceBothAreTypedAndNoSubmitIsUnderway() {
        assertTrue(LoginUiState().canSubmit(email = "a@b.c", password = "secret"))
        assertFalse(LoginUiState().canSubmit(email = " ", password = "secret"))
        assertFalse(LoginUiState().canSubmit(email = "a@b.c", password = ""))
        assertFalse(LoginUiState(isSubmitting = true).canSubmit(email = "a@b.c", password = "secret"))
    }

    @Test
    fun anErrorReplacesTheExpiryNotice() {
        assertTrue(LoginUiState(sessionExpired = true).showsExpiryNotice)
        assertFalse(LoginUiState(sessionExpired = true, error = UiText.Raw("server error")).showsExpiryNotice)
    }
}
