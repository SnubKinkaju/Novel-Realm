package com.novelrealm.mobile.core.data.vault

/** A session an earlier version of the app stored another way, which is moved once into the current stores. */
interface LegacySession {

    /** Its entries by name, empty when they can no longer be read; null when there is no such session. */
    fun read(): Map<String, Any>?

    /** Removes it for good, with its key. */
    fun delete()
}

/**
 * Moves the token found under [tokenName] into [vault], unless the vault already holds a newer one, then deletes the
 * session: an update keeps the member signed in, and the old file never outlives it. Returns the entries, or null when
 * there was no such session.
 */
fun LegacySession.moveTo(vault: TokenVault, tokenName: String): Map<String, Any>? {
    val session = read() ?: return null
    val token = (session[tokenName] as? String)?.takeIf { it.isNotBlank() }

    if (token != null && vault.read() == null) vault.write(token)

    delete()

    return session
}
