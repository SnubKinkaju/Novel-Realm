package com.novelrealm.mobile.core.data.syncrun

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import org.junit.Assert.assertEquals
import org.junit.Test

private val VECTORS = File("../../../tools/fixtures/sync/sync-vectors.json")

/** The model of the server the sync tests run against applies the rules the server and the app share. */
class SyncVectorsGateTest {

    private val root = Json.parseToJsonElement(VECTORS.readText()).jsonObject
    private val devices = root.getValue("devices").jsonObject.mapValues { it.value.jsonPrimitive.content }
    private val vectors = root.getValue("vectors").jsonArray.map { it.jsonObject }

    @Test
    fun theModelGivesTheResultOfEveryVector() {
        val results = vectors.map { vector -> vector.name() to resultOf(vector) }
        val expected = vectors.map { vector -> vector.name() to expectedOf(vector) }

        assertEquals(expected, results)
    }

    @Test
    fun theToleranceIsTheVectorsOne() {
        assertEquals(root.getValue("toleranceMillis").jsonPrimitive.long, TOLERANCE_MILLIS)
    }

    private fun resultOf(vector: JsonObject): String {
        val now = vector["serverNow"]?.jsonPrimitive?.long

        return when (vector.text("rule")) {
            "clamp" -> ServerRules.clamp(vector.number("at")!!, now!!).toString()
            "favorite" -> show(
                ServerRules.favorite(vector.stamped("stored", "addedAt"), vector.stamped("incoming", "addedAt")!!),
            )
            "reading" -> show(ServerRules.reading(vector.stamped("stored", "readAt"),
                vector.stamped("incoming", "readAt")!!, vector.number("clearedAt")))
            else -> show(ServerRules.merge(vector.text("stored", now), vector.text("incoming", now)!!))
        }
    }

    private fun expectedOf(vector: JsonObject): String {
        val expected = vector.getValue("expected")
        val key = when (vector.text("rule")) {
            "favorite" -> "addedAt"
            "reading" -> "readAt"
            else -> "value"
        }

        if (vector.text("rule") == "clamp") return expected.jsonPrimitive.content

        val group = expected.jsonObject

        return "${group[key]?.content()}@${group.getValue("at").jsonPrimitive.long}"
    }

    private fun JsonObject.name(): String = text("name")

    private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

    private fun JsonObject.number(key: String): Long? = get(key)?.jsonPrimitive?.longOrNull

    private fun JsonObject.stamped(key: String, field: String): Stamped<Long?>? =
        get(key)?.takeUnless { it is JsonNull }?.jsonObject?.let {
            Stamped(it[field]?.jsonPrimitive?.longOrNull, it.getValue("at").jsonPrimitive.long, it.by())
        }

    private fun JsonObject.text(key: String, now: Long?): Stamped<String>? = get(key)?.takeUnless { it is JsonNull }
        ?.jsonObject?.let {
            val at = it.getValue("at").jsonPrimitive.long

            val bounded = now?.let { serverNow -> ServerRules.clamp(at, serverNow) } ?: at

            Stamped(it.getValue("value").jsonPrimitive.content, bounded, it.by())
        }

    private fun JsonObject.by(): String? = get("by")?.jsonPrimitive?.contentOrNull?.let(devices::getValue)

    private fun JsonElement.content(): String? = jsonPrimitive.contentOrNull

    private fun show(group: Stamped<*>?): String = "${group?.value}@${group?.at}"
}
