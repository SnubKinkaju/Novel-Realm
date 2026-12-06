package com.novelrealm.mobile.core.data.session

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

private const val FILE_NAME = "novelrealm_secure_prefs"
private const val IDENTITY_FILE_NAME = "novelrealm_session"
private const val KEY_TOKEN = "jwt_token"
private const val KEY_SIGNED_IN = "signed_in"
private const val KEY_PSEUDO = "user_pseudo"
private const val KEY_USER_ID = "user_id"
private const val NO_USER_ID = -1L

/**
 * The session token, in preferences encrypted by a key of the Android Keystore so that it is never readable on the
 * disk, and who is signed in, in plain preferences.
 *
 * Opening the encrypted file costs some thirty Keystore calls, which the main thread waited for at every launch: the
 * root of the app only needs to know whether someone is signed in, so that part never touches the Keystore, and the
 * token opens on the first network thread that asks for it, or wherever [SessionStore.restore] runs.
 */
class TokenStore internal constructor(
    openIdentity: (() -> SharedPreferences)? = null,
    openSecure: () -> SharedPreferences,
) {

    constructor(context: Context) : this(
        openIdentity = { context.getSharedPreferences(IDENTITY_FILE_NAME, Context.MODE_PRIVATE) },
        openSecure = { openEncryptedStorage(context) },
    )

    private val secure: SharedPreferences by lazy(openSecure)
    private val identity: SharedPreferences by lazy { (openIdentity ?: openSecure)().also(::adoptLegacyIdentity) }
    private val tokenLock = Any()
    private var token: String? = null
    private var tokenRead = false

    fun saveSession(token: String, pseudo: String?) {
        writeToken(token)
        identity.edit {
            putBoolean(KEY_SIGNED_IN, true)
            putString(KEY_PSEUDO, pseudo)
        }
    }

    fun adoptToken(token: String) = writeToken(token)

    /** Waits for the encrypted file the first time: call it off the main thread. */
    fun getToken(): String? = synchronized(tokenLock) {
        if (!tokenRead) {
            token = secure.getString(KEY_TOKEN, null)
            tokenRead = true
        }

        token
    }

    /** Opens the encrypted file the first time, as [getToken] does. */
    fun hasToken(): Boolean = !getToken().isNullOrBlank()

    fun isSignedIn(): Boolean = identity.getBoolean(KEY_SIGNED_IN, false)

    fun getPseudo(): String? = identity.getString(KEY_PSEUDO, null)

    fun saveUserId(userId: Long) {
        identity.edit { putLong(KEY_USER_ID, userId) }
    }

    /** Null for a session opened by a version of the app that did not keep the id yet. */
    fun getUserId(): Long? = identity.getLong(KEY_USER_ID, NO_USER_ID).takeIf { it != NO_USER_ID }

    fun clear() {
        synchronized(tokenLock) {
            secure.edit { clear() }
            token = null
            tokenRead = true
        }

        // Kept false rather than removed, which would read the encrypted file again at the next launch.
        identity.edit {
            clear()
            putBoolean(KEY_SIGNED_IN, false)
        }
    }

    private fun writeToken(value: String) = synchronized(tokenLock) {
        secure.edit { putString(KEY_TOKEN, value) }
        token = value
        tokenRead = true
    }

    // The versions before kept all of the session in the encrypted file: the first launch after the update reads it
    // there once, on the main thread, and never again.
    private fun adoptLegacyIdentity(plain: SharedPreferences) {
        if (plain.contains(KEY_SIGNED_IN)) return

        val userId = secure.getLong(KEY_USER_ID, NO_USER_ID)

        plain.edit {
            putBoolean(KEY_SIGNED_IN, !secure.getString(KEY_TOKEN, null).isNullOrBlank())
            putString(KEY_PSEUDO, secure.getString(KEY_PSEUDO, null))

            if (userId != NO_USER_ID) putLong(KEY_USER_ID, userId)
        }
    }
}

// The encrypted file becomes unreadable when the Keystore lost its key, after a backup is restored on another device
// for instance, and the crypto library then throws exceptions of many kinds. Starting from an empty file only costs
// the user a new sign-in, where letting it through would crash the app at every launch.
private fun openEncryptedStorage(context: Context): SharedPreferences =
    runCatching { createEncryptedStorage(context) }.getOrElse {
        context.deleteSharedPreferences(FILE_NAME)
        createEncryptedStorage(context)
    }

private fun createEncryptedStorage(context: Context): SharedPreferences {
    val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    return EncryptedSharedPreferences.create(
        context,
        FILE_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
}
