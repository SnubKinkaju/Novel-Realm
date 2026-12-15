package com.novelrealm.mobile.core.data.source.definition

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * A theme file of `extensions/themes/<key>.json`, shaped by `extensions/schema/theme.schema.json`: the defaults of a
 * site template such as Madara, which the engine of [engine] reads. They stay JSON here, the engine owning their shape.
 */
@Serializable
data class ThemeDefinition(
    val schema: Int,
    val revision: Int,
    val minAppEngine: Int,
    val key: String,
    val engine: ThemeEngine,
    val defaults: JsonObject,
    val vocabulary: JsonObject = JsonObject(emptyMap()),
    val filters: JsonObject = JsonObject(emptyMap()),
)

/** The engine of the app that reads a theme, `madara` for one, and the upstream code its defaults come from. */
@Serializable
data class ThemeEngine(val kind: String, val derivedFrom: String? = null)
