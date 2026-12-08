package com.novelrealm.mobile.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.session.SessionScoped
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.date.CalendarDateFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private const val FILE_NAME = CalendarDateFormat.STORAGE
private const val SYNC_DEBOUNCE_MILLISECONDS = 1200L

private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_ACCENT = "accent"
private const val KEY_APP_THEME = "app_theme"
private const val KEY_PURE_BLACK = "pure_black"
private const val KEY_THEME_ACCOUNT = "theme_account"
private const val KEY_FONT_SIZE = "reader_font_size"
private const val KEY_LINE_HEIGHT = "reader_line_height"
private const val KEY_PARAGRAPH_GAP = "reader_paragraph_gap"
private const val KEY_FONT = "reader_font"
private const val KEY_JUSTIFY = "reader_justify"
private const val KEY_READER_THEME = "reader_theme"
private const val KEY_KEEP_SCREEN_ON = "reader_keep_screen_on"
private const val KEY_FULLSCREEN = "reader_fullscreen"
private const val KEY_MARGIN = "reader_margin"
private const val KEY_IN_TEXT_COMMENTS = "reader_in_text_comments"
private const val KEY_IN_TEXT_REACTIONS = "reader_in_text_reactions"

/**
 * The preferences of the app, kept at two levels. The device copy applies at once and survives offline; the account
 * copy, sent by [pushToServer] after a debounce and on a best-effort basis, follows the user to the web and to their
 * other devices. A failed send never prevents a setting from applying on the device.
 */
class PreferencesStore internal constructor(
    private val storage: SharedPreferences,
    private val scope: CoroutineScope,
    private val pushToServer: suspend (JsonObject) -> ApiResult<*>,
) : SessionScoped {

    constructor(context: Context, scope: CoroutineScope, pushToServer: suspend (JsonObject) -> ApiResult<*>) : this(
        storage = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE),
        scope = scope,
        pushToServer = pushToServer,
    )

    constructor(context: Context, scope: CoroutineScope, users: UserRepository, session: SessionStore) :
        this(context, scope, users::updatePreferences) {
        session.userId()?.let { hydrateAccount(it, null) }
    }

    private val mutableState = MutableStateFlow(storage.readPreferences())
    val state: StateFlow<AppPreferences> = mutableState.asStateFlow()

    private var lastRemote = JsonObject(emptyMap())
    private var syncJob: Job? = null

    // Raised from the interface, lowered by the sync coroutine, which runs on another thread.
    @Volatile
    private var hasUnsyncedLocalChange = false

    private var unsupportedRemoteFontId: String? = null

    var dateFormat: CalendarDateFormat
        get() = state.value.calendarFormat
        set(value) = store(state.value.copy(calendarFormat = value))

    fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }

    fun setAccent(accent: AccentId) = update { it.copy(accent = accent) }

    fun setTheme(theme: AppTheme? = null, pureBlack: Boolean? = null) = update {
        it.copy(appThemeId = theme?.id ?: it.appThemeId, pureBlack = pureBlack ?: it.pureBlack)
    }

    fun hydrateAccount(accountId: Long, remote: JsonObject?) {
        val previous = storage.getLong(KEY_THEME_ACCOUNT, accountId)

        if (previous != accountId) {
            onSessionEnded()
            store(state.value.copy(appThemeId = AppTheme.DEFAULT.id, pureBlack = false))
        }

        storage.edit { putLong(KEY_THEME_ACCOUNT, accountId) }
        hydrateFromRemote(remote)
    }

    fun updateReader(transform: (ReaderPreferences) -> ReaderPreferences) =
        update { it.copy(reader = transform(it.reader)) }

    fun resetReader() = update { it.copy(reader = ReaderPreferences.DEFAULT) }

    /**
     * Applies the preferences of the account, read after a `GET /users/me`: the account prevails when a screen loads.
     *
     * Except while a change made on the device has not reached the server yet. A screen that comes back within the
     * debounce reloads the account, whose answer still holds the old value: applying it would undo the choice the user
     * just made, and the pending send, which reads the state when it leaves, would then confirm the loss to the server.
     */
    fun hydrateFromRemote(remote: JsonObject?) {
        if (remote == null) return

        lastRemote = remote

        if (hasUnsyncedLocalChange) return

        unsupportedRemoteFontId = RemotePreferencesCodec.unsupportedFontId(remote)

        val merged = RemotePreferencesCodec.decode(remote, mutableState.value)

        if (merged != mutableState.value) store(merged)
    }

    /**
     * Forgets the sync state when the session closes; the device preferences stay. What has not been sent never will
     * be, and a raised flag would keep the next account from ever applying its preferences.
     */
    override fun onSessionEnded() {
        syncJob?.cancel()
        lastRemote = JsonObject(emptyMap())
        unsupportedRemoteFontId = null
        hasUnsyncedLocalChange = false
    }

    private fun update(transform: (AppPreferences) -> AppPreferences) {
        val previous = mutableState.value
        val next = transform(previous)

        if (next == previous) return

        if (next.reader.font != previous.reader.font) unsupportedRemoteFontId = null
        store(next)
        hasUnsyncedLocalChange = true
        scheduleSync()
    }

    private fun store(preferences: AppPreferences) {
        mutableState.value = preferences
        storage.writePreferences(preferences)
    }

    // A failed send leaves the flag raised: the device choice keeps priority until it reaches the server.
    private fun scheduleSync() {
        syncJob?.cancel()
        syncJob = scope.launch {
            delay(SYNC_DEBOUNCE_MILLISECONDS)

            val payload = RemotePreferencesCodec.encode(lastRemote, mutableState.value, unsupportedRemoteFontId)

            if (pushToServer(payload) is ApiResult.Success) {
                lastRemote = payload
                hasUnsyncedLocalChange = false
            }
        }
    }
}

private fun SharedPreferences.readPreferences(): AppPreferences {
    val defaults = ReaderPreferences.DEFAULT

    return AppPreferences(
        calendarFormat = CalendarDateFormat.stored(getString(CalendarDateFormat.KEY, null)),
        themeMode = ThemeMode.fromId(getString(KEY_THEME_MODE, null)),
        accent = AccentId.fromId(getString(KEY_ACCENT, null)),
        appThemeId = getString(KEY_APP_THEME, null) ?: AppTheme.DEFAULT.id,
        pureBlack = getBoolean(KEY_PURE_BLACK, false),
        reader = ReaderPreferences(
            fontSize = getInt(KEY_FONT_SIZE, defaults.fontSize),
            lineHeight = getFloat(KEY_LINE_HEIGHT, defaults.lineHeight),
            paragraphGap = getFloat(KEY_PARAGRAPH_GAP, defaults.paragraphGap),
            font = ReaderFont.fromId(getString(KEY_FONT, null)),
            justify = getBoolean(KEY_JUSTIFY, defaults.justify),
            theme = ReaderTheme.fromId(getString(KEY_READER_THEME, null)),
            keepScreenOn = getBoolean(KEY_KEEP_SCREEN_ON, defaults.keepScreenOn),
            fullscreen = getBoolean(KEY_FULLSCREEN, defaults.fullscreen),
            margin = getInt(KEY_MARGIN, defaults.margin),
            inTextComments = getBoolean(KEY_IN_TEXT_COMMENTS, defaults.inTextComments),
            inTextReactions = getBoolean(KEY_IN_TEXT_REACTIONS, defaults.inTextReactions),
        ),
    )
}

private fun SharedPreferences.writePreferences(value: AppPreferences) = edit {
    putString(CalendarDateFormat.KEY, value.calendarFormat.name)
    putString(KEY_THEME_MODE, value.themeMode.id)
    putString(KEY_ACCENT, value.accent.id)
    putString(KEY_APP_THEME, value.appThemeId)
    putBoolean(KEY_PURE_BLACK, value.pureBlack)
    putInt(KEY_FONT_SIZE, value.reader.fontSize)
    putFloat(KEY_LINE_HEIGHT, value.reader.lineHeight)
    putFloat(KEY_PARAGRAPH_GAP, value.reader.paragraphGap)
    putString(KEY_FONT, value.reader.font.id)
    putBoolean(KEY_JUSTIFY, value.reader.justify)
    putString(KEY_READER_THEME, value.reader.theme.id)
    putBoolean(KEY_KEEP_SCREEN_ON, value.reader.keepScreenOn)
    putBoolean(KEY_FULLSCREEN, value.reader.fullscreen)
    putInt(KEY_MARGIN, value.reader.margin)
    putBoolean(KEY_IN_TEXT_COMMENTS, value.reader.inTextComments)
    putBoolean(KEY_IN_TEXT_REACTIONS, value.reader.inTextReactions)
}
