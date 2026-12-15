package com.novelrealm.mobile.core.data.source.theme

import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.definition.ThemeDefinition
import com.novelrealm.mobile.core.data.source.filter.ThemeFilterOptions
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/** The keys of a value that changes a list of the theme rather than replace it: `{"add": [...]}`, `{"set": [...]}`. */
private const val ADD = "add"
private const val SET = "set"

private val settingsJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

/**
 * The settings of one site of a theme: the defaults, the vocabulary and the filters of [theme] with what [site]
 * changes in them merged on top, as `extensions/schema/theme.schema.json` describes. A settings file that does not
 * decode fails here, with an [IllegalArgumentException], before its source exists.
 */
class ThemeSettings(val theme: ThemeDefinition, val site: SiteDefinition) {

    val defaults: JsonObject = mergeJson(theme.defaults, site.overrides)

    val vocabulary: ThemeVocabulary =
        settingsJson.decodeFromJsonElement(ThemeVocabulary.serializer(), mergeJson(theme.vocabulary, site.vocabulary))

    val filters: ThemeFilterOptions =
        settingsJson.decodeFromJsonElement(ThemeFilterOptions.serializer(), mergeJson(theme.filters, site.filters))

    /** The defaults as the settings class of the engine of the theme, such as `MadaraSettings`. */
    fun <T> decode(serializer: KSerializer<T>): T = settingsJson.decodeFromJsonElement(serializer, defaults)

    /** The section [name] of the defaults as [serializer] reads it, such as the catalogue that picks a class. */
    fun <T> decodeSection(name: String, serializer: KSerializer<T>): T =
        settingsJson.decodeFromJsonElement(serializer, defaults[name] ?: JsonObject(emptyMap()))
}

/**
 * The words a theme reads in the pages of its sites, `vocabulary` in a theme file: the placeholders a site writes for
 * a value it does not know yet, the words of each status and those of the relative dates. They are data, so that a
 * site adds a word of its language with `{"add": [...]}` in its file.
 */
@Serializable
data class ThemeVocabulary(
    val placeholders: List<String> = emptyList(),
    val status: StatusWords = StatusWords(),
    val relativeDates: RelativeDateWords = RelativeDateWords(),
) {
    /** Whether [value] is a placeholder such as `Updating`, which says nothing of the novel. */
    fun isPlaceholder(value: String): Boolean = placeholders.any { value.contains(it, ignoreCase = true) }

    /** The status a site writes as [text], from the first list holding one of its words: completed first. */
    fun statusOf(text: String): SNovel.Status = with(status) {
        when {
            completed.any { text.contains(it, ignoreCase = true) } -> SNovel.Status.COMPLETED
            ongoing.any { text.contains(it, ignoreCase = true) } -> SNovel.Status.ONGOING
            hiatus.any { text.contains(it, ignoreCase = true) } -> SNovel.Status.ON_HIATUS
            cancelled.any { text.contains(it, ignoreCase = true) } -> SNovel.Status.CANCELLED
            else -> SNovel.Status.UNKNOWN
        }
    }
}

/** The words of each status, in any of the languages of the sites of a theme. */
@Serializable
data class StatusWords(
    val completed: List<String> = emptyList(),
    val ongoing: List<String> = emptyList(),
    val hiatus: List<String> = emptyList(),
    val cancelled: List<String> = emptyList(),
)

/**
 * The words of a relative date such as `3 days ago`, by unit, and [duals], the Arabic words that hold their number,
 * such as يومين for two days, with what they stand for.
 */
@Serializable
data class RelativeDateWords(
    val today: List<String> = emptyList(),
    val yesterday: List<String> = emptyList(),
    val year: List<String> = emptyList(),
    val month: List<String> = emptyList(),
    val week: List<String> = emptyList(),
    val day: List<String> = emptyList(),
    val hour: List<String> = emptyList(),
    val minute: List<String> = emptyList(),
    val second: List<String> = emptyList(),
    val duals: Map<String, String> = emptyMap(),
)

/**
 * [changes] merged onto [base]: objects key by key, a key set to null removes the value of [base], a list written
 * `{"add": [...]}` extends the list of [base] and one written `{"set": [...]}` replaces it, and any other value
 * replaces the value of [base].
 */
fun mergeJson(base: JsonObject, changes: JsonObject): JsonObject = JsonObject(
    (base.keys + changes.keys).mapNotNull { key ->
        when (val change = changes[key]) {
            null -> key to base.getValue(key)
            JsonNull -> null
            else -> key to mergeValue(base[key], change)
        }
    }.toMap(),
)

private fun mergeValue(base: JsonElement?, change: JsonElement): JsonElement = when {
    change is JsonObject && change.isListChange() -> changedList(base as? JsonArray, change)
    base is JsonObject && change is JsonObject -> mergeJson(base, change)
    else -> change
}

private fun JsonObject.isListChange(): Boolean = isNotEmpty() && keys.all { it == ADD || it == SET }

private fun changedList(base: JsonArray?, change: JsonObject): JsonArray {
    val start = change[SET] as? JsonArray ?: base.orEmpty()
    val added = change[ADD] as? JsonArray

    return JsonArray(start + added.orEmpty())
}
