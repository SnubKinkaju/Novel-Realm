package com.novelrealm.mobile.core.data.language

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import java.util.Locale

private const val LANGUAGE_PREFERENCES = "app-language"
private const val LANGUAGE_KEY = "tag"

/**
 * The language of the app, chosen in the app as in Mihon, or the system's. Android 13 and later keep the choice
 * themselves (`LocaleManager`), recreate the activity and apply it to the whole process; below, the app keeps it and
 * wraps the contexts it creates. The app has no AppCompat, whose `setApplicationLocales` does the same.
 */
object AppLocale {

    /** The languages of `res/xml/locales_config.xml`, in the same order. */
    val SUPPORTED: List<String> = listOf("en", "fr")

    /**
     * The language the app shows while no choice was made, until the English is complete: every release then looks as
     * it did before the English arrived. Removing it lets the system's language through.
     */
    private const val PINNED = "fr"

    /** The member's choice, or null for the system's language. */
    fun chosen(context: Context): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.takeUnless { it.isEmpty }
                ?.get(0)?.toLanguageTag()
        } else {
            context.getSharedPreferences(LANGUAGE_PREFERENCES, Context.MODE_PRIVATE).getString(LANGUAGE_KEY, null)
        }

    /**
     * Keeps [tag], or the system's language when null. Android 13 and later recreate the activity on their own; below,
     * the caller recreates it.
     */
    fun choose(context: Context, tag: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                tag?.let(LocaleList::forLanguageTags) ?: LocaleList.getEmptyLocaleList()
        } else {
            context.getSharedPreferences(LANGUAGE_PREFERENCES, Context.MODE_PRIVATE)
                .edit { putString(LANGUAGE_KEY, tag) }
        }
    }

    /** The language the app shows now, as a BCP 47 tag, for the server's answers. */
    fun effective(context: Context): String =
        forced(context) ?: context.resources.configuration.locales[0].toLanguageTag()

    /**
     * [base] in the app's language when the system does not apply it already: the choice below Android 13, or the
     * pinned language when there is no choice. For `attachBaseContext` and for the contexts of the notifications and
     * the workers, which no activity carries.
     */
    fun wrap(base: Context): Context {
        val tag = forced(base) ?: return base
        val locale = Locale.forLanguageTag(tag)
        val configuration = Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }

        Locale.setDefault(locale)

        return base.createConfigurationContext(configuration)
    }

    /**
     * The default locale of the process in the app's language, which formatters and the `Accept-Language` of the API
     * read, from the start of the process and before any activity.
     */
    fun applyDefault(context: Context) {
        forced(context)?.let { Locale.setDefault(Locale.forLanguageTag(it)) }
    }

    private fun forced(context: Context): String? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> if (chosen(context) == null) PINNED else null
        else -> chosen(context) ?: PINNED
    }
}

/** This context in the app's language: see [AppLocale.wrap]. */
fun Context.localized(): Context = AppLocale.wrap(this)
