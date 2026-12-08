package com.novelrealm.mobile.core.data.vault

/** Where the session token rests between two launches, never readable on the disk. */
interface TokenVault {

    /** Null when no token is stored, or when the stored one can no longer be opened. */
    fun read(): String?

    fun write(token: String)

    fun clear()
}
