package com.novelrealm.mobile.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val FILE_NAME = "novelrealm_own_banner"
private const val KEY_ACCOUNT = "account"
private const val KEY_URL = "url"
private const val KEY_SEED = "seed"
private const val NO_ACCOUNT = -1L

/** The banner of [accountId] as the server last gave it, and the colour drawn from it once sampled. */
data class OwnBanner(val accountId: Long? = null, val url: String? = null, val seed: Int? = null)

/**
 * The signed-in member's banner and its colour, kept on the device so that the theme « À partir de la bannière » draws
 * the first frame of the next launch in its colours, before any request.
 */
class OwnBannerStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val mutableBanner = MutableStateFlow(storage.read())
    val banner: StateFlow<OwnBanner> = mutableBanner.asStateFlow()

    @Synchronized
    fun forget(accountId: Long) {
        if (mutableBanner.value.accountId == accountId) write(OwnBanner())
    }

    /** A new banner forgets the colour of the previous one. */
    @Synchronized
    fun remember(accountId: Long, url: String?) {
        val current = mutableBanner.value

        if (current.accountId == accountId && current.url == url) return

        write(OwnBanner(accountId, url))
    }

    /** Ignored when the banner changed while it was sampled. */
    @Synchronized
    fun sampled(url: String, seed: Int?) {
        val current = mutableBanner.value

        if (current.url == url && current.seed != seed) write(current.copy(seed = seed))
    }

    private fun write(banner: OwnBanner) {
        mutableBanner.value = banner

        storage.edit {
            putLong(KEY_ACCOUNT, banner.accountId ?: NO_ACCOUNT)
            putString(KEY_URL, banner.url)

            if (banner.seed == null) remove(KEY_SEED) else putInt(KEY_SEED, banner.seed)
        }
    }
}

private fun SharedPreferences.read() = OwnBanner(
    accountId = getLong(KEY_ACCOUNT, NO_ACCOUNT).takeIf { it != NO_ACCOUNT },
    url = getString(KEY_URL, null),
    seed = if (contains(KEY_SEED)) getInt(KEY_SEED, 0) else null,
)
