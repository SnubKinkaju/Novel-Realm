package com.novelrealm.mobile.feature.auth.form

internal enum class SubmitButtonStatus {
    READY,
    DISABLED,
    LOADING;

    companion object {
        fun of(canSubmit: Boolean, isSubmitting: Boolean): SubmitButtonStatus = when {
            isSubmitting -> LOADING
            canSubmit -> READY
            else -> DISABLED
        }
    }
}
