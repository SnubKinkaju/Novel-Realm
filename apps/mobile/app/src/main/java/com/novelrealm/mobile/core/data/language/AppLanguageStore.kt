package com.novelrealm.mobile.core.data.language

import android.content.Context

/** The language choice as the screen of the language reads and writes it, kept per device and never synced. */
class AppLanguageStore(private val context: Context) {

    val supported: List<String> get() = AppLocale.SUPPORTED

    fun chosen(): String? = AppLocale.chosen(context)

    fun choose(tag: String?) = AppLocale.choose(context, tag)
}
