package com.novelrealm.mobile.core.data.preferences

import androidx.annotation.StringRes
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.ui.date.CalendarDateFormat
import com.novelrealm.mobile.core.ui.readertext.ReaderType
import com.novelrealm.mobile.core.ui.readertext.ReaderTypeface

// The ids are those of the web client (apps/web/src/features/profile/preferences.ts): both clients store their settings
// in the same `preferences` field of the account, so a setting changed on one side must be read by the other.

enum class ThemeMode(val id: String, @param:StringRes val label: Int) {
    SYSTEM("system", R.string.kit_theme_system_default_label),
    LIGHT("light", R.string.kit_theme_light_label),
    DARK("dark", R.string.kit_theme_dark_label);

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class AccentId(val id: String, @param:StringRes val label: Int) {
    CRIMSON("crimson", R.string.kit_theme_crimson_label),
    EMBER("ember", R.string.kit_theme_ember_label),
    AMBER("amber", R.string.kit_theme_amber_label),
    EMERALD("emerald", R.string.kit_theme_emerald_label),
    AZURE("azure", R.string.kit_theme_azure_label),
    VIOLET("violet", R.string.kit_theme_violet_label);

    companion object {
        val DEFAULT = CRIMSON

        fun fromId(id: String?): AccentId = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** The colours of the reader page, independent of the theme of the app. */
enum class ReaderTheme(val id: String, @param:StringRes val label: Int) {
    LIGHT("clair", R.string.kit_theme_light_label),
    SEPIA("sepia", R.string.kit_theme_sepia_label),
    DARK("sombre", R.string.kit_theme_dark_label),
    OLED("oled", R.string.kit_theme_pure_black_label);

    companion object {
        fun fromId(id: String?): ReaderTheme = entries.firstOrNull { it.id == id } ?: LIGHT
    }
}

enum class ReaderFont(val id: String, @param:StringRes val label: Int) {
    SANS("sans", R.string.kit_theme_sans_serif_label),
    SERIF("serif", R.string.kit_theme_serif_label),
    MONO("mono", R.string.kit_theme_monospace_label);

    companion object {
        fun fromId(id: String?): ReaderFont = entries.firstOrNull { it.id == id } ?: SANS

        fun isKnown(id: String?): Boolean = entries.any { it.id == id }
    }
}

/**
 * The reading comfort settings. Their ranges are those of the web client, so that a value stays valid on both sides.
 *
 * [keepScreenOn], [fullscreen] and [margin] are keys of the app alone: the web client sets the width of a line by named
 * steps (`widthId`), which make no sense on a phone, and keeps that key untouched. [inTextComments] and
 * [inTextReactions] are account settings, independent of each other: turning off the comment threads in the text keeps
 * the reactions.
 */
data class ReaderPreferences(
    val fontSize: Int = 17,
    val lineHeight: Float = 1.6f,
    val paragraphGap: Float = 1.0f,
    val font: ReaderFont = ReaderFont.SANS,
    val justify: Boolean = false,
    val theme: ReaderTheme = ReaderTheme.LIGHT,
    val keepScreenOn: Boolean = true,
    val fullscreen: Boolean = true,
    val margin: Int = 20,
    val inTextComments: Boolean = true,
    val inTextReactions: Boolean = true,
) {
    /** What of these preferences shapes the paragraphs, for the reader to draw them and for the warm-up to measure. */
    val type: ReaderType
        get() = ReaderType(fontSize, lineHeight, when (font) {
            ReaderFont.SANS -> ReaderTypeface.SANS
            ReaderFont.SERIF -> ReaderTypeface.SERIF
            ReaderFont.MONO -> ReaderTypeface.MONO
        }, justify, margin)

    companion object {
        val DEFAULT = ReaderPreferences()
        val FONT_SIZE_RANGE = 14f..30f
        val LINE_HEIGHT_RANGE = 1.3f..2.4f
        val PARAGRAPH_GAP_RANGE = 0.4f..2.4f
        val MARGIN_RANGE = 0f..40f
    }
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentId = AccentId.DEFAULT,
    val reader: ReaderPreferences = ReaderPreferences.DEFAULT,
    val appThemeId: String = AppTheme.DEFAULT.id,
    val pureBlack: Boolean = false,
    val calendarFormat: CalendarDateFormat = CalendarDateFormat.SYSTEM,
) {
    val themeChoice get() = AppThemeChoice(AppTheme.named(appThemeId) ?: AppTheme.DEFAULT, pureBlack)

    companion object {
        val DEFAULT = AppPreferences()
    }
}
