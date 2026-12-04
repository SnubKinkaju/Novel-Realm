package com.novelrealm.mobile.core.data.session

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

private const val FILE_NAME = "novelrealm_secure_prefs"
private const val KEY_TOKEN = "jwt_token"
private const val KEY_PSEUDO = "user_pseudo"

/**
 * The session token and the pseudo of the signed-in user, in preferences encrypted by a key of the Android Keystore,
 * so that the token is never readable on the disk.
 */
class TokenStore internal constructor(openStorage: () -> SharedPreferences) {

    constructor(context: Context) : this({ openEncryptedStorage(context) })

    private val storage: SharedPreferences by lazy(openStorage)

    fun saveSession(token: String, pseudo: String?) {
        storage.edit {
            putString(KEY_TOKEN, token)
            putString(KEY_PSEUDO, pseudo)
        }
    }

    fun getToken(): String? = storage.getString(KEY_TOKEN, null)

    fun getPseudo(): String? = storage.getString(KEY_PSEUDO, null)

    fun hasToken(): Boolean = !getToken().isNullOrBlank()

    fun clear() {
        storage.edit { clear() }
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
