package com.novelrealm.mobile.core.data.language

import android.content.Context
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppLanguageStore(private val context: Context) {

    private val effective = MutableStateFlow(readLanguage())
    val language = effective.asStateFlow()

    val supported: List<String> get() = AppLocale.SUPPORTED

    fun chosen(): String? = AppLocale.chosen(context)

    fun choose(tag: String?) {
        AppLocale.choose(context, tag)
        refresh()
    }

    fun refresh() {
        effective.value = readLanguage()
    }

    private fun readLanguage(): String = supportedLanguage(chosen()
        ?: AppLocale.wrap(context).resources.configuration.locales.toLanguageTags())
}

internal fun supportedLanguage(tags: String): String = tags.split(',').firstNotNullOfOrNull { tag ->
    val base = Locale.forLanguageTag(tag).language

    AppLocale.SUPPORTED.firstOrNull { it.equals(tag, ignoreCase = true) }
        ?: AppLocale.SUPPORTED.firstOrNull { it == base }
} ?: "en"
