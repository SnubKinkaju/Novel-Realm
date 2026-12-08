package com.novelrealm.mobile.core.data.vault

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.util.Base64

/**
 * Must stay equal to the file the backup rules exclude, in `res/xml/backup_rules.xml` and
 * `data_extraction_rules.xml`.
 */
private const val FILE_NAME = "novelrealm_token"
private const val KEY_ALIAS = "novelrealm_token_key"
private const val KEY_TOKEN = "jwt_token"

/**
 * The token sealed by a [DeviceKey] and kept, in Base64, in plain preferences. The name of the entry is bound to the
 * seal, so a sealed value moved under another name does not open.
 */
class SealedTokenVault internal constructor(
    openFile: () -> SharedPreferences,
    private val key: DeviceKey,
) : TokenVault {

    constructor(context: Context) : this(
        openFile = { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) },
        key = KeystoreKey(KEY_ALIAS),
    )

    private val file: SharedPreferences by lazy(openFile)
    private val context = KEY_TOKEN.toByteArray()

    // A seal stops opening when the Keystore lost its key, after a backup is restored on another device for instance:
    // forgetting it only costs the user a new sign-in, where letting the error through would fail every launch.
    override fun read(): String? {
        val stored = file.getString(KEY_TOKEN, null) ?: return null

        return runCatching { key.open(Base64.getDecoder().decode(stored), context).decodeToString() }
            .onFailure {
                clear()
                key.destroy()
            }
            .getOrNull()
    }

    // A key the Keystore still lists but can no longer use is replaced by a new one.
    override fun write(token: String) {
        val plain = token.encodeToByteArray()
        val sealed = runCatching { key.seal(plain, context) }.getOrElse {
            key.destroy()
            key.seal(plain, context)
        }

        file.edit { putString(KEY_TOKEN, Base64.getEncoder().encodeToString(sealed)) }
    }

    override fun clear() {
        file.edit { clear() }
    }
}
