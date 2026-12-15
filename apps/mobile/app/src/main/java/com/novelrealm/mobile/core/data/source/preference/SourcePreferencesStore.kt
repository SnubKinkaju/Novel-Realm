package com.novelrealm.mobile.core.data.source.preference

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet

/** Mihon's key of the source last browsed, kept apart from the sets. */
private const val LAST_USED = "last_catalogue_source"
private const val NO_SOURCE = -1L

/** Mihon's key of the filter of the global search that shows only the sources with results. */
private const val HAS_RESULTS_ONLY = "has_filters_toggle_state"

/** The prefix of the name and language kept for each extension added, as Mihon's table of stub sources. */
private const val STUB_PREFIX = "extension_stub_"
private const val STUB_SEPARATOR = '\u001F'

/**
 * The extensions removed from the index for good: FanFiction.net and Scribble Hub. Mihon keeps a site that leaves the
 * index among the added ones as obsolete, in case it returns; these never will, so they are forgotten once, with their
 * names, rather than shown as obsolete forever. The novels of the library read on them stay, for the migration to list.
 */
private val RETIRED_EXTENSIONS = setOf("fanfiction", "fanfiction-fr", "scribblehub")
private const val RETIRED_FORGOTTEN = "retired_extensions_forgotten"

/** The name and language of an extension the member added, kept for when it leaves the index. */
data class ExtensionStub(val key: String, val name: String, val language: String)

/**
 * The choices of the member about the sources, as Mihon's source preferences and under their keys: the languages
 * Explorer shows, the extensions the member added (Mihon's installed extensions), the sources pinned or hidden, the
 * one browsed last, and the filter of the global search.
 */
class SourcePreferencesStore internal constructor(private val storage: SharedPreferences, deviceLanguage: String) {

    constructor(context: Context) : this(
        context.getSharedPreferences("source-preferences", Context.MODE_PRIVATE),
        Locale.getDefault().language,
    )

    // As Mihon's default: the sites of several languages, English, and the language of the device.
    private val languageSet = StringSetPreference(storage, "source_languages", setOf("all", "en", deviceLanguage))
    private val extensionSet = StringSetPreference(storage, "added_extensions", emptySet())
    private val pinnedSet = StringSetPreference(storage, "pinned_catalogues", emptySet())
    private val hiddenSet = StringSetPreference(storage, "hidden_catalogues", emptySet())
    private val lastUsed = MutableStateFlow(storage.getLong(LAST_USED, NO_SOURCE).takeIf { it != NO_SOURCE })
    private val hasResults = MutableStateFlow(storage.getBoolean(HAS_RESULTS_ONLY, false))

    init {
        if (!storage.getBoolean(RETIRED_FORGOTTEN, false)) forgetRetiredExtensions()
    }

    /** Language codes, `all` for the sites of several languages. */
    val enabledLanguages: StateFlow<Set<String>> = languageSet.values

    /** The keys of the site files the member added. */
    val addedExtensions: StateFlow<Set<String>> = extensionSet.values

    /** Source ids, as strings, as Mihon keeps them. */
    val pinnedSources: StateFlow<Set<String>> = pinnedSet.values

    val hiddenSources: StateFlow<Set<String>> = hiddenSet.values

    val lastUsedSource: StateFlow<Long?> = lastUsed.asStateFlow()

    /** Whether a global search, and the search of a migration, shows only the sources that found something. */
    val hasResultsOnly: StateFlow<Boolean> = hasResults.asStateFlow()

    fun setLanguageEnabled(language: String, enabled: Boolean) = languageSet.set(language, enabled)

    fun setExtensionAdded(key: String, added: Boolean) = extensionSet.set(key, added)

    /**
     * Keeps the name and language of the extension [key], as Mihon's `insertStubSource` does for every source it
     * loads, so that it can still be named once its site file leaves the index; written only when they change.
     */
    fun rememberExtension(key: String, name: String, language: String) {
        val value = "$language$STUB_SEPARATOR$name"

        if (storage.getString(STUB_PREFIX + key, null) != value) storage.edit { putString(STUB_PREFIX + key, value) }
    }

    /** What [rememberExtension] kept of the extension [key], or null when it never saw it. */
    fun extensionStub(key: String): ExtensionStub? = storage.getString(STUB_PREFIX + key, null)
        ?.takeIf { STUB_SEPARATOR in it }
        ?.let { ExtensionStub(key, it.substringAfter(STUB_SEPARATOR), it.substringBefore(STUB_SEPARATOR)) }

    fun setSourcePinned(sourceId: Long, pinned: Boolean) = pinnedSet.set(sourceId.toString(), pinned)

    fun setSourceHidden(sourceId: Long, hidden: Boolean) = hiddenSet.set(sourceId.toString(), hidden)

    fun setLastUsedSource(sourceId: Long) {
        lastUsed.value = sourceId
        storage.edit { putLong(LAST_USED, sourceId) }
    }

    fun setHasResultsOnly(only: Boolean) {
        hasResults.value = only
        storage.edit { putBoolean(HAS_RESULTS_ONLY, only) }
    }

    private fun forgetRetiredExtensions() {
        extensionSet.removeAll(RETIRED_EXTENSIONS)

        storage.edit {
            RETIRED_EXTENSIONS.forEach { remove(STUB_PREFIX + it) }
            putBoolean(RETIRED_FORGOTTEN, true)
        }
    }
}

private class StringSetPreference(
    private val storage: SharedPreferences,
    private val key: String,
    default: Set<String>,
) {

    private val state = MutableStateFlow(storage.getStringSet(key, null)?.toSet() ?: default)

    val values: StateFlow<Set<String>> = state.asStateFlow()

    fun set(value: String, present: Boolean) {
        val next = state.updateAndGet { if (present) it + value else it - value }

        storage.edit { putStringSet(key, next) }
    }

    fun removeAll(values: Set<String>) {
        if (state.value.none { it in values }) return

        val next = state.updateAndGet { it - values }

        storage.edit { putStringSet(key, next) }
    }
}
