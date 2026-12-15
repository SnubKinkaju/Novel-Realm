package com.novelrealm.mobile.core.data.sitenetwork

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.novelrealm.mobile.core.sitenetwork.dns.DohProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Headers.Companion.headersOf

private const val FILE_NAME = "site-network-settings"
private const val KEY_DOH = "doh-provider"
private const val KEY_USER_AGENT = "user-agent"
private const val KEY_VERBOSE_LOGGING = "verbose-logging"
private const val DOH_DISABLED = -1

/** [verboseLogging]: as Mihon's, the requests to the sites and the solving of their challenges go to the log. */
data class NetworkSettings(val doh: DohProvider? = null, val userAgent: String? = null,
    val verboseLogging: Boolean = false)

/**
 * The network settings of the sites, kept on the device; the client of the sites reads them when the app starts. The
 * verbose logging is on until the member turns it off in a debug build, off in a release one, as in Mihon.
 */
class NetworkSettingsStore internal constructor(
    private val storage: SharedPreferences,
    private val verboseByDefault: Boolean = false,
) {

    constructor(context: Context, verboseByDefault: Boolean) :
        this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE), verboseByDefault)

    private val state = MutableStateFlow(read())

    val settings: StateFlow<NetworkSettings> = state.asStateFlow()

    fun setDoh(provider: DohProvider?) {
        storage.edit { putInt(KEY_DOH, provider?.id ?: DOH_DISABLED) }
        state.value = state.value.copy(doh = provider)
    }

    fun setVerboseLogging(on: Boolean) {
        storage.edit { putBoolean(KEY_VERBOSE_LOGGING, on) }
        state.value = state.value.copy(verboseLogging = on)
    }

    /**
     * Keeps [userAgent] as the member's own, a blank one bringing the default back. Returns false, keeping nothing,
     * for a value OkHttp would refuse in a header.
     */
    fun setUserAgent(userAgent: String): Boolean {
        val chosen = userAgent.trim().takeIf { it.isNotEmpty() }
        val valid = chosen == null || runCatching { headersOf(USER_AGENT_HEADER, chosen) }.isSuccess

        if (valid) {
            storage.edit { if (chosen == null) remove(KEY_USER_AGENT) else putString(KEY_USER_AGENT, chosen) }
            state.value = state.value.copy(userAgent = chosen)
        }

        return valid
    }

    private fun read() = NetworkSettings(
        doh = DohProvider.fromId(storage.getInt(KEY_DOH, DOH_DISABLED)),
        userAgent = storage.getString(KEY_USER_AGENT, null),
        verboseLogging = storage.getBoolean(KEY_VERBOSE_LOGGING, verboseByDefault),
    )

    private companion object {
        const val USER_AGENT_HEADER = "User-Agent"
    }
}
