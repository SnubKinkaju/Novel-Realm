package com.novelrealm.mobile.core.database.profile

/**
 * Whose reading a database holds: the phone's own while signed out, or one account's. [name] goes into the file name,
 * the unique names of the profile's jobs and the routes, so that nothing of one profile acts on another.
 */
sealed interface ProfileKey {
    val name: String

    val fileName: String get() = "reading-$name.db"

    data object Local : ProfileKey {
        override val name: String = "local"
    }

    data class Account(val accountId: Long) : ProfileKey {
        override val name: String get() = accountId.toString()
    }

    companion object {
        fun of(accountId: Long?): ProfileKey = accountId?.let(::Account) ?: Local
    }
}
