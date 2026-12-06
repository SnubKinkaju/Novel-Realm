package com.novelrealm.mobile.core.data.preferences

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val KEY_THEME_MODE = "themeMode"
private const val KEY_ACCENT = "accent"
private const val KEY_APP_THEME = "appTheme"
private const val KEY_PURE_BLACK = "pureBlack"
private const val KEY_READER = "reader"
private const val KEY_THEME = "themeId"
private const val KEY_FONT = "fontId"
private const val KEY_FONT_SIZE = "fontSize"
private const val KEY_LINE_HEIGHT = "lineHeight"
private const val KEY_PARAGRAPH_GAP = "paragraphGap"
private const val KEY_JUSTIFY = "justify"
private const val KEY_KEEP_SCREEN_ON = "keepScreenOn"
private const val KEY_FULLSCREEN = "fullscreen"
private const val KEY_MARGIN = "margin"
private const val KEY_IN_TEXT_COMMENTS = "inTextComments"
private const val KEY_IN_TEXT_REACTIONS = "inTextReactions"

/**
 * Translates the app preferences to and from the `preferences` object of the account.
 *
 * Decoding is tolerant: a key that is absent or of an unexpected type keeps the current value, since the web client
 * writes only some of the keys. Encoding starts from the last object the server sent, because the server replaces
 * that object as a whole: the keys only the web client knows (`fg`, `bg`, `widthId`, `focusMode`) survive a sync from
 * the app.
 */
internal object RemotePreferencesCodec {

    fun decode(remote: JsonObject, current: AppPreferences): AppPreferences = current.copy(
        themeMode = remote.string(KEY_THEME_MODE)?.let(ThemeMode::fromId) ?: current.themeMode,
        appThemeId = remote.read(KEY_APP_THEME) { value -> value.content.takeIf { value.isString && it.isNotBlank() } }
            ?: current.appThemeId,
        pureBlack = remote.boolean(KEY_PURE_BLACK) ?: current.pureBlack,
        accent = remote.string(KEY_ACCENT)?.let(AccentId::fromId) ?: current.accent,
        reader = remote.readerObject()?.let { decodeReader(it, current.reader) } ?: current.reader,
    )

    fun unsupportedFontId(remote: JsonObject): String? =
        remote.readerObject()?.string(KEY_FONT)?.takeUnless(ReaderFont::isKnown)

    /** [base] with the keys of the app rewritten; the font is [preservedFontId] when there is one. */
    fun encode(base: JsonObject, preferences: AppPreferences, preservedFontId: String?): JsonObject {
        val reader = base.readerObject().orEmpty() + encodeReader(preferences.reader, preservedFontId)
        val app = mapOf(
            KEY_ACCENT to JsonPrimitive(preferences.accent.id),
            KEY_APP_THEME to JsonPrimitive(preferences.appThemeId),
            KEY_PURE_BLACK to JsonPrimitive(preferences.pureBlack),
            KEY_THEME_MODE to JsonPrimitive(preferences.themeMode.id),
            KEY_READER to JsonObject(reader),
        )

        return JsonObject(base + app)
    }

    private fun decodeReader(reader: JsonObject, current: ReaderPreferences) = ReaderPreferences(
        fontSize = reader.int(KEY_FONT_SIZE)?.coerceIn(ReaderPreferences.FONT_SIZE_RANGE.toIntRange())
            ?: current.fontSize,
        lineHeight = reader.float(KEY_LINE_HEIGHT)?.coerceIn(ReaderPreferences.LINE_HEIGHT_RANGE) ?: current.lineHeight,
        paragraphGap = reader.float(KEY_PARAGRAPH_GAP)?.coerceIn(ReaderPreferences.PARAGRAPH_GAP_RANGE)
            ?: current.paragraphGap,
        font = reader.string(KEY_FONT)?.let(ReaderFont::fromId) ?: current.font,
        justify = reader.boolean(KEY_JUSTIFY) ?: current.justify,
        theme = reader.string(KEY_THEME)?.let(ReaderTheme::fromId) ?: current.theme,
        keepScreenOn = reader.boolean(KEY_KEEP_SCREEN_ON) ?: current.keepScreenOn,
        fullscreen = reader.boolean(KEY_FULLSCREEN) ?: current.fullscreen,
        margin = reader.int(KEY_MARGIN)?.coerceIn(ReaderPreferences.MARGIN_RANGE.toIntRange()) ?: current.margin,
        inTextComments = reader.boolean(KEY_IN_TEXT_COMMENTS) ?: current.inTextComments,
        inTextReactions = reader.boolean(KEY_IN_TEXT_REACTIONS) ?: current.inTextReactions,
    )

    private fun encodeReader(reader: ReaderPreferences, preservedFontId: String?): Map<String, JsonElement> = mapOf(
        KEY_THEME to JsonPrimitive(reader.theme.id),
        KEY_FONT to JsonPrimitive(preservedFontId ?: reader.font.id),
        KEY_FONT_SIZE to JsonPrimitive(reader.fontSize),
        KEY_LINE_HEIGHT to JsonPrimitive(reader.lineHeight),
        KEY_PARAGRAPH_GAP to JsonPrimitive(reader.paragraphGap),
        KEY_JUSTIFY to JsonPrimitive(reader.justify),
        KEY_KEEP_SCREEN_ON to JsonPrimitive(reader.keepScreenOn),
        KEY_FULLSCREEN to JsonPrimitive(reader.fullscreen),
        KEY_MARGIN to JsonPrimitive(reader.margin),
        KEY_IN_TEXT_COMMENTS to JsonPrimitive(reader.inTextComments),
        KEY_IN_TEXT_REACTIONS to JsonPrimitive(reader.inTextReactions),
    )
}

private fun JsonObject.readerObject(): JsonObject? = this[KEY_READER] as? JsonObject

private fun <T> JsonObject.read(key: String, convert: (JsonPrimitive) -> T?): T? =
    runCatching { this[key]?.jsonPrimitive?.let(convert) }.getOrNull()

private fun JsonObject.string(key: String): String? = read(key) { it.contentOrNull }

private fun JsonObject.int(key: String): Int? = read(key) { it.intOrNull }

private fun JsonObject.float(key: String): Float? = read(key) { it.floatOrNull }

private fun JsonObject.boolean(key: String): Boolean? = read(key) { it.booleanOrNull }

private fun ClosedFloatingPointRange<Float>.toIntRange(): IntRange = start.toInt()..endInclusive.toInt()
