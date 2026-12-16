package com.novelrealm.mobile.feature.account.signout

/**
 * Where a sign-out stands. While [flushing], the changes waiting go to the server, 5 s at most; then [asking] shows how
 * many still wait, [pending], before the member confirms; [done] signs out.
 */
data class SignOutUiState(
    val flushing: Boolean = false,
    val asking: Boolean = false,
    val removeData: Boolean = false,
    val pending: Long = 0,
    val done: Boolean = false,
)
