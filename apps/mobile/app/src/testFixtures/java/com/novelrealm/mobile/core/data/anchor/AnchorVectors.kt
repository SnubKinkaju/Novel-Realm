package com.novelrealm.mobile.core.data.anchor

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The golden vectors of the passage anchors, `src/test/resources/anchor-vectors.json`: a copy of the API's file of the
 * same name, whose values the server's Java functions produced and its `ChapterCatalogServiceAnchorVectorsTest` holds.
 * The app's tests check against it that the phone splits and hashes a chapter as the server does.
 */
@Serializable
data class AnchorVectors(val about: String, val chapters: List<ChapterVector>, val texts: List<TextVector>) {

    companion object {

        fun read(): AnchorVectors {
            val file = checkNotNull(AnchorVectors::class.java.getResource(VECTORS_FILE)) { "$VECTORS_FILE is missing" }

            return Json.decodeFromString(serializer(), file.readText())
        }
    }
}

@Serializable
data class ChapterVector(
    val name: String,
    val content: String,
    val blocks: List<String>,
    val hashes: List<String>,
    val ranges: List<RangeVector>,
)

/** The hash of the blocks from [first] to [last], both included. */
@Serializable
data class RangeVector(val first: Int, val last: Int, val hash: String)

/** A text hashed on its own, to hold the strip and the collapse of the hash beyond what a block holds. */
@Serializable
data class TextVector(val name: String, val text: String, val hash: String)

private const val VECTORS_FILE = "/anchor-vectors.json"
