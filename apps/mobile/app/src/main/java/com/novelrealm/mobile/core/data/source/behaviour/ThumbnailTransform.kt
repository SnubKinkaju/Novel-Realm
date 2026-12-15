package com.novelrealm.mobile.core.data.source.behaviour

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val HTTP = "http://"
private const val HTTPS = "https://"
private const val REPLACE_REGEX = "replaceRegex"
private const val REPLACEMENT = "with"

/** The size WordPress appends to a resized upload, `cover-175x238.jpg`, as keiyoushi's `withoutWordPressSize`. */
private val WORDPRESS_SIZE = Regex("""-\d+x\d+(?=\.\w+$)""")

/** The named transforms of a cover address: a closed list, which only a release of the app extends. */
private val NAMED: Map<String, (String) -> String> = mapOf(
    "stripWordPressSize" to { url -> url.replace(WORDPRESS_SIZE, "") },
    "trim" to String::trim,
    "forceHttps" to { url -> if (url.startsWith(HTTP)) HTTPS + url.removePrefix(HTTP) else url },
)

/**
 * Turns the address of a cover the site serves into the one to show, `details.thumbnailTransforms` in a theme or
 * site file: a named transform, or `{"replaceRegex": "...", "with": "..."}`, as keiyoushi's `processThumbnail`.
 */
fun interface ThumbnailTransform {
    fun apply(url: String): String

    companion object {
        /** The transform [rule] names; an [IllegalArgumentException] for a name this build does not know. */
        fun of(rule: JsonElement): ThumbnailTransform = when (rule) {
            is JsonPrimitive -> named(rule.contentOrNull)
            is JsonObject -> replacing(rule)
            else -> throw IllegalArgumentException("Unknown thumbnail transform $rule")
        }

        private fun named(name: String?): ThumbnailTransform {
            val transform = requireNotNull(name?.let(NAMED::get)) { "Unknown thumbnail transform $name" }

            return ThumbnailTransform { url -> transform(url) }
        }

        private fun replacing(rule: JsonObject): ThumbnailTransform {
            val regex = Regex(requireNotNull(rule[REPLACE_REGEX]?.jsonPrimitive?.contentOrNull) { "No $REPLACE_REGEX" })
            val replacement = rule[REPLACEMENT]?.jsonPrimitive?.contentOrNull.orEmpty()

            return ThumbnailTransform { url -> url.replace(regex, replacement) }
        }
    }
}

/** [url] through each of [transforms] in turn. */
fun List<ThumbnailTransform>.applyTo(url: String): String = fold(url) { current, transform -> transform.apply(current) }
