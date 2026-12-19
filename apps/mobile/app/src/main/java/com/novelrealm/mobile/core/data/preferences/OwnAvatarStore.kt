package com.novelrealm.mobile.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val FILE_NAME = "novelrealm_own_avatar"
private const val KEY_ACCOUNT = "account"
private const val KEY_PSEUDO = "pseudo"
private const val KEY_URL = "url"
private const val NO_ACCOUNT = -1L

/** The pseudo and the picture of [accountId] as the server last gave them. */
data class OwnAvatar(val accountId: Long? = null, val pseudo: String? = null, val url: String? = null)

/**
 * The signed-in member's avatar, kept on the device so that the Profil tab shows it on the first frame of the next
 * launch, before any request, and offline.
 */
class OwnAvatarStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val mutableAvatar = MutableStateFlow(storage.read())
    val avatar: StateFlow<OwnAvatar> = mutableAvatar.asStateFlow()

    @Synchronized
    fun forget(accountId: Long) {
        if (mutableAvatar.value.accountId != accountId) return

        mutableAvatar.value = OwnAvatar()
        storage.edit { clear() }
    }

    @Synchronized
    fun remember(accountId: Long, pseudo: String?, url: String?) {
        val avatar = OwnAvatar(accountId, pseudo, url)

        if (mutableAvatar.value == avatar) return

        mutableAvatar.value = avatar

        storage.edit {
            putLong(KEY_ACCOUNT, accountId)
            putString(KEY_PSEUDO, pseudo)
            putString(KEY_URL, url)
        }
    }
}

private fun SharedPreferences.read() = OwnAvatar(
    accountId = getLong(KEY_ACCOUNT, NO_ACCOUNT).takeIf { it != NO_ACCOUNT },
    pseudo = getString(KEY_PSEUDO, null),
    url = getString(KEY_URL, null),
)
