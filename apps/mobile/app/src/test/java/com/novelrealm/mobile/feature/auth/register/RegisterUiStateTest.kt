package com.novelrealm.mobile.feature.auth.register

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val EMAIL = "lectrice@example.com"
private const val PASSWORD = "motdepasse"

class RegisterUiStateTest {

    @Test
    fun theAccountIsSentOnlyWithinTheBoundsOfTheServer() {
        assertTrue(RegisterUiState().canSubmit(pseudo = " Lia ", email = EMAIL, password = PASSWORD))
        assertFalse(RegisterUiState().canSubmit(pseudo = "Li ", email = EMAIL, password = PASSWORD))
        assertFalse(RegisterUiState().canSubmit(pseudo = "L".repeat(31), email = EMAIL, password = PASSWORD))
        assertFalse(RegisterUiState().canSubmit(pseudo = "Lia", email = EMAIL, password = "court"))
        assertFalse(RegisterUiState().canSubmit(pseudo = "Lia", email = "", password = PASSWORD))
    }

    @Test
    fun aPasswordOverTheBytesTheServerHashesIsNeverSent() {
        assertTrue(RegisterUiState().canSubmit(pseudo = "Lia", email = EMAIL, password = "a".repeat(72)))
        assertFalse(RegisterUiState().canSubmit(pseudo = "Lia", email = EMAIL, password = "a".repeat(73)))
        assertFalse(RegisterUiState().canSubmit(pseudo = "Lia", email = EMAIL, password = "é".repeat(40)))
    }

    @Test
    fun nothingIsSentWhileASubmitIsUnderway() {
        assertFalse(RegisterUiState(isSubmitting = true).canSubmit(pseudo = "Lia", email = EMAIL, password = PASSWORD))
    }
}
