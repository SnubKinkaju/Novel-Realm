package com.novelrealm.mobile.feature.account.security

import kotlinx.serialization.Serializable

@Serializable
data object AccountRoute

/** [onAccountDeleted] runs once the account is gone and the session closed. */
data class AccountNavigation(
    val onBack: () -> Unit,
    val onAccountDeleted: () -> Unit,
)
