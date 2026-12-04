package com.novelrealm.mobile.data.remote.dto.passage

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

private const val BLOCK_INDEX = 4

class PassageDtosTest {

    @Test
    fun commentRequestAlwaysSendsTheSpoilerFlag() {
        val request = CreatePassageCommentRequestDto(blockIndex = BLOCK_INDEX, body = "Quelle scène", spoiler = false)

        val json = Json.parseToJsonElement(Json.encodeToString(request)).jsonObject

        assertEquals(JsonPrimitive(false), json["spoiler"])
        assertFalse(json.containsKey("parentId"))
    }

    @Test
    fun blockMissingFromTheResponseHasNoIndex() {
        val reaction = Json.decodeFromString<PassageReactionDto>("{}")

        assertEquals(NO_BLOCK_INDEX, reaction.blockIndex)
    }
}
